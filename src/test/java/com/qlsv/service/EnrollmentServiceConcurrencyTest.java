package com.qlsv.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.dao.ClassSectionDAOImpl;
import com.qlsv.dao.CourseDAOImpl;
import com.qlsv.dao.EnrollmentDAOImpl;
import com.qlsv.dao.ScheduleDAOImpl;
import com.qlsv.dao.SemesterDAOImpl;
import com.qlsv.dao.StudentDAOImpl;
import com.qlsv.exception.BusinessException;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Gender;
import com.qlsv.model.Schedule;
import com.qlsv.model.Semester;
import com.qlsv.model.Student;
import com.qlsv.model.StudentStatus;
import com.qlsv.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Đăng ký đồng thời trên CSDL thật (qlsv_test): các lượt chạy cùng lúc không được
 * vượt sĩ số (BR-25) hay tạo trùng lịch (BR-22).
 */
class EnrollmentServiceConcurrencyTest {

    private static final int THREADS = 6;

    private final StudentDAOImpl studentDAO = new StudentDAOImpl();
    private final CourseDAOImpl courseDAO = new CourseDAOImpl();
    private final SemesterDAOImpl semesterDAO = new SemesterDAOImpl();
    private final ClassSectionDAOImpl sectionDAO = new ClassSectionDAOImpl();
    private final ScheduleDAOImpl scheduleDAO = new ScheduleDAOImpl();
    private final EnrollmentDAOImpl enrollmentDAO = new EnrollmentDAOImpl();
    private final EnrollmentService service = new EnrollmentService();

    @BeforeEach
    @AfterEach
    void cleanUp() throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            execute(conn, "DELETE FROM students WHERE student_code LIKE 'SV2096%'");
            execute(conn, "DELETE FROM class_sections WHERE course_id IN"
                    + " (SELECT id FROM courses WHERE course_code LIKE 'ZX8%')");
            execute(conn, "DELETE FROM courses WHERE course_code LIKE 'ZX8%'");
            execute(conn, "DELETE FROM semesters WHERE semester_code LIKE '2096-%'");
        }
    }

    @Test
    void register_nhieuSinhVienCungLucVaoLopConMotCho_khongVuotSiSoBR25() throws Exception {
        Semester sem = createOpenSemester("2096-1");
        Course course = createCourse("ZX801", 3);
        ClassSection section = createSection("ZX801-01", course, sem, 1);
        List<Student> students = new ArrayList<>();
        for (int i = 1; i <= THREADS; i++) {
            students.add(createStudent(String.format("SV2096%03d", i)));
        }

        List<Throwable> results = runConcurrently(i -> service.register(students.get(i).getId(), section.getId()));

        assertEquals(1, enrollmentDAO.countBySection(section.getId()));
        assertEquals(1, results.stream().filter(r -> r == null).count());
        for (Throwable r : results) {
            if (r != null) {
                assertTrue(r instanceof BusinessException && r.getMessage().contains("BR-25"),
                        "Mong đợi lỗi BR-25 nhưng nhận: " + r);
            }
        }
    }

    @Test
    void register_motSinhVienCungLucVaoNhieuLopTrungLich_chiDuocMotLopBR22() throws Exception {
        Semester sem = createOpenSemester("2096-2");
        Student student = createStudent("SV2096101");
        List<ClassSection> sections = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            Course course = createCourse("ZX81" + i, 2);
            ClassSection section = createSection("ZX81" + i + "-01", course, sem, 40);
            scheduleDAO.insert(new Schedule(section, 3, 1, 3, "P10" + i));
            sections.add(section);
        }

        List<Throwable> results = runConcurrently(i -> service.register(student.getId(), sections.get(i).getId()));

        assertEquals(1, enrollmentDAO.findByStudentAndSemester(student.getId(), sem.getId()).size());
        for (Throwable r : results) {
            if (r != null) {
                assertTrue(r instanceof BusinessException && r.getMessage().contains("BR-22"),
                        "Mong đợi lỗi BR-22 nhưng nhận: " + r);
            }
        }
    }

    @FunctionalInterface
    private interface IndexedTask {
        void run(int index) throws Exception;
    }

    /** Chạy {@link #THREADS} luồng xuất phát cùng lúc; phần tử null nghĩa là luồng đó thành công. */
    private static List<Throwable> runConcurrently(IndexedTask task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CyclicBarrier barrier = new CyclicBarrier(THREADS);
        try {
            List<Future<Throwable>> futures = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                final int index = i;
                futures.add(pool.submit(() -> {
                    barrier.await();
                    try {
                        task.run(index);
                        return null;
                    } catch (Exception e) {
                        return e;
                    }
                }));
            }
            List<Throwable> results = new ArrayList<>();
            for (Future<Throwable> f : futures) {
                results.add(f.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private Student createStudent(String code) throws SQLException {
        Student s = new Student(code, "Sinh viên " + code, LocalDate.of(2005, 5, 5), Gender.MALE,
                null, null, "CNTT-K25", 2096, StudentStatus.STUDYING);
        studentDAO.insert(s);
        return s;
    }

    private Semester createOpenSemester(String code) throws SQLException {
        Semester sem = new Semester(code, "Học kỳ test " + code,
                LocalDate.of(2096, 9, 1), LocalDate.of(2097, 1, 15), true);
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
