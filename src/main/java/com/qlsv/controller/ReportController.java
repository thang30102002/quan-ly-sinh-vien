package com.qlsv.controller;

import com.qlsv.exception.BusinessException;
import com.qlsv.exception.ValidationException;
import com.qlsv.model.Semester;
import com.qlsv.service.ReportService;
import com.qlsv.service.SemesterService;
import com.qlsv.service.StudentGpa;
import com.qlsv.view.RankDistributionTableModel;
import com.qlsv.view.ReportPanel;
import com.qlsv.view.SectionStatsTableModel;
import com.qlsv.view.StudentGpaTableModel;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Xử lý sự kiện của {@link ReportPanel} (UC10, #16). Chọn học kỳ thì tải dữ liệu của học kỳ một
 * lần; đổi lớp sinh hoạt, số N, ngưỡng cảnh báo hay cách gộp chỉ tính lại trên dữ liệu đã tải.
 */
public class ReportController {

    private final ReportPanel view;
    private final SemesterService semesterService;
    private final ReportService reportService;
    private final StudentGpaTableModel topModel = new StudentGpaTableModel();
    private final RankDistributionTableModel rankModel = new RankDistributionTableModel();
    private final SectionStatsTableModel sectionModel = new SectionStatsTableModel();
    private final StudentGpaTableModel warningModel = new StudentGpaTableModel();
    private DialogHandler dialogs = DialogHandler.swing();

    /** Dữ liệu học kỳ đang chọn; null nếu chưa chọn hoặc tải lỗi. */
    private ReportService.SemesterData data;

    /** Đang nạp combo bằng code, bỏ qua sự kiện chọn. */
    private boolean updating;

    public ReportController(ReportPanel view, SemesterService semesterService, ReportService reportService) {
        this.view = Objects.requireNonNull(view, "view");
        this.semesterService = Objects.requireNonNull(semesterService, "semesterService");
        this.reportService = Objects.requireNonNull(reportService, "reportService");
        view.setTableModels(topModel, rankModel, sectionModel, warningModel);
        view.setTopTitle(ReportService.DEFAULT_TOP_N);
        view.setWarningInfo(ReportService.DEFAULT_WARNING_THRESHOLD, 0);
        initEvents();
    }

    private void initEvents() {
        view.getCboSemester().addActionListener(e -> {
            if (!updating) {
                loadSemester();
            }
        });
        view.getCboClass().addActionListener(e -> {
            if (!updating) {
                recompute();
            }
        });
        view.getChkByCourse().addActionListener(e -> recompute());
        view.getBtnApply().addActionListener(e -> recompute());
        view.getTxtThreshold().addActionListener(e -> recompute());
        view.getBtnRefresh().addActionListener(e -> reloadLookups());
    }

    public void setDialogHandler(DialogHandler dialogs) {
        this.dialogs = Objects.requireNonNull(dialogs, "dialogs");
    }

    /**
     * Nạp lại danh sách học kỳ (có thể vừa đổi ở tab khác), giữ học kỳ đang chọn nếu còn, rồi tải
     * lại dữ liệu thống kê (điểm có thể vừa nhập ở tab Nhập điểm). Lần đầu chọn học kỳ gần nhất
     * đã đóng đăng ký, vì học kỳ đang mở thường chưa có điểm.
     */
    public void reloadLookups() {
        Semester current = view.getSelectedSemester();
        List<Semester> semesters;
        try {
            semesters = semesterService.findAll();
        } catch (BusinessException ex) {
            data = null;
            clearTables();
            dialogs.error(view, "Không tải được danh sách học kỳ.\n" + ex.getMessage());
            return;
        }
        Integer selectedId = current != null ? current.getId() : defaultSemesterId(semesters);
        updating = true;
        try {
            view.setSemesters(semesters, selectedId);
        } finally {
            updating = false;
        }
        loadSemester();
    }

    /** Học kỳ gần nhất đã đóng đăng ký; không có thì học kỳ đầu danh sách (mới nhất). */
    static Integer defaultSemesterId(List<Semester> semesters) {
        return semesters.stream()
                .filter(s -> !s.isOpen())
                .findFirst()
                .or(() -> semesters.stream().findFirst())
                .map(Semester::getId)
                .orElse(null);
    }

    /** Tải dữ liệu học kỳ đang chọn, nạp lại combo lớp sinh hoạt, rồi tính các bảng. */
    public void loadSemester() {
        Semester semester = view.getSelectedSemester();
        String currentClass = view.getSelectedClassName();
        data = null;
        if (semester != null) {
            try {
                data = reportService.loadSemester(semester.getId());
            } catch (BusinessException ex) {
                // Không giữ số liệu của học kỳ cũ dưới tên học kỳ mới
                setClassNames(List.of(), null);
                clearTables();
                view.setStatus("Chưa tải được dữ liệu");
                dialogs.error(view, "Không tải được dữ liệu thống kê học kỳ "
                        + semester.getSemesterCode() + ".\n" + ex.getMessage());
                return;
            }
        }
        setClassNames(data != null ? ReportService.classNames(data.enrollments()) : List.of(), currentClass);
        recompute();
    }

    /**
     * Tính lại 4 bảng từ dữ liệu đã tải theo bộ lọc hiện tại.
     *
     * @return false nếu số N hoặc ngưỡng cảnh báo không hợp lệ (đã báo lỗi, bảng giữ nguyên)
     */
    public boolean recompute() {
        int n;
        BigDecimal threshold;
        try {
            n = FormInputs.readInt(view.getSpnTopN(), "Số sinh viên cần xem (N)", null);
            threshold = ReportService.parseWarningThreshold(view.getTxtThreshold().getText());
        } catch (ValidationException ex) {
            dialogs.error(view, ex.getMessage());
            return false;
        }
        view.getTxtThreshold().setText(threshold.toPlainString());
        view.setTopTitle(n);

        if (data == null) {
            clearTables();
            view.setWarningInfo(threshold, 0);
            view.setStatus(view.getSelectedSemester() == null ? "Chưa có học kỳ" : " ");
            return true;
        }

        List<StudentGpa> gpas = ReportService.semesterGpas(data.enrollments(), view.getSelectedClassName());
        List<StudentGpa> warnings = ReportService.academicWarnings(gpas, threshold);
        topModel.setItems(ReportService.topByGpa(gpas, n));
        rankModel.setItems(ReportService.rankDistribution(gpas));
        warningModel.setItems(warnings);
        sectionModel.setItems(view.getChkByCourse().isSelected()
                ? ReportService.courseStats(data.sections(), data.enrollments())
                : ReportService.sectionStats(data.sections(), data.enrollments()));
        view.setWarningInfo(threshold, warnings.size());

        long withGpa = gpas.stream().filter(s -> s.gpa() != null).count();
        view.setStatus(gpas.size() + " sinh viên đăng ký · " + withGpa + " đã có GPA học kỳ");
        return true;
    }

    private void setClassNames(List<String> names, String selected) {
        updating = true;
        try {
            view.setClassNames(names, selected);
        } finally {
            updating = false;
        }
    }

    private void clearTables() {
        topModel.setItems(List.of());
        rankModel.setItems(List.of());
        sectionModel.setItems(List.of());
        warningModel.setItems(List.of());
    }

    StudentGpaTableModel getTopModel() { return topModel; }
    RankDistributionTableModel getRankModel() { return rankModel; }
    SectionStatsTableModel getSectionModel() { return sectionModel; }
    StudentGpaTableModel getWarningModel() { return warningModel; }
}
