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
import com.qlsv.view.UiStyles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Xử lý sự kiện của {@link ReportPanel} (UC10, #16). Chọn học kỳ thì tải dữ liệu của học kỳ một
 * lần; đổi lớp sinh hoạt, số N, ngưỡng cảnh báo hay cách gộp chỉ tính lại trên dữ liệu đã tải.
 * <p>
 * Số N và ngưỡng cảnh báo luôn dùng giá trị hợp lệ gần nhất, nên bảng luôn khớp với học kỳ, lớp
 * đang chọn: chỉ bấm "Xem" hoặc Enter ở ô ngưỡng mới báo lỗi khi ô nhập sai; đổi học kỳ, lớp,
 * cách gộp mà ô đang sai thì tính bằng giá trị cũ và ghi lại giá trị đó vào ô.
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

    /** Số N và ngưỡng cảnh báo hợp lệ gần nhất, dùng để tính các bảng. */
    private int topN = ReportService.DEFAULT_TOP_N;
    private BigDecimal threshold = ReportService.DEFAULT_WARNING_THRESHOLD;

    /** Đang nạp combo hoặc ghi ô nhập bằng code, bỏ qua sự kiện. */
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
        // Spinner chỉ đổi giá trị khi số hợp lệ (bấm mũi tên, Enter, rời ô) nên tính lại ngay
        view.getSpnTopN().addChangeListener(e -> {
            if (!updating) {
                recompute();
            }
        });
        view.getBtnApply().addActionListener(e -> applyInputs());
        view.getTxtThreshold().addActionListener(e -> applyInputs());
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
            // Không giữ học kỳ, lớp và số liệu cũ khi không tải được danh sách học kỳ
            data = null;
            updating = true;
            try {
                view.setSemesters(List.of(), null);
                view.setClassNames(List.of(), null);
            } finally {
                updating = false;
            }
            clearTables();
            view.setStatus("Chưa tải được dữ liệu");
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

    /** Như {@link #defaultSemesterId(List, LocalDate)} với ngày hôm nay. */
    static Integer defaultSemesterId(List<Semester> semesters) {
        return defaultSemesterId(semesters, LocalDate.now());
    }

    /**
     * Học kỳ chọn sẵn khi mở tab, xét theo thứ tự danh sách (mới nhất trước):
     * <ol>
     * <li>học kỳ đã bắt đầu (ngày bắt đầu không sau {@code today}) và đã đóng đăng ký;</li>
     * <li>không có thì học kỳ đã bắt đầu bất kỳ (vd học kỳ đang mở);</li>
     * <li>không có thì học kỳ đầu danh sách.</li>
     * </ol>
     * Bỏ qua học kỳ chưa bắt đầu vì chưa có điểm, kể cả khi chưa mở đăng ký.
     */
    static Integer defaultSemesterId(List<Semester> semesters, LocalDate today) {
        return semesters.stream()
                .filter(s -> started(s, today) && !s.isOpen())
                .findFirst()
                .or(() -> semesters.stream().filter(s -> started(s, today)).findFirst())
                .or(() -> semesters.stream().findFirst())
                .map(Semester::getId)
                .orElse(null);
    }

    private static boolean started(Semester semester, LocalDate today) {
        return semester.getStartDate() != null && !semester.getStartDate().isAfter(today);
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
     * Bấm "Xem" hoặc Enter ở ô ngưỡng: đọc số N và ngưỡng cảnh báo, sai thì báo lỗi và giữ nguyên
     * các bảng (vẫn đúng với học kỳ, lớp đang chọn).
     *
     * @return false nếu số N hoặc ngưỡng cảnh báo không hợp lệ
     */
    public boolean applyInputs() {
        int n;
        BigDecimal t;
        try {
            n = readTopN();
            t = readThreshold();
        } catch (ValidationException ex) {
            dialogs.error(view, ex.getMessage());
            return false;
        }
        topN = n;
        threshold = t;
        recompute();
        return true;
    }

    /**
     * Tính lại 4 bảng từ dữ liệu đã tải theo bộ lọc hiện tại. Ô N hoặc ô ngưỡng nào hợp lệ thì dùng
     * giá trị mới; ô nào sai thì dùng giá trị hợp lệ gần nhất và ghi lại vào ô, không báo lỗi.
     */
    public void recompute() {
        try {
            topN = readTopN();
        } catch (ValidationException ex) {
            // giữ topN cũ
        }
        try {
            threshold = readThreshold();
        } catch (ValidationException ex) {
            // giữ threshold cũ
        }
        showInputs();
        view.setTopTitle(topN);

        if (data == null) {
            clearTables();
            view.setStatus(view.getSelectedSemester() == null ? "Chưa có học kỳ" : " ");
            return;
        }

        List<StudentGpa> gpas = ReportService.semesterGpas(data.enrollments(), view.getSelectedClassName());
        List<StudentGpa> warnings = ReportService.academicWarnings(gpas, threshold);
        topModel.setItems(ReportService.topByGpa(gpas, topN));
        rankModel.setItems(ReportService.rankDistribution(gpas));
        warningModel.setItems(warnings);
        sectionModel.setItems(view.getChkByCourse().isSelected()
                ? ReportService.courseStats(data.sections(), data.enrollments())
                : ReportService.sectionStats(data.sections(), data.enrollments()));
        view.setWarningInfo(threshold, warnings.size());

        long withGpa = gpas.stream().filter(s -> s.gpa() != null).count();
        view.setStatus(gpas.size() + " sinh viên đăng ký · " + withGpa + " đã có GPA học kỳ");
    }

    /**
     * Đọc ô N. readInt gọi commitEdit nên spinner có thể phát sự kiện đổi giá trị; bỏ qua sự kiện
     * đó để không tính lại lồng nhau (lần tính lồng sẽ ghi đè ô ngưỡng đang sai trước khi kịp báo lỗi).
     */
    private int readTopN() {
        boolean previous = updating;
        updating = true;
        try {
            return FormInputs.readInt(view.getSpnTopN(), "Số sinh viên cần xem (N)", null);
        } finally {
            updating = previous;
        }
    }

    private BigDecimal readThreshold() {
        return ReportService.parseWarningThreshold(view.getTxtThreshold().getText());
    }

    /** Ghi số N và ngưỡng đang dùng vào ô nhập (ô đang sai thì trở về giá trị hợp lệ gần nhất). */
    private void showInputs() {
        updating = true;
        try {
            UiStyles.setSpinnerValue(view.getSpnTopN(), topN);
            view.getTxtThreshold().setText(threshold.toPlainString());
        } finally {
            updating = false;
        }
    }

    private void setClassNames(List<String> names, String selected) {
        updating = true;
        try {
            view.setClassNames(names, selected);
        } finally {
            updating = false;
        }
    }

    /** Xóa trắng 4 bảng, kể cả số sinh viên bị cảnh báo trên tên tab. */
    private void clearTables() {
        topModel.setItems(List.of());
        rankModel.setItems(List.of());
        sectionModel.setItems(List.of());
        warningModel.setItems(List.of());
        view.setWarningInfo(threshold, 0);
    }

    StudentGpaTableModel getTopModel() { return topModel; }
    RankDistributionTableModel getRankModel() { return rankModel; }
    SectionStatsTableModel getSectionModel() { return sectionModel; }
    StudentGpaTableModel getWarningModel() { return warningModel; }
}
