package com.qlsv.testutil;

import com.qlsv.dao.EnrollmentDAO;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Schedule;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FakeEnrollmentDAO implements EnrollmentDAO {

    public final Map<Integer, Enrollment> byId = new LinkedHashMap<>();
    private final FakeScheduleDAO scheduleDAO;
    private int nextId = 1;
    public SQLException failOnRegister;
    public SQLException failOnUpdateGrades;
    public SQLException failOnFindBySemester;

    public FakeEnrollmentDAO(FakeScheduleDAO scheduleDAO) {
        this.scheduleDAO = scheduleDAO;
    }

    private static Enrollment copy(Enrollment e) {
        return new Enrollment(e.getId(), e.getStudent(), e.getSection(), e.getRegisteredAt(),
                e.getAttendance(), e.getMidterm(), e.getFinalExam(),
                e.getTotal(), e.getLetter(), e.getGpa4());
    }

    /** Các lần gọi lockForRegistration, mỗi phần tử là {studentId, sectionId}. */
    public final List<int[]> locks = new ArrayList<>();

    @Override
    public void lockForRegistration(Connection conn, int studentId, int sectionId) {
        locks.add(new int[]{studentId, sectionId});
    }

    @Override
    public void register(Enrollment enrollment) throws SQLException {
        if (failOnRegister != null) {
            throw failOnRegister;
        }
        for (Enrollment other : byId.values()) {
            if (other.getStudent().getId().equals(enrollment.getStudent().getId())
                    && other.getSection().getId().equals(enrollment.getSection().getId())) {
                throw new SQLException("duplicate key uq_enrollments", "23505");
            }
        }
        enrollment.setId(nextId++);
        byId.put(enrollment.getId(), copy(enrollment));
    }

    @Override
    public void register(Connection conn, Enrollment enrollment) throws SQLException {
        register(enrollment);
    }

    @Override
    public boolean cancel(int enrollmentId) {
        return byId.remove(enrollmentId) != null;
    }

    @Override
    public boolean cancel(Connection conn, int enrollmentId) {
        return cancel(enrollmentId);
    }

    @Override
    public Enrollment findById(int id) {
        Enrollment e = byId.get(id);
        return e != null ? copy(e) : null;
    }

    @Override
    public Enrollment findById(Connection conn, int id) {
        return findById(id);
    }

    @Override
    public List<Enrollment> findBySemester(int semesterId) throws SQLException {
        if (failOnFindBySemester != null) {
            throw failOnFindBySemester;
        }
        List<Enrollment> result = new ArrayList<>();
        byId.values().stream()
                .filter(e -> e.getSection().getSemester().getId().equals(semesterId))
                .forEach(e -> result.add(copy(e)));
        result.sort(Comparator.comparing((Enrollment e) -> e.getStudent().getStudentCode())
                .thenComparing(e -> e.getSection().getSectionCode()));
        return result;
    }

    @Override
    public List<Enrollment> findBySemester(Connection conn, int semesterId) throws SQLException {
        return findBySemester(semesterId);
    }

    @Override
    public List<Enrollment> findByStudentAndSemester(int studentId, int semesterId) {
        List<Enrollment> result = new ArrayList<>();
        byId.values().stream()
                .filter(e -> e.getStudent().getId().equals(studentId)
                        && e.getSection().getSemester().getId().equals(semesterId))
                .forEach(e -> result.add(copy(e)));
        result.sort(Comparator.comparing(e -> e.getSection().getSectionCode()));
        return result;
    }

    @Override
    public List<Enrollment> findByStudentAndSemester(Connection conn, int studentId, int semesterId) {
        return findByStudentAndSemester(studentId, semesterId);
    }

    /** Lỗi ném ra ở findByStudent (giả lập mất kết nối). */
    public SQLException failOnFindByStudent;

    @Override
    public List<Enrollment> findByStudent(int studentId) throws SQLException {
        if (failOnFindByStudent != null) {
            throw failOnFindByStudent;
        }
        List<Enrollment> result = new ArrayList<>();
        byId.values().stream()
                .filter(e -> e.getStudent().getId().equals(studentId))
                .forEach(e -> result.add(copy(e)));
        result.sort(Comparator.comparing((Enrollment e) -> e.getSection().getSemester().getStartDate())
                .thenComparing(e -> e.getSection().getSectionCode()));
        return result;
    }

    @Override
    public List<Enrollment> findBySection(int sectionId) {
        List<Enrollment> result = new ArrayList<>();
        byId.values().stream()
                .filter(e -> e.getSection().getId().equals(sectionId))
                .forEach(e -> result.add(copy(e)));
        result.sort(Comparator.comparing(e -> e.getStudent().getStudentCode()));
        return result;
    }

    @Override
    public List<Enrollment> findBySection(Connection conn, int sectionId) {
        return findBySection(sectionId);
    }

    @Override
    public int countBySection(int sectionId) {
        return (int) byId.values().stream()
                .filter(e -> e.getSection().getId().equals(sectionId))
                .count();
    }

    @Override
    public int countBySection(Connection conn, int sectionId) {
        return countBySection(sectionId);
    }

    /** Bản giả không biết lớp nào chưa có ai đăng ký nên chỉ trả về lớp có ít nhất một lượt. */
    @Override
    public Map<Integer, Integer> countBySemester(int semesterId) {
        Map<Integer, Integer> result = new LinkedHashMap<>();
        byId.values().stream()
                .filter(e -> e.getSection().getSemester().getId().equals(semesterId))
                .forEach(e -> result.merge(e.getSection().getId(), 1, Integer::sum));
        return result;
    }

    @Override
    public List<Schedule> findSchedulesByStudentAndSemester(int studentId, int semesterId) {
        List<Schedule> result = new ArrayList<>();
        for (Enrollment e : findByStudentAndSemester(studentId, semesterId)) {
            for (Schedule s : scheduleDAO.findBySection(e.getSection().getId())) {
                result.add(new Schedule(s.getId(), e.getSection(), s.getDayOfWeek(),
                        s.getStartPeriod(), s.getEndPeriod(), s.getRoom()));
            }
        }
        result.sort(Comparator.comparingInt(Schedule::getDayOfWeek)
                .thenComparingInt(Schedule::getStartPeriod));
        return result;
    }

    @Override
    public List<Schedule> findSchedulesByStudentAndSemester(Connection conn, int studentId, int semesterId) {
        return findSchedulesByStudentAndSemester(studentId, semesterId);
    }

    @Override
    public int[] updateGrades(List<Enrollment> enrollments) throws SQLException {
        if (failOnUpdateGrades != null) {
            throw failOnUpdateGrades;
        }
        if (enrollments == null) {
            return new int[0];
        }
        int[] counts = new int[enrollments.size()];
        for (int i = 0; i < enrollments.size(); i++) {
            Enrollment enrollment = enrollments.get(i);
            if (byId.containsKey(enrollment.getId())) {
                byId.put(enrollment.getId(), copy(enrollment));
                counts[i] = 1;
            }
        }
        return counts;
    }

    @Override
    public int[] updateGrades(Connection conn, List<Enrollment> enrollments) throws SQLException {
        return updateGrades(enrollments);
    }
}
