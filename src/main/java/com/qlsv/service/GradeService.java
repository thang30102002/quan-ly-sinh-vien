package com.qlsv.service;

import static com.qlsv.service.ServiceSupport.databaseError;

import com.qlsv.dao.EnrollmentDAO;
import com.qlsv.dao.EnrollmentDAOImpl;
import com.qlsv.exception.ValidationException;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Student;
import com.qlsv.util.DBConnection;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Nghiệp vụ nhập điểm theo lớp học phần (BR-08, BR-09, BR-10, BR-11).
 */
public class GradeService {

    private final EnrollmentDAO enrollmentDAO;
    private final ServiceSupport.ConnectionSupplier connectionSupplier;

    public GradeService() {
        this(new EnrollmentDAOImpl(), DBConnection::getConnection);
    }

    public GradeService(EnrollmentDAO enrollmentDAO) {
        this(enrollmentDAO, ServiceSupport::createNoOpConnection);
    }

    GradeService(EnrollmentDAO enrollmentDAO, ServiceSupport.ConnectionSupplier connectionSupplier) {
        this.enrollmentDAO = Objects.requireNonNull(enrollmentDAO, "enrollmentDAO");
        this.connectionSupplier = Objects.requireNonNull(connectionSupplier, "connectionSupplier");
    }

    public List<Enrollment> findBySection(int sectionId) {
        try {
            return enrollmentDAO.findBySection(sectionId);
        } catch (SQLException e) {
            throw databaseError("tải bảng điểm lớp học phần", e);
        }
    }

    public void saveSectionGrades(List<Enrollment> enrollments) {
        if (enrollments == null || enrollments.isEmpty()) {
            return;
        }
        ServiceSupport.runInTransaction(connectionSupplier, "lưu bảng điểm lớp học phần", conn -> {
            List<Enrollment> prepared = new ArrayList<>(enrollments.size());
            for (Enrollment source : enrollments) {
                prepared.add(prepareForSave(source));
            }
            enrollmentDAO.updateGrades(conn, prepared);
            return null;
        }, null);
    }

    public static BigDecimal parseScore(Object value, String fieldLabel) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal bd) {
            validateComponent(fieldLabel, bd);
            return normalizeScale(bd);
        }
        String text = value.toString().trim();
        if (text.isEmpty()) {
            return null;
        }
        BigDecimal parsed;
        try {
            parsed = new BigDecimal(text);
        } catch (NumberFormatException e) {
            throw new ValidationException(fieldLabel + " phải là số trong khoảng 0 đến 10 (BR-08)");
        }
        validateComponent(fieldLabel, parsed);
        return normalizeScale(parsed);
    }

    private static Enrollment prepareForSave(Enrollment source) {
        if (source == null || source.getId() == null) {
            throw new ValidationException("Thiếu thông tin lượt đăng ký để lưu điểm");
        }
        BigDecimal total;
        try {
            // BR-08: kiểm tra trên giá trị gốc. Làm tròn trước thì 10.04, -0.04, 8.25 sẽ lọt qua
            total = GpaCalculator.calcTotal(
                    source.getAttendance(), source.getMidterm(), source.getFinalExam());
        } catch (ValidationException e) {
            throw new ValidationException(studentPrefix(source.getStudent()) + e.getMessage());
        }
        // Đã qua kiểm tra nên có tối đa 1 chữ số thập phân, setScale(1) không làm đổi giá trị
        BigDecimal attendance = normalizeScale(source.getAttendance());
        BigDecimal midterm = normalizeScale(source.getMidterm());
        BigDecimal finalExam = normalizeScale(source.getFinalExam());
        String letter = GpaCalculator.toLetter(total);
        BigDecimal gpa4 = GpaCalculator.toGpa4(total);

        source.setAttendance(attendance);
        source.setMidterm(midterm);
        source.setFinalExam(finalExam);
        source.setTotal(total);
        source.setLetter(letter);
        source.setGpa4(gpa4);

        return new Enrollment(source.getId(), source.getStudent(), source.getSection(),
                source.getRegisteredAt(), attendance, midterm, finalExam, total, letter, gpa4);
    }

    private static void validateComponent(String fieldLabel, BigDecimal score) {
        if (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(BigDecimal.TEN) > 0) {
            throw new ValidationException(fieldLabel + " phải từ 0 đến 10 (BR-08)");
        }
        if (score.stripTrailingZeros().scale() > 1) {
            throw new ValidationException(fieldLabel + " chỉ được có tối đa 1 chữ số thập phân (BR-08)");
        }
    }

    private static BigDecimal normalizeScale(BigDecimal score) {
        return score == null ? null : score.setScale(1, RoundingMode.HALF_UP);
    }

    private static String studentPrefix(Student student) {
        if (student == null || student.getStudentCode() == null) {
            return "";
        }
        if (student.getFullName() != null && !student.getFullName().isBlank()) {
            return student.getStudentCode() + " (" + student.getFullName() + "): ";
        }
        return student.getStudentCode() + ": ";
    }
}
