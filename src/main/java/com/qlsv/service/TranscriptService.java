package com.qlsv.service;

import static com.qlsv.service.ServiceSupport.databaseError;

import com.qlsv.dao.EnrollmentDAO;
import com.qlsv.dao.EnrollmentDAOImpl;
import com.qlsv.model.AcademicRank;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Semester;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Lập bảng điểm cá nhân: GPA học kỳ, GPA tích lũy, số tín chỉ tích lũy và xếp loại học lực
 * (BR-11, BR-12, BR-13, mục 5.3 docs/yeu-cau.md). Điểm hệ 4 lấy qua {@link GpaCalculator}.
 */
public class TranscriptService {

    /** Thứ tự học kỳ: theo ngày bắt đầu, cùng ngày thì theo mã; trong học kỳ theo mã lớp. */
    private static final Comparator<Enrollment> CHRONOLOGICAL = Comparator
            .comparing((Enrollment e) -> e.getSection().getSemester().getStartDate(),
                    Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(e -> e.getSection().getSemester().getSemesterCode())
            .thenComparing(e -> e.getSection().getSectionCode());

    private final EnrollmentDAO enrollmentDAO;

    public TranscriptService() {
        this(new EnrollmentDAOImpl());
    }

    public TranscriptService(EnrollmentDAO enrollmentDAO) {
        this.enrollmentDAO = Objects.requireNonNull(enrollmentDAO, "enrollmentDAO");
    }

    /**
     * Bảng điểm của một sinh viên. Sinh viên chưa đăng ký lớp nào thì bảng điểm rỗng, GPA null.
     *
     * @throws com.qlsv.exception.BusinessException nếu lỗi CSDL
     */
    public Transcript getTranscript(int studentId) {
        try {
            return buildTranscript(enrollmentDAO.findByStudent(studentId));
        } catch (SQLException e) {
            throw databaseError("tải bảng điểm", e);
        }
    }

    /**
     * Lập bảng điểm từ các lượt đăng ký của <b>một</b> sinh viên; không dùng CSDL.
     * Mỗi lượt phải kèm lớp, học phần (để lấy tín chỉ) và học kỳ.
     */
    public static Transcript buildTranscript(List<Enrollment> enrollments) {
        List<Enrollment> sorted = new ArrayList<>(enrollments);
        sorted.sort(CHRONOLOGICAL);

        Map<Integer, List<Enrollment>> bySemester = new LinkedHashMap<>();
        Map<Integer, Semester> semesters = new LinkedHashMap<>();
        for (Enrollment e : sorted) {
            Semester semester = e.getSection().getSemester();
            bySemester.computeIfAbsent(semester.getId(), id -> new ArrayList<>()).add(e);
            semesters.putIfAbsent(semester.getId(), semester);
        }

        List<SemesterTranscript> result = new ArrayList<>();
        for (Map.Entry<Integer, List<Enrollment>> entry : bySemester.entrySet()) {
            result.add(buildSemester(semesters.get(entry.getKey()), entry.getValue()));
        }

        List<Enrollment> best = bestAttempts(sorted);
        BigDecimal cumulativeGpa = GpaCalculator.calcGpa(best);
        int accumulatedCredits = best.stream()
                .filter(TranscriptService::isPassed)
                .mapToInt(TranscriptService::credits)
                .sum();
        return new Transcript(result, cumulativeGpa, accumulatedCredits, AcademicRank.of(cumulativeGpa));
    }

    /** BR-12: GPA học kỳ tính mọi học phần có điểm trong học kỳ, kể cả môn học lại. */
    private static SemesterTranscript buildSemester(Semester semester, List<Enrollment> enrollments) {
        BigDecimal gpa = GpaCalculator.calcGpa(enrollments);
        int registered = enrollments.stream().mapToInt(TranscriptService::credits).sum();
        int passed = enrollments.stream()
                .filter(TranscriptService::isPassed)
                .mapToInt(TranscriptService::credits)
                .sum();
        return new SemesterTranscript(semester, enrollments, gpa, registered, passed, AcademicRank.of(gpa));
    }

    /**
     * BR-12: mỗi học phần chỉ giữ lần học có điểm tổng kết cao nhất; lần chưa có điểm bỏ qua.
     * Hai lần bằng điểm thì giữ lần sau (kết quả GPA và tín chỉ như nhau).
     *
     * @param sorted các lượt đăng ký đã xếp theo thời gian
     */
    static List<Enrollment> bestAttempts(List<Enrollment> sorted) {
        Map<Integer, Enrollment> best = new LinkedHashMap<>();
        for (Enrollment e : sorted) {
            if (e.getTotal() == null) {
                continue;
            }
            Integer courseId = e.getSection().getCourse().getId();
            Enrollment current = best.get(courseId);
            if (current == null || e.getTotal().compareTo(current.getTotal()) >= 0) {
                best.put(courseId, e);
            }
        }
        return new ArrayList<>(best.values());
    }

    /**
     * BR-11: đạt khi điểm tổng kết (sau khi làm tròn) từ 4.0 trở lên, tức điểm hệ 4 lớn hơn 0.
     *
     * @return false nếu trượt hoặc chưa có điểm tổng kết
     */
    public static boolean isPassed(Enrollment enrollment) {
        BigDecimal gpa4 = GpaCalculator.toGpa4(enrollment.getTotal());
        return gpa4 != null && gpa4.signum() > 0;
    }

    private static int credits(Enrollment enrollment) {
        return enrollment.getSection().getCourse().getCredits();
    }
}
