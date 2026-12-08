package com.qlsv.service;

import static com.qlsv.service.ServiceSupport.databaseError;

import com.qlsv.dao.ClassSectionDAO;
import com.qlsv.dao.ClassSectionDAOImpl;
import com.qlsv.dao.EnrollmentDAO;
import com.qlsv.dao.EnrollmentDAOImpl;
import com.qlsv.exception.ValidationException;
import com.qlsv.model.AcademicRank;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Student;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Thống kê, báo cáo theo học kỳ (UC10, mục 3.5 docs/yeu-cau.md): Top N sinh viên theo GPA học kỳ,
 * phân bố xếp loại học lực, tỉ lệ đạt/trượt theo lớp học phần hoặc học phần, danh sách cảnh báo học vụ.
 * <p>
 * Dữ liệu lấy một lần cho cả học kỳ ({@link #loadSemester}); các hàm thống kê là hàm tĩnh tính
 * bằng Java Stream trên dữ liệu đó và dùng lại {@link GpaCalculator}, {@link TranscriptService#isPassed},
 * {@link AcademicRank} để làm tròn, quy đổi và xếp loại giống hệt bảng điểm cá nhân.
 */
public class ReportService {

    /** Ngưỡng cảnh báo học vụ mặc định: GPA học kỳ dưới 1.00 (mục 3.5). */
    public static final BigDecimal DEFAULT_WARNING_THRESHOLD = new BigDecimal("1.00");

    /** Số sinh viên mặc định của bảng Top N. */
    public static final int DEFAULT_TOP_N = 10;

    /** Giới hạn trên của N, chỉ để ô nhập có khoảng hợp lý. */
    public static final int MAX_TOP_N = 1000;

    /** Các điểm chữ theo thứ tự từ cao xuống thấp (bảng quy đổi mục 5.2, BR-10). */
    public static final List<String> LETTERS = List.of("A", "B+", "B", "C+", "C", "D+", "D", "F");

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal MAX_GPA = new BigDecimal("4.00");
    private static final Pattern THRESHOLD_TEXT = Pattern.compile("\\d+([.,]\\d{1,2})?");

    /** Theo GPA giảm dần, bằng GPA thì theo mã sinh viên. */
    private static final Comparator<StudentGpa> BY_GPA_DESC = Comparator
            .comparing(StudentGpa::gpa, Comparator.reverseOrder())
            .thenComparing(s -> s.student().getStudentCode());

    /** Theo GPA tăng dần (nặng nhất lên đầu), bằng GPA thì theo mã sinh viên. */
    private static final Comparator<StudentGpa> BY_GPA_ASC = Comparator
            .comparing(StudentGpa::gpa)
            .thenComparing(s -> s.student().getStudentCode());

    /**
     * Dữ liệu một học kỳ để lập báo cáo.
     *
     * @param enrollments mọi lượt đăng ký trong học kỳ, kèm sinh viên, lớp, học phần
     * @param sections    mọi lớp học phần của học kỳ, kể cả lớp chưa có ai đăng ký
     */
    public record SemesterData(List<Enrollment> enrollments, List<ClassSection> sections) {

        public SemesterData {
            enrollments = List.copyOf(enrollments);
            sections = List.copyOf(sections);
        }
    }

    private final EnrollmentDAO enrollmentDAO;
    private final ClassSectionDAO sectionDAO;

    public ReportService() {
        this(new EnrollmentDAOImpl(), new ClassSectionDAOImpl());
    }

    public ReportService(EnrollmentDAO enrollmentDAO, ClassSectionDAO sectionDAO) {
        this.enrollmentDAO = Objects.requireNonNull(enrollmentDAO, "enrollmentDAO");
        this.sectionDAO = Objects.requireNonNull(sectionDAO, "sectionDAO");
    }

    /**
     * Tải lượt đăng ký và lớp học phần của một học kỳ.
     *
     * @throws com.qlsv.exception.BusinessException nếu lỗi CSDL
     */
    public SemesterData loadSemester(int semesterId) {
        try {
            return new SemesterData(enrollmentDAO.findBySemester(semesterId),
                    sectionDAO.findBySemester(semesterId));
        } catch (SQLException e) {
            throw databaseError("tải dữ liệu thống kê", e);
        }
    }

    // ------------------------------------------------------------------ theo sinh viên

    /** Các lớp sinh hoạt có sinh viên đăng ký trong học kỳ, xếp theo tên, không trùng. */
    public static List<String> classNames(List<Enrollment> enrollments) {
        Set<String> names = new TreeSet<>();
        for (Enrollment e : enrollments) {
            if (e.getStudent().getClassName() != null) {
                names.add(e.getStudent().getClassName());
            }
        }
        return new ArrayList<>(names);
    }

    /**
     * GPA học kỳ của từng sinh viên có đăng ký trong học kỳ (BR-12: tính mọi học phần có điểm
     * trong học kỳ; BR-13: chưa có điểm thì GPA null). Các lượt đăng ký phải cùng một học kỳ.
     *
     * @param className lớp sinh hoạt cần lọc; null hoặc rỗng là mọi lớp
     * @return xếp theo mã sinh viên, gồm cả sinh viên chưa có GPA
     */
    public static List<StudentGpa> semesterGpas(List<Enrollment> enrollments, String className) {
        String filter = ServiceSupport.trimToNull(className);
        Map<Integer, List<Enrollment>> byStudent = enrollments.stream()
                .filter(e -> filter == null || filter.equals(e.getStudent().getClassName()))
                .collect(Collectors.groupingBy(e -> e.getStudent().getId(), LinkedHashMap::new,
                        Collectors.toList()));

        List<StudentGpa> result = new ArrayList<>();
        for (List<Enrollment> list : byStudent.values()) {
            Student student = list.get(0).getStudent();
            BigDecimal gpa = GpaCalculator.calcGpa(list);
            int registered = list.stream().mapToInt(ReportService::credits).sum();
            int passed = list.stream().filter(TranscriptService::isPassed).mapToInt(ReportService::credits).sum();
            result.add(new StudentGpa(student, gpa, registered, passed, AcademicRank.of(gpa)));
        }
        result.sort(Comparator.comparing(s -> s.student().getStudentCode()));
        return result;
    }

    /**
     * Top N sinh viên có GPA học kỳ cao nhất; bằng GPA thì xếp theo mã sinh viên.
     * Sinh viên chưa có GPA không được xếp hạng.
     *
     * @throws ValidationException nếu n nhỏ hơn 1
     */
    public static List<StudentGpa> topByGpa(List<StudentGpa> gpas, int n) {
        if (n < 1) {
            throw new ValidationException("Số sinh viên cần xem (N) phải lớn hơn 0");
        }
        return gpas.stream()
                .filter(s -> s.gpa() != null)
                .sorted(BY_GPA_DESC)
                .limit(n)
                .toList();
    }

    /**
     * Số sinh viên theo từng mức xếp loại (mục 5.3), từ Xuất sắc đến Yếu, cuối cùng là dòng
     * "Chưa có điểm" (rank null). Tỉ lệ tính trên số sinh viên đã có GPA.
     */
    public static List<RankCount> rankDistribution(List<StudentGpa> gpas) {
        Map<AcademicRank, Integer> counts = new LinkedHashMap<>();
        for (AcademicRank rank : AcademicRank.values()) {
            counts.put(rank, 0);
        }
        int noGpa = 0;
        for (StudentGpa s : gpas) {
            if (s.rank() == null) {
                noGpa++;
            } else {
                counts.merge(s.rank(), 1, Integer::sum);
            }
        }
        int withGpa = gpas.size() - noGpa;
        List<RankCount> result = new ArrayList<>();
        counts.forEach((rank, count) -> result.add(new RankCount(rank, count, percent(count, withGpa))));
        result.add(new RankCount(null, noGpa, null));
        return result;
    }

    /**
     * Danh sách cảnh báo học vụ: sinh viên có GPA học kỳ <b>nhỏ hơn</b> ngưỡng (mặc định 1.00,
     * nên GPA đúng 1.00 không bị cảnh báo). Sinh viên chưa có GPA không bị cảnh báo (BR-13).
     *
     * @return GPA thấp nhất lên đầu, bằng GPA thì theo mã sinh viên
     */
    public static List<StudentGpa> academicWarnings(List<StudentGpa> gpas, BigDecimal threshold) {
        Objects.requireNonNull(threshold, "threshold");
        return gpas.stream()
                .filter(s -> s.gpa() != null && s.gpa().compareTo(threshold) < 0)
                .sorted(BY_GPA_ASC)
                .toList();
    }

    /**
     * Đọc ngưỡng cảnh báo người dùng nhập: số từ 0 đến 4, tối đa 2 chữ số thập phân, nhận cả
     * dấu chấm và dấu phẩy (vd "1", "1.5", "1,25").
     *
     * @return ngưỡng dạng 2 chữ số thập phân
     * @throws ValidationException nếu sai định dạng hoặc ngoài khoảng 0–4
     */
    public static BigDecimal parseWarningThreshold(String text) {
        String t = text == null ? "" : text.trim();
        if (!THRESHOLD_TEXT.matcher(t).matches()) {
            throw new ValidationException("Ngưỡng cảnh báo phải là số từ 0 đến 4, tối đa 2 chữ số thập phân");
        }
        BigDecimal value = new BigDecimal(t.replace(',', '.')).setScale(2, RoundingMode.UNNECESSARY);
        if (value.compareTo(MAX_GPA) > 0) {
            throw new ValidationException("Ngưỡng cảnh báo phải từ 0 đến 4");
        }
        return value;
    }

    // ------------------------------------------------------------------ theo lớp học phần

    /**
     * Thống kê từng lớp học phần của học kỳ (mục 3.5): sĩ số, số có điểm, đạt, trượt, tỉ lệ đạt,
     * điểm trung bình, phân bố điểm chữ. Lớp chưa có ai đăng ký vẫn có một dòng sĩ số 0.
     *
     * @return xếp theo mã lớp
     */
    public static List<SectionStats> sectionStats(List<ClassSection> sections, List<Enrollment> enrollments) {
        Map<Integer, List<Enrollment>> bySection = groupBySection(enrollments);
        return sections.stream()
                .sorted(Comparator.comparing(ClassSection::getSectionCode))
                .map(cs -> stats(cs.getSectionCode(), cs.getCourse(), 1,
                        bySection.getOrDefault(cs.getId(), List.of())))
                .toList();
    }

    /**
     * Như {@link #sectionStats} nhưng gộp mọi lớp của cùng một học phần (vd IT102-01 và
     * IT102-02 thành IT102).
     *
     * @return xếp theo mã học phần
     */
    public static List<SectionStats> courseStats(List<ClassSection> sections, List<Enrollment> enrollments) {
        Map<Integer, List<Enrollment>> bySection = groupBySection(enrollments);
        Map<Integer, List<ClassSection>> byCourse = sections.stream()
                .collect(Collectors.groupingBy(cs -> cs.getCourse().getId(), LinkedHashMap::new,
                        Collectors.toList()));
        List<SectionStats> result = new ArrayList<>();
        for (List<ClassSection> group : byCourse.values()) {
            Course course = group.get(0).getCourse();
            List<Enrollment> all = group.stream()
                    .flatMap(cs -> bySection.getOrDefault(cs.getId(), List.of()).stream())
                    .toList();
            result.add(stats(course.getCourseCode(), course, group.size(), all));
        }
        result.sort(Comparator.comparing(SectionStats::code));
        return result;
    }

    private static SectionStats stats(String code, Course course, int sectionCount, List<Enrollment> list) {
        List<BigDecimal> totals = list.stream()
                .map(Enrollment::getTotal)
                .filter(Objects::nonNull)
                .toList();
        int graded = totals.size();
        int passed = (int) list.stream().filter(TranscriptService::isPassed).count();

        Map<String, Integer> letters = new LinkedHashMap<>();
        for (String letter : LETTERS) {
            letters.put(letter, 0);
        }
        // Quy đổi lại từ điểm tổng kết (BR-10) như GpaCalculator.calcGpa, không đọc cột letter đã lưu
        for (BigDecimal total : totals) {
            letters.merge(GpaCalculator.toLetter(total), 1, Integer::sum);
        }

        BigDecimal average = graded == 0 ? null
                : totals.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(graded), 2, RoundingMode.HALF_UP);
        return new SectionStats(code, course, sectionCount, list.size(), graded, passed, graded - passed,
                percent(passed, graded), average, letters);
    }

    private static Map<Integer, List<Enrollment>> groupBySection(List<Enrollment> enrollments) {
        return enrollments.stream()
                .collect(Collectors.groupingBy(e -> e.getSection().getId()));
    }

    /** count / total × 100, làm tròn 1 chữ số nửa lên; null nếu total bằng 0. */
    static BigDecimal percent(int count, int total) {
        if (total == 0) {
            return null;
        }
        return BigDecimal.valueOf(count).multiply(HUNDRED)
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    private static int credits(Enrollment enrollment) {
        return enrollment.getSection().getCourse().getCredits();
    }
}
