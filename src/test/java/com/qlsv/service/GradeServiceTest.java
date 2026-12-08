package com.qlsv.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.exception.BusinessException;
import com.qlsv.exception.ValidationException;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Gender;
import com.qlsv.model.Semester;
import com.qlsv.model.Student;
import com.qlsv.model.StudentStatus;
import com.qlsv.testutil.FakeEnrollmentDAO;
import com.qlsv.testutil.FakeScheduleDAO;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.BatchUpdateException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GradeServiceTest {

    private FakeEnrollmentDAO enrollmentDAO;
    private RecordingTransaction tx;
    private GradeService service;
    private ClassSection section;

    @BeforeEach
    void setUp() {
        enrollmentDAO = new FakeEnrollmentDAO(new FakeScheduleDAO());
        tx = new RecordingTransaction();
        service = new GradeService(enrollmentDAO, tx::connection);

        Semester semester = new Semester(1, "2026-1", "HK1",
                LocalDate.of(2026, 9, 1), LocalDate.of(2027, 1, 15), true);
        Course course = new Course(1, "IT101", "Nhập môn lập trình", 3, null);
        section = new ClassSection(1, "IT101-01", course, semester, "GV A", 40);
    }

    @Test
    void saveSectionGrades_hopLe_tinhBangGpaCalculatorVaCommit() throws SQLException {
        Enrollment e1 = registerStudent(1, "SV2026001", "Nguyễn Văn An");
        Enrollment e2 = registerStudent(2, "SV2026002", "Trần Thị Bình");

        e1.setAttendance(new BigDecimal("9.0"));
        e1.setMidterm(new BigDecimal("7.0"));
        e1.setFinalExam(new BigDecimal("6.5"));

        e2.setAttendance(new BigDecimal("8.0"));
        e2.setMidterm(null);
        e2.setFinalExam(null);

        service.saveSectionGrades(List.of(e1, e2));

        Enrollment saved1 = enrollmentDAO.findById(e1.getId());
        assertEquals(new BigDecimal("6.9"), saved1.getTotal());
        assertEquals("C+", saved1.getLetter());
        assertEquals(new BigDecimal("2.5"), saved1.getGpa4());

        Enrollment saved2 = enrollmentDAO.findById(e2.getId());
        assertEquals(new BigDecimal("8.0"), saved2.getAttendance());
        assertNull(saved2.getTotal());
        assertNull(saved2.getLetter());
        assertNull(saved2.getGpa4());

        assertTrue(tx.autoCommitDisabled);
        assertTrue(tx.committed);
        assertFalse(tx.rolledBack);
        assertTrue(tx.closed);
    }

    @Test
    void saveSectionGrades_lamTronNuaLen_tinhChinhXac() throws SQLException {
        Enrollment e = registerStudent(1, "SV2026001", "Nguyễn Văn An");
        e.setAttendance(new BigDecimal("3.5"));
        e.setMidterm(new BigDecimal("4.0"));
        e.setFinalExam(new BigDecimal("4.0"));

        service.saveSectionGrades(List.of(e));

        Enrollment saved = enrollmentDAO.findById(e.getId());
        assertEquals(new BigDecimal("4.0"), saved.getTotal());
        assertEquals("D", saved.getLetter());
        assertEquals(new BigDecimal("1.0"), saved.getGpa4());
    }

    @Test
    void saveSectionGrades_motDongSai_rollbackVaKhongLuuDongNao() throws SQLException {
        Enrollment e1 = registerStudent(1, "SV2026001", "Nguyễn Văn An");
        Enrollment e2 = registerStudent(2, "SV2026002", "Trần Thị Bình");

        e1.setAttendance(new BigDecimal("9.0"));
        e1.setMidterm(new BigDecimal("9.0"));
        e1.setFinalExam(new BigDecimal("9.0"));

        e2.setAttendance(new BigDecimal("10.5"));
        e2.setMidterm(new BigDecimal("8.0"));
        e2.setFinalExam(new BigDecimal("8.0"));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.saveSectionGrades(List.of(e1, e2)));
        assertTrue(ex.getMessage().contains("SV2026002"));
        assertTrue(ex.getMessage().contains("BR-08"));
        assertTrue(tx.autoCommitDisabled);
        assertFalse(tx.committed);
        assertTrue(tx.rolledBack);
        assertNull(enrollmentDAO.findById(e1.getId()).getTotal());
        assertNull(enrollmentDAO.findById(e2.getId()).getAttendance());
    }

    @Test
    void saveSectionGrades_BR08_kiemTraTruocKhiLamTron() throws SQLException {
        assertInvalidComponent("10.04", "8.0", "8.0", "0 đến 10");
        assertInvalidComponent("8.0", "-0.04", "8.0", "0 đến 10");
        assertInvalidComponent("8.0", "8.0", "8.25", "1 chữ số thập phân");
    }

    private void assertInvalidComponent(String attendance, String midterm, String finalExam,
                                        String expectedMessage) throws SQLException {
        enrollmentDAO.byId.clear();
        Enrollment e = registerStudent(1, "SV2026001", "Nguyễn Văn An");
        e.setAttendance(new BigDecimal(attendance));
        e.setMidterm(new BigDecimal(midterm));
        e.setFinalExam(new BigDecimal(finalExam));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.saveSectionGrades(List.of(e)));
        assertTrue(ex.getMessage().contains(expectedMessage), ex.getMessage());
        assertTrue(ex.getMessage().contains("BR-08"));
        assertNull(enrollmentDAO.findById(e.getId()).getAttendance());
    }

    @Test
    void saveSectionGrades_loiSqlKhiBatch_rollbackVaNemBusinessException() throws SQLException {
        Enrollment e = registerStudent(1, "SV2026001", "Nguyễn Văn An");
        e.setAttendance(new BigDecimal("8.0"));
        e.setMidterm(new BigDecimal("8.0"));
        e.setFinalExam(new BigDecimal("8.0"));
        enrollmentDAO.failOnUpdateGrades = new SQLException("db failure", "08006");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.saveSectionGrades(List.of(e)));
        assertTrue(ex.getMessage().contains("Chưa có điểm nào được lưu"), ex.getMessage());
        assertFalse(ex.getMessage().contains("db failure"), "Không hiện thông báo gốc của CSDL");
        assertTrue(tx.rolledBack);
        assertFalse(tx.committed);
        assertNull(enrollmentDAO.findById(e.getId()).getTotal());
    }

    @Test
    void saveSectionGrades_viPhamCheckTrongBatch_baoTiengVietKemMaBR() throws SQLException {
        Enrollment e = registerStudent(1, "SV2026001", "Nguyễn Văn An");
        e.setAttendance(new BigDecimal("8.0"));
        BatchUpdateException batch = new BatchUpdateException(
                "Batch entry 0 UPDATE enrollments SET ... was aborted", "23514", new int[]{-3});
        batch.setNextException(new SQLException(
                "ERROR: new row for relation \"enrollments\" violates check constraint", "23514"));
        enrollmentDAO.failOnUpdateGrades = batch;

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.saveSectionGrades(List.of(e)));
        assertTrue(ex.getMessage().contains("BR-08"), ex.getMessage());
        assertTrue(ex.getMessage().contains("BR-09"));
        assertTrue(ex.getMessage().contains("BR-10"));
        assertFalse(ex.getMessage().contains("Batch entry"));
        assertFalse(ex.getMessage().contains("ERROR"));
        assertTrue(tx.rolledBack);
    }

    @Test
    void saveSectionGrades_luotDangKyDaBiXoa_rollbackVaNeuTenSinhVien() throws SQLException {
        Enrollment e1 = registerStudent(1, "SV2026001", "Nguyễn Văn An");
        Enrollment e2 = registerStudent(2, "SV2026002", "Trần Thị Bình");
        enrollmentDAO.byId.remove(e2.getId());

        e1.setAttendance(new BigDecimal("9.0"));
        e2.setAttendance(new BigDecimal("8.0"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.saveSectionGrades(List.of(e1, e2)));
        assertTrue(ex.getMessage().contains("SV2026002"), ex.getMessage());
        assertTrue(ex.getMessage().contains("không còn tồn tại"));
        assertTrue(tx.rolledBack);
        assertFalse(tx.committed);
    }

    @Test
    void parseScore_kiemTraDinhDangVaBienBR08() {
        assertNull(GradeService.parseScore(null, "Điểm chuyên cần"));
        assertNull(GradeService.parseScore("   ", "Điểm chuyên cần"));
        assertEquals(new BigDecimal("0.0"), GradeService.parseScore("0", "Điểm chuyên cần"));
        assertEquals(new BigDecimal("10.0"), GradeService.parseScore("10", "Điểm chuyên cần"));
        assertEquals(new BigDecimal("8.5"), GradeService.parseScore(" 8.50 ", "Điểm chuyên cần"));

        assertThrows(ValidationException.class, () -> GradeService.parseScore("abc", "Điểm chuyên cần"));
        assertThrows(ValidationException.class, () -> GradeService.parseScore("-0.1", "Điểm chuyên cần"));
        assertThrows(ValidationException.class, () -> GradeService.parseScore("10.1", "Điểm chuyên cần"));
        assertThrows(ValidationException.class, () -> GradeService.parseScore("8.25", "Điểm chuyên cần"));
    }

    private Enrollment registerStudent(int id, String code, String name) throws SQLException {
        Student student = new Student(id, code, name, LocalDate.of(2006, 1, 1),
                Gender.MALE, null, null, "CNTT-K24A", 2024, StudentStatus.STUDYING);
        Enrollment enrollment = new Enrollment(student, section);
        enrollmentDAO.register(enrollment);
        return enrollmentDAO.findById(enrollment.getId());
    }

    private static final class RecordingTransaction {
        boolean autoCommitDisabled;
        boolean committed;
        boolean rolledBack;
        boolean closed;

        Connection connection() {
            return (Connection) Proxy.newProxyInstance(
                    Connection.class.getClassLoader(),
                    new Class<?>[]{Connection.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "setAutoCommit" -> {
                            if (Boolean.FALSE.equals(args[0])) {
                                autoCommitDisabled = true;
                            }
                            yield null;
                        }
                        case "commit" -> {
                            committed = true;
                            yield null;
                        }
                        case "rollback" -> {
                            rolledBack = true;
                            yield null;
                        }
                        case "close" -> {
                            closed = true;
                            yield null;
                        }
                        case "getAutoCommit" -> !autoCommitDisabled;
                        case "isClosed" -> closed;
                        default -> null;
                    });
        }
    }
}
