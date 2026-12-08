package com.qlsv.dao;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Gender;
import com.qlsv.model.Schedule;
import com.qlsv.model.Semester;
import com.qlsv.model.Student;
import com.qlsv.model.StudentStatus;
import com.qlsv.util.DBConnection;

import java.math.BigDecimal;
import java.sql.BatchUpdateException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnrollmentDAOImplTest {

    private final StudentDAOImpl studentDAO = new StudentDAOImpl();
    private final CourseDAOImpl courseDAO = new CourseDAOImpl();
    private final SemesterDAOImpl semesterDAO = new SemesterDAOImpl();
    private final ClassSectionDAOImpl sectionDAO = new ClassSectionDAOImpl();
    private final ScheduleDAOImpl scheduleDAO = new ScheduleDAOImpl();
    private final EnrollmentDAOImpl enrollmentDAO = new EnrollmentDAOImpl();

    @BeforeEach
    @AfterEach
    void cleanUp() throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            execute(conn, "DELETE FROM students WHERE student_code LIKE 'SV2097%'");
            execute(conn, "DELETE FROM class_sections WHERE course_id IN"
                    + " (SELECT id FROM courses WHERE course_code LIKE 'ZX9%')");
            execute(conn, "DELETE FROM courses WHERE course_code LIKE 'ZX9%'");
            execute(conn, "DELETE FROM semesters WHERE semester_code LIKE '2097-%'");
        }
    }

    @Test
    void registerFindCountAndCancel_thucThiDayDu() throws SQLException {
        Student st1 = createStudent("SV2097001", "Nguyễn Văn Test");
        Student st2 = createStudent("SV2097002", "Trần Thị Test");
        Semester sem = createSemester("2097-1", false);
        Course course = createCourse("ZX901", 3);
        ClassSection section = createSection("ZX901-01", course, sem, 30);
        scheduleDAO.insert(new Schedule(section, 2, 1, 3, "P101"));

        Enrollment e1 = new Enrollment(st1, section);
        Enrollment e2 = new Enrollment(st2, section);
        enrollmentDAO.register(e1);
        enrollmentDAO.register(e2);

        assertNotNull(e1.getId());
        assertEquals(2, enrollmentDAO.countBySection(section.getId()));
        assertEquals(2, enrollmentDAO.findBySemester(sem.getId()).size());
        assertEquals(2, enrollmentDAO.findBySection(section.getId()).size());

        Enrollment found = enrollmentDAO.findById(e1.getId());
        assertNotNull(found);
        assertEquals("SV2097001", found.getStudent().getStudentCode());
        assertEquals("ZX901-01", found.getSection().getSectionCode());

        List<Enrollment> byStudent = enrollmentDAO.findByStudentAndSemester(st1.getId(), sem.getId());
        assertEquals(1, byStudent.size());

        List<Schedule> schedules = enrollmentDAO.findSchedulesByStudentAndSemester(st1.getId(), sem.getId());
        assertEquals(1, schedules.size());
        assertEquals("ZX901-01", schedules.get(0).getSection().getSectionCode());

        assertTrue(enrollmentDAO.cancel(e1.getId()));
        assertNull(enrollmentDAO.findById(e1.getId()));
        assertFalse(enrollmentDAO.cancel(e1.getId()));
        assertEquals(1, enrollmentDAO.countBySection(section.getId()));
    }

    @Test
    void truyVanGop_demSiSoVaLayLichCaHocKy() throws SQLException {
        Student st = createStudent("SV2097004", "Phạm Văn Gộp");
        Semester sem = createSemester("2097-3", false);
        Course c1 = createCourse("ZX903", 3);
        Course c2 = createCourse("ZX904", 2);
        ClassSection busy = createSection("ZX903-01", c1, sem, 30);
        ClassSection empty = createSection("ZX904-01", c2, sem, 30);
        scheduleDAO.insert(new Schedule(busy, 4, 4, 6, "P2"));
        scheduleDAO.insert(new Schedule(busy, 2, 1, 3, "P1"));
        scheduleDAO.insert(new Schedule(empty, 3, 7, 9, "P3"));
        enrollmentDAO.register(new Enrollment(st, busy));

        Map<Integer, Integer> counts = enrollmentDAO.countBySemester(sem.getId());
        assertEquals(2, counts.size());
        assertEquals(1, counts.get(busy.getId()));
        assertEquals(0, counts.get(empty.getId()));

        List<Schedule> schedules = scheduleDAO.findBySections(List.of(busy.getId(), empty.getId()));
        assertEquals(3, schedules.size());
        assertEquals(busy.getId(), schedules.get(0).getSection().getId());
        assertEquals(2, schedules.get(0).getDayOfWeek());
        assertEquals(4, schedules.get(1).getDayOfWeek());
        assertEquals(1, scheduleDAO.findBySections(List.of(empty.getId())).size());
        assertTrue(scheduleDAO.findBySections(List.of()).isEmpty());
    }

    @Test
    void findByStudent_moiHocKy_xepTheoThoiGianRoiMaLop() throws SQLException {
        Student st = createStudent("SV2097005", "Võ Thị Bảng Điểm");
        Student other = createStudent("SV2097006", "Người Khác");
        Semester later = createSemester("2097-2", false);
        Semester earlier = new Semester("2097-1", "Học kỳ test 2097-1",
                LocalDate.of(2097, 1, 10), LocalDate.of(2097, 5, 30), false);
        semesterDAO.insert(earlier);
        Course c1 = createCourse("ZX905", 3);
        Course c2 = createCourse("ZX906", 2);
        enrollmentDAO.register(new Enrollment(st, createSection("ZX906-01", c2, later, 30)));
        enrollmentDAO.register(new Enrollment(st, createSection("ZX905-01", c1, later, 30)));
        ClassSection first = createSection("ZX905-02", c1, earlier, 30);
        enrollmentDAO.register(new Enrollment(st, first));
        enrollmentDAO.register(new Enrollment(other, first));
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE enrollments"
                     + " SET attendance = 3.0, midterm = 3.0, final_exam = 3.0, total = 3.0, letter = 'F', gpa4 = 0.0"
                     + " WHERE student_id = ? AND section_id = ?")) {
            ps.setInt(1, st.getId());
            ps.setInt(2, first.getId());
            ps.executeUpdate();
        }

        List<Enrollment> list = enrollmentDAO.findByStudent(st.getId());

        assertEquals(3, list.size());
        assertEquals("ZX905-02", list.get(0).getSection().getSectionCode());
        assertEquals("2097-1", list.get(0).getSection().getSemester().getSemesterCode());
        assertEquals(0, new BigDecimal("3.0").compareTo(list.get(0).getTotal()));
        assertEquals("F", list.get(0).getLetter());
        assertEquals(3, list.get(0).getSection().getCourse().getCredits());
        assertEquals("ZX905-01", list.get(1).getSection().getSectionCode());
        assertEquals("ZX906-01", list.get(2).getSection().getSectionCode());
        assertNull(list.get(2).getTotal());
        assertTrue(enrollmentDAO.findByStudent(-1).isEmpty());
    }

    @Test
    void transaction_rollbackKhiKhongCommit() throws SQLException {
        Student st = createStudent("SV2097003", "Lê Văn Rollback");
        Semester sem = createSemester("2097-2", false);
        Course course = createCourse("ZX902", 3);
        ClassSection section = createSection("ZX902-01", course, sem, 30);

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            enrollmentDAO.register(conn, new Enrollment(st, section));
            assertEquals(1, enrollmentDAO.countBySection(conn, section.getId()));
            conn.rollback();
            conn.setAutoCommit(true);
        }

        assertEquals(0, enrollmentDAO.countBySection(section.getId()));
    }

    @Test
    void updateGrades_batchCommitVaRollbackKhiLoi() throws SQLException {
        Student st1 = createStudent("SV2097004", "Nguyễn Văn Điểm 1");
        Student st2 = createStudent("SV2097005", "Trần Thị Điểm 2");
        Semester sem = createSemester("2097-3", false);
        Course course = createCourse("ZX905", 3);
        ClassSection section = createSection("ZX905-01", course, sem, 30);

        Enrollment e1 = new Enrollment(st1, section);
        Enrollment e2 = new Enrollment(st2, section);
        enrollmentDAO.register(e1);
        enrollmentDAO.register(e2);

        e1.setAttendance(new BigDecimal("9.0"));
        e1.setMidterm(new BigDecimal("7.0"));
        e1.setFinalExam(new BigDecimal("6.5"));
        e1.setTotal(new BigDecimal("6.9"));
        e1.setLetter("C+");
        e1.setGpa4(new BigDecimal("2.5"));

        e2.setAttendance(new BigDecimal("10.0"));
        e2.setMidterm(new BigDecimal("8.0"));
        e2.setFinalExam(new BigDecimal("8.5"));
        e2.setTotal(new BigDecimal("8.5"));
        e2.setLetter("A");
        e2.setGpa4(new BigDecimal("4.0"));

        int[] counts = enrollmentDAO.updateGrades(List.of(e1, e2));
        assertArrayEquals(new int[]{1, 1}, counts);

        Enrollment saved1 = enrollmentDAO.findById(e1.getId());
        Enrollment saved2 = enrollmentDAO.findById(e2.getId());
        assertEquals(new BigDecimal("6.9"), saved1.getTotal());
        assertEquals("C+", saved1.getLetter());
        assertEquals(new BigDecimal("8.5"), saved2.getTotal());
        assertEquals("A", saved2.getLetter());

        e1.setTotal(new BigDecimal("9.9"));
        e2.setAttendance(new BigDecimal("11.0"));
        BatchUpdateException ex = assertThrows(BatchUpdateException.class,
                () -> enrollmentDAO.updateGrades(List.of(e1, e2)));
        // Lỗi thật của PostgreSQL nằm ở getNextException(); GradeService dựa vào mã này để báo tiếng Việt
        assertEquals("23514", ex.getNextException().getSQLState());

        assertEquals(new BigDecimal("6.9"), enrollmentDAO.findById(e1.getId()).getTotal());
        assertEquals(new BigDecimal("10.0"), enrollmentDAO.findById(e2.getId()).getAttendance());
    }

    @Test
    void updateGrades_luotDangKyKhongConTonTai_traVeSoDong0() throws SQLException {
        Student st = createStudent("SV2097006", "Lê Văn Điểm 3");
        Semester sem = createSemester("2097-1", false);
        Course course = createCourse("ZX906", 3);
        ClassSection section = createSection("ZX906-01", course, sem, 30);

        Enrollment e = new Enrollment(st, section);
        enrollmentDAO.register(e);
        assertTrue(enrollmentDAO.cancel(e.getId()));

        e.setAttendance(new BigDecimal("8.0"));
        assertArrayEquals(new int[]{0}, enrollmentDAO.updateGrades(List.of(e)));
    }

    private Student createStudent(String code, String name) throws SQLException {
        Student s = new Student(code, name, LocalDate.of(2005, 5, 5), Gender.MALE,
                null, null, "CNTT-K25", 2097, StudentStatus.STUDYING);
        studentDAO.insert(s);
        return s;
    }

    private Semester createSemester(String code, boolean open) throws SQLException {
        Semester sem = new Semester(code, "Học kỳ test " + code,
                LocalDate.of(2097, 9, 1), LocalDate.of(2098, 1, 15), open);
        semesterDAO.insert(sem);
        return sem;
    }

    private Course createCourse(String code, int credits) throws SQLException {
        Course c = new Course(code, "Môn " + code, credits, null);
        courseDAO.insert(c);
        return c;
    }

    private ClassSection createSection(String code, Course c, Semester s, int max) throws SQLException {
        ClassSection cs = new ClassSection(code, c, s, "GV Test", max);
        sectionDAO.insert(cs);
        return cs;
    }

    private static void execute(Connection conn, String sql) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.executeUpdate();
        }
    }
}
