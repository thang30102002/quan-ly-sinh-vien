package com.qlsv.controller;

import com.qlsv.exception.BusinessException;
import com.qlsv.exception.ValidationException;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Schedule;
import com.qlsv.model.Semester;
import com.qlsv.model.Student;
import com.qlsv.service.ClassSectionService;
import com.qlsv.service.EnrollmentService;
import com.qlsv.service.ScheduleService;
import com.qlsv.service.SemesterService;
import com.qlsv.service.StudentService;
import com.qlsv.view.EnrollmentPanel;
import com.qlsv.view.EnrollmentRow;
import com.qlsv.view.EnrollmentSectionTableModel;
import com.qlsv.view.TimetableTableModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.swing.JOptionPane;

/**
 * Xử lý sự kiện của {@link EnrollmentPanel}: chọn học kỳ, tìm sinh viên theo mã, đăng ký và
 * hủy lớp học phần (UC06, UC07). Quy tắc nghiệp vụ do {@link EnrollmentService} kiểm tra;
 * Controller chỉ hiện lỗi bằng hộp thoại và tải lại hai bảng, tổng tín chỉ, thời khóa biểu
 * sau mỗi thao tác.
 */
public class EnrollmentController {

    static final String TITLE_CONFIRM_CANCEL = "Xác nhận hủy đăng ký";

    private final EnrollmentPanel view;
    private final SemesterService semesterService;
    private final StudentService studentService;
    private final ClassSectionService sectionService;
    private final ScheduleService scheduleService;
    private final EnrollmentService enrollmentService;

    private final EnrollmentSectionTableModel availableModel = new EnrollmentSectionTableModel();
    private final EnrollmentSectionTableModel registeredModel = new EnrollmentSectionTableModel();
    private final TimetableTableModel timetableModel = new TimetableTableModel();
    private DialogHandler dialogs = DialogHandler.swing();

    /** Sinh viên đang thao tác; chỉ đổi khi bấm Tìm thành công, null khi tìm thất bại. */
    private Student currentStudent;
    /** Đang nạp lại combo học kỳ bằng code, bỏ qua sự kiện chọn học kỳ. */
    private boolean updatingSemesters;

    public EnrollmentController(EnrollmentPanel view, SemesterService semesterService,
                                StudentService studentService, ClassSectionService sectionService,
                                ScheduleService scheduleService, EnrollmentService enrollmentService) {
        this.view = Objects.requireNonNull(view, "view");
        this.semesterService = Objects.requireNonNull(semesterService, "semesterService");
        this.studentService = Objects.requireNonNull(studentService, "studentService");
        this.sectionService = Objects.requireNonNull(sectionService, "sectionService");
        this.scheduleService = Objects.requireNonNull(scheduleService, "scheduleService");
        this.enrollmentService = Objects.requireNonNull(enrollmentService, "enrollmentService");
        view.setTableModels(availableModel, registeredModel, timetableModel);
        view.setStudentInfo(null);
        view.setCredits(null, EnrollmentService.MAX_CREDITS_PER_SEMESTER);
        initEvents();
    }

    public void setDialogHandler(DialogHandler dialogs) {
        this.dialogs = Objects.requireNonNull(dialogs, "dialogs");
    }

    private void initEvents() {
        view.getCboSemester().addActionListener(e -> {
            if (!updatingSemesters) {
                refresh();
            }
        });
        view.getBtnRefresh().addActionListener(e -> reloadLookups());
        view.getBtnFindStudent().addActionListener(e -> onFindStudent());
        view.getTxtStudentCode().addActionListener(e -> onFindStudent());
        view.getBtnRegister().addActionListener(e -> onRegister());
        view.getBtnCancel().addActionListener(e -> onCancel());
    }

    // ---------------------------------------------------------------- tải dữ liệu

    /**
     * Nạp lại danh sách học kỳ (có thể đã đổi ở tab khác) và thông tin sinh viên đang chọn,
     * rồi tải lại bảng. Lần đầu chọn sẵn học kỳ đang mở đăng ký, nếu không có thì học kỳ đầu tiên.
     * Mỗi lỗi chỉ báo một hộp thoại: không tải được học kỳ thì dừng, không tải tiếp bảng.
     */
    public void reloadLookups() {
        try {
            Semester current = view.getSelectedSemester();
            Integer keepId = current != null ? current.getId() : null;
            List<Semester> semesters = semesterService.findAll();
            if (keepId == null) {
                keepId = semesters.stream().filter(Semester::isOpen).map(Semester::getId)
                        .findFirst().orElse(null);
            }
            updatingSemesters = true;
            try {
                view.setSemesters(semesters, keepId);
            } finally {
                updatingSemesters = false;
            }
        } catch (BusinessException ex) {
            showLoadFailed();
            error("Không tải được danh sách học kỳ.\n" + ex.getMessage());
            return;
        }

        if (currentStudent != null) {
            try {
                // trạng thái, họ tên có thể vừa sửa ở tab Sinh viên; sinh viên có thể đã bị xóa
                Student reloaded = studentService.findById(currentStudent.getId());
                if (reloaded == null) {
                    clearStudent();
                } else {
                    currentStudent = reloaded;
                    view.setStudentInfo(reloaded);
                }
            } catch (BusinessException ex) {
                clearStudent();
                showLoadFailed();
                error("Không tải được thông tin sinh viên.\n" + ex.getMessage());
                return;
            }
        }
        refresh();
    }

    /**
     * Tải lại hai bảng, tổng tín chỉ và thời khóa biểu theo học kỳ và sinh viên đang chọn.
     * Chưa chọn sinh viên thì bảng trái liệt kê mọi lớp của học kỳ, bảng phải và lưới để trống.
     * Dùng 4 truy vấn cho cả học kỳ (lớp, lịch, sĩ số, đăng ký của sinh viên), không truy vấn
     * theo từng lớp, để giao diện không bị đơ khi học kỳ có nhiều lớp.
     */
    public void refresh() {
        Semester semester = view.getSelectedSemester();
        if (semester == null) {
            clearTables();
            view.setActionsEnabled(false);
            view.setStatusText("Chưa có học kỳ nào, hãy thêm học kỳ ở tab Học kỳ");
            return;
        }
        try {
            Map<Integer, Enrollment> enrollmentBySection = new HashMap<>();
            if (currentStudent != null) {
                for (Enrollment e : enrollmentService.findByStudentAndSemester(currentStudent.getId(), semester.getId())) {
                    enrollmentBySection.put(e.getSection().getId(), e);
                }
            }
            List<ClassSection> sections = sectionService.findBySemester(semester.getId());
            Map<Integer, List<Schedule>> schedulesBySection = scheduleService.findBySections(
                    sections.stream().map(ClassSection::getId).toList());
            Map<Integer, Integer> countBySection = enrollmentService.countBySemester(semester.getId());

            List<EnrollmentRow> available = new ArrayList<>();
            List<EnrollmentRow> registered = new ArrayList<>();
            List<Schedule> timetable = new ArrayList<>();
            int credits = 0;
            for (ClassSection section : sections) {
                List<Schedule> schedules = schedulesBySection.getOrDefault(section.getId(), List.of());
                int count = countBySection.getOrDefault(section.getId(), 0);
                Enrollment enrollment = enrollmentBySection.get(section.getId());
                if (enrollment == null) {
                    available.add(new EnrollmentRow(section, schedules, count));
                    continue;
                }
                EnrollmentRow row = new EnrollmentRow(section, schedules, count, enrollment.getId(),
                        hasAnyGrade(enrollment));
                registered.add(row);
                credits += row.credits();
                for (Schedule s : schedules) {
                    // buổi học do DAO trả về chỉ mang id lớp; gắn lớp đầy đủ để lưới hiện mã lớp
                    timetable.add(new Schedule(s.getId(), section, s.getDayOfWeek(),
                            s.getStartPeriod(), s.getEndPeriod(), s.getRoom()));
                }
            }

            availableModel.setItems(available);
            registeredModel.setItems(registered);
            timetableModel.setSchedules(timetable);
            view.setCredits(currentStudent != null ? credits : null, EnrollmentService.MAX_CREDITS_PER_SEMESTER);
            view.setActionsEnabled(semester.isOpen());
            view.setStatusText("Học kỳ " + semester.getSemesterCode()
                    + (semester.isOpen() ? " đang mở đăng ký" : " không mở đăng ký, chỉ xem được"));
        } catch (BusinessException ex) {
            showLoadFailed();
            error("Không tải được dữ liệu đăng ký.\n" + ex.getMessage());
        }
    }

    /** Xóa dữ liệu đang hiện để người dùng không thao tác trên số liệu cũ sau khi tải lỗi. */
    private void showLoadFailed() {
        clearTables();
        view.setActionsEnabled(false);
        view.setStatusText("Không tải được dữ liệu, hãy bấm Làm mới");
    }

    private void clearTables() {
        availableModel.setItems(List.of());
        registeredModel.setItems(List.of());
        timetableModel.setSchedules(List.of());
        // không biết tổng tín chỉ thật nên hiện "–", không hiện 0
        view.setCredits(null, EnrollmentService.MAX_CREDITS_PER_SEMESTER);
    }

    private void clearStudent() {
        currentStudent = null;
        view.setStudentInfo(null);
    }

    // ---------------------------------------------------------------- thao tác

    public void onFindStudent() {
        String code = view.getTxtStudentCode().getText();
        try {
            Student found = studentService.findByCode(code);
            if (found == null) {
                // bỏ sinh viên trước đó để không đăng ký/hủy nhầm cho người đó
                clearStudent();
                refresh();
                error("Không tìm thấy sinh viên có mã " + code.trim().toUpperCase());
                return;
            }
            currentStudent = found;
            view.getTxtStudentCode().setText(found.getStudentCode());
            view.setStudentInfo(found);
            refresh();
        } catch (ValidationException ex) {
            clearStudent();
            refresh();
            warning(ex.getMessage());
        } catch (BusinessException ex) {
            clearStudent();
            showLoadFailed();
            error(ex.getMessage());
        }
    }

    public void onRegister() {
        if (!requireStudentMatchesInput("đăng ký")) {
            return;
        }
        EnrollmentRow row = availableModel.getSelectedItem(view.getTblAvailable());
        if (row == null) {
            warning("Vui lòng chọn một lớp ở bảng \"Lớp có thể đăng ký\"!");
            return;
        }
        ClassSection section = row.section();
        try {
            enrollmentService.register(currentStudent.getId(), section.getId());
            info("Đã đăng ký lớp " + section + " cho sinh viên " + currentStudent.getStudentCode() + ".");
        } catch (ValidationException | BusinessException ex) {
            error("Không đăng ký được lớp " + section.getSectionCode() + ":\n" + ex.getMessage());
        }
        // tải lại cả khi lỗi: sĩ số, lịch có thể vừa đổi do người khác thao tác
        refresh();
    }

    public void onCancel() {
        if (!requireStudentMatchesInput("hủy đăng ký")) {
            return;
        }
        EnrollmentRow row = registeredModel.getSelectedItem(view.getTblRegistered());
        if (row == null) {
            warning("Vui lòng chọn một lớp ở bảng \"Lớp đã đăng ký\" để hủy!");
            return;
        }
        ClassSection section = row.section();
        // Kiểm tra trước khi hỏi xác nhận để không hỏi rồi mới từ chối; Service vẫn kiểm tra lại
        Semester semester = view.getSelectedSemester();
        if (semester == null || !semester.isOpen()) {
            error("Chỉ được hủy đăng ký trong học kỳ đang mở (BR-26)");
            return;
        }
        if (row.graded()) {
            error("Không thể hủy đăng ký lớp " + section.getSectionCode() + " vì đã có điểm (BR-15)");
            return;
        }
        int answer = dialogs.showConfirm(view, "Hủy đăng ký lớp " + section + " của sinh viên "
                + currentStudent.getStudentCode() + "?", TITLE_CONFIRM_CANCEL, JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            enrollmentService.cancel(row.enrollmentId());
            info("Đã hủy đăng ký lớp " + section.getSectionCode() + ".");
        } catch (ValidationException | BusinessException ex) {
            error("Không hủy được đăng ký lớp " + section.getSectionCode() + ":\n" + ex.getMessage());
        }
        refresh();
    }

    /**
     * Chỉ cho thao tác khi đã tìm được sinh viên và mã trong ô vẫn là mã của sinh viên đó.
     * Nếu người dùng đã gõ mã khác mà chưa bấm Tìm thì từ chối, tránh ghi nhầm sinh viên.
     */
    private boolean requireStudentMatchesInput(String action) {
        if (currentStudent == null) {
            warning("Vui lòng tìm và chọn sinh viên trước khi " + action + "!");
            return false;
        }
        String typed = view.getTxtStudentCode().getText().trim().toUpperCase();
        if (!typed.equals(currentStudent.getStudentCode())) {
            warning("Mã sinh viên trong ô (" + (typed.isEmpty() ? "trống" : typed)
                    + ") khác sinh viên đang chọn (" + currentStudent.getStudentCode()
                    + "). Hãy bấm Tìm trước khi " + action + ".");
            return false;
        }
        return true;
    }

    private static boolean hasAnyGrade(Enrollment e) {
        return e.getAttendance() != null || e.getMidterm() != null
                || e.getFinalExam() != null || e.getTotal() != null;
    }

    // ---------------------------------------------------------------- tiện ích

    public EnrollmentSectionTableModel getAvailableModel() {
        return availableModel;
    }

    public EnrollmentSectionTableModel getRegisteredModel() {
        return registeredModel;
    }

    public TimetableTableModel getTimetableModel() {
        return timetableModel;
    }

    public Student getCurrentStudent() {
        return currentStudent;
    }

    private void info(String message) {
        dialogs.info(view, message);
    }

    private void warning(String message) {
        dialogs.warning(view, message);
    }

    private void error(String message) {
        dialogs.error(view, message);
    }
}
