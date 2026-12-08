package com.qlsv.dao;

import com.qlsv.model.Enrollment;
import com.qlsv.model.Schedule;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * Truy cập bảng enrollments và lịch học đã đăng ký của sinh viên.
 */
public interface EnrollmentDAO {

    /**
     * Khóa dòng sinh viên rồi dòng lớp học phần cho tới khi transaction của {@code conn} kết thúc,
     * để các lượt đăng ký đồng thời của cùng sinh viên hoặc vào cùng lớp phải chạy lần lượt
     * (tránh vượt sĩ số BR-25, vượt tín chỉ BR-04, trùng lịch BR-22). Luôn khóa theo thứ tự
     * sinh viên → lớp để không bị deadlock. Phải gọi khi {@code conn} đã tắt auto-commit.
     */
    void lockForRegistration(Connection conn, int studentId, int sectionId) throws SQLException;

    void register(Enrollment enrollment) throws SQLException;

    void register(Connection conn, Enrollment enrollment) throws SQLException;

    boolean cancel(int enrollmentId) throws SQLException;

    boolean cancel(Connection conn, int enrollmentId) throws SQLException;

    Enrollment findById(int id) throws SQLException;

    Enrollment findById(Connection conn, int id) throws SQLException;

    List<Enrollment> findBySemester(int semesterId) throws SQLException;

    List<Enrollment> findBySemester(Connection conn, int semesterId) throws SQLException;

    List<Enrollment> findByStudentAndSemester(int studentId, int semesterId) throws SQLException;

    List<Enrollment> findByStudentAndSemester(Connection conn, int studentId, int semesterId) throws SQLException;

    /**
     * Mọi lượt đăng ký của một sinh viên ở mọi học kỳ, kèm lớp, học phần và học kỳ,
     * xếp theo ngày bắt đầu học kỳ rồi mã lớp (dùng cho bảng điểm cá nhân).
     */
    List<Enrollment> findByStudent(int studentId) throws SQLException;

    List<Enrollment> findBySection(int sectionId) throws SQLException;

    List<Enrollment> findBySection(Connection conn, int sectionId) throws SQLException;

    int countBySection(int sectionId) throws SQLException;

    int countBySection(Connection conn, int sectionId) throws SQLException;

    /**
     * Đếm sĩ số mọi lớp của học kỳ bằng một truy vấn.
     *
     * @return map id lớp → số sinh viên đã đăng ký; lớp chưa có ai đăng ký có giá trị 0
     */
    Map<Integer, Integer> countBySemester(int semesterId) throws SQLException;

    List<Schedule> findSchedulesByStudentAndSemester(int studentId, int semesterId) throws SQLException;

    List<Schedule> findSchedulesByStudentAndSemester(Connection conn, int studentId, int semesterId) throws SQLException;

    /**
     * Ghi điểm thành phần, tổng kết, điểm chữ, hệ 4 cho từng lượt đăng ký bằng một batch.
     *
     * @return số dòng bị ảnh hưởng của từng câu UPDATE, cùng thứ tự với {@code enrollments};
     *         0 nghĩa là lượt đăng ký không còn tồn tại
     */
    int[] updateGrades(List<Enrollment> enrollments) throws SQLException;

    /** Như {@link #updateGrades(List)} nhưng chạy trong transaction của {@code conn}. */
    int[] updateGrades(Connection conn, List<Enrollment> enrollments) throws SQLException;
}
