package com.qlsv.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.exception.BusinessException;
import com.qlsv.model.AcademicRank;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Gender;
import com.qlsv.model.Semester;
import com.qlsv.model.Student;
import com.qlsv.model.StudentStatus;
import com.qlsv.testutil.FakeEnrollmentDAO;
import com.qlsv.testutil.FakeScheduleDAO;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * GPA học kỳ, GPA tích lũy, tín chỉ tích lũy và xếp loại (BR-11, BR-12, BR-13, mục 5.3).
 * Các ca "seed" dùng đúng điểm thành phần của sinh viên trong database/seed.sql và đối chiếu
 * với kết quả tính tay ghi ở từng test.
 */
class TranscriptServiceTest {

    private static final Semester HK_2025_2 = new Semester(1, "2025-2", "Học kỳ 2 năm học 2025–2026",
            LocalDate.of(2026, 1, 12), LocalDate.of(2026, 5, 31), false);
    private static final Semester HK_2026_1 = new Semester(2, "2026-1", "Học kỳ 1 năm học 2026–2027",
            LocalDate.of(2026, 9, 7), LocalDate.of(2027, 1, 17), true);

    private static final Course IT101 = new Course(1, "IT101", "Nhập môn lập trình", 3, null);
    private static final Course MATH101 = new Course(6, "MATH101", "Giải tích 1", 4, null);
    private static final Course MATH102 = new Course(7, "MATH102", "Đại số tuyến tính", 3, null);
    private static final Course PHY101 = new Course(8, "PHY101", "Vật lý đại cương", 3, null);
    private static final Course ENG101 = new Course(9, "ENG101", "Tiếng Anh 1", 2, null);
    private static final Course PE101 = new Course(10, "PE101", "Giáo dục thể chất 1", 1, null);

    private static final Student STUDENT = new Student(1, "SV2024001", "Nguyễn Văn An",
            LocalDate.of(2006, 3, 12), Gender.MALE, null, null, "CNTT-K24A", 2024, StudentStatus.STUDYING);

    private static int nextId = 1;

    // ------------------------------------------------------------ đối chiếu tính tay với seed.sql

    /**
     * SV2024001, HK 2025-2: IT101 6.9 (C+, 2.5, 3 TC), MATH101 8.6 (A, 4.0, 4 TC), ENG101 8.5 (A, 4.0, 2 TC).
     * GPA = (2.5×3 + 4×4 + 4×2) / 9 = 31.5 / 9 = 3.50 → Giỏi; tích lũy 9 tín chỉ.
     */
    @Test
    void seed_SV2024001_khopTinhTay() {
        Transcript t = TranscriptService.buildTranscript(List.of(
                graded(IT101, HK_2025_2, "9.0", "7.0", "6.5"),
                graded(MATH101, HK_2025_2, "8.0", "8.0", "9.0"),
                graded(ENG101, HK_2025_2, "10.0", "8.0", "8.5")));

        assertGpa("3.50", t.cumulativeGpa());
        assertEquals(9, t.accumulatedCredits());
        assertEquals(AcademicRank.GOOD, t.rank());
        assertEquals(1, t.semesters().size());
        assertGpa("3.50", t.semesters().get(0).gpa());
    }

    /**
     * SV2024004: IT101 8.1 (B+, 3.5, 3 TC), PHY101 5.4 (D+, 1.5, 3 TC), ENG101 7.0 (B, 3.0, 2 TC).
     * GPA = (10.5 + 4.5 + 6) / 8 = 2.625 → làm tròn nửa lên 2.63 → Khá; tích lũy 8 tín chỉ.
     */
    @Test
    void seed_SV2024004_lamTronGpaNuaLen() {
        Transcript t = TranscriptService.buildTranscript(List.of(
                graded(IT101, HK_2025_2, "9.0", "8.0", "8.0"),
                graded(PHY101, HK_2025_2, "6.0", "5.0", "5.5"),
                graded(ENG101, HK_2025_2, "7.0", "7.0", "7.0")));

        assertGpa("2.63", t.cumulativeGpa());
        assertEquals(8, t.accumulatedCredits());
        assertEquals(AcademicRank.FAIR, t.rank());
    }

    /**
     * SV2024005: MATH101 3.4 (F, 4 TC), IT101 7.3 (B, 3.0, 3 TC).
     * GPA = (0×4 + 3×3) / 7 = 1.2857 → 1.29 → Yếu. Môn F vẫn tính vào GPA nhưng không cộng
     * tín chỉ tích lũy (BR-11, BR-13): tích lũy chỉ 3 tín chỉ.
     */
    @Test
    void seed_SV2024005_monF_tinhGpaNhungKhongCongTinChi_BR11_BR13() {
        Transcript t = TranscriptService.buildTranscript(List.of(
                graded(MATH101, HK_2025_2, "4.0", "3.0", "3.5"),
                graded(IT101, HK_2025_2, "8.0", "7.5", "7.0")));

        assertGpa("1.29", t.cumulativeGpa());
        assertEquals(3, t.accumulatedCredits());
        assertEquals(AcademicRank.WEAK, t.rank());
        SemesterTranscript hk = t.semesters().get(0);
        assertEquals(7, hk.registeredCredits());
        assertEquals(3, hk.passedCredits());
    }

    /**
     * SV2024003: HK 2025-2 trượt IT101 (2.6, F), MATH102 6.7 (C+, 3 TC), PE101 9.1 (A, 1 TC);
     * HK 2026-1 học lại IT101 nhưng chưa có điểm. GPA HK 2025-2 = (0 + 7.5 + 4) / 7 = 1.64.
     * Lần học lại chưa có điểm thì bỏ qua: GPA tích lũy vẫn 1.64, tích lũy 4 tín chỉ.
     */
    @Test
    void seed_SV2024003_hocLaiChuaCoDiem_khongTinh_BR12() {
        Transcript t = TranscriptService.buildTranscript(List.of(
                graded(IT101, HK_2025_2, "5.0", "3.0", "2.0"),
                graded(MATH102, HK_2025_2, "7.0", "6.0", "7.0"),
                graded(PE101, HK_2025_2, "10.0", "9.0", "9.0"),
                enrollment(IT101, HK_2026_1, null, null, null)));

        assertEquals(2, t.semesters().size());
        assertGpa("1.64", t.semesters().get(0).gpa());
        SemesterTranscript retake = t.semesters().get(1);
        assertNull(retake.gpa());
        assertNull(retake.rank());
        assertEquals(3, retake.registeredCredits());
        assertEquals(0, retake.passedCredits());
        assertGpa("1.64", t.cumulativeGpa());
        assertEquals(4, t.accumulatedCredits());
    }

    // ------------------------------------------------------------ học lại (BR-12)

    /**
     * Mục 5.4: học một môn 2 lần, lần 1 được 3.0 (F), lần 2 được 6.0 (C): GPA tích lũy chỉ tính lần 2.
     * Kèm ENG101 8.5 (A, 2 TC) ở HK đầu.
     * GPA HK 2025-2 = (0×3 + 4×2) / 5 = 1.60; GPA HK 2026-1 = 2.00 (vẫn tính môn học lại).
     * GPA tích lũy = (2×3 + 4×2) / 5 = 2.80 → Khá; tích lũy 5 tín chỉ (IT101 chỉ tính một lần).
     */
    @Test
    void hocLaiSauKhiTruot_chiTinhLanCaoNhat_BR12() {
        Transcript t = TranscriptService.buildTranscript(List.of(
                graded(IT101, HK_2025_2, "3.0", "3.0", "3.0"),
                graded(ENG101, HK_2025_2, "10.0", "8.0", "8.5"),
                graded(IT101, HK_2026_1, "6.0", "6.0", "6.0")));

        assertGpa("1.60", t.semesters().get(0).gpa());
        assertGpa("2.00", t.semesters().get(1).gpa());
        assertGpa("2.80", t.cumulativeGpa());
        assertEquals(5, t.accumulatedCredits());
        assertEquals(AcademicRank.FAIR, t.rank());
    }

    /** Học cải thiện nhưng lần sau thấp hơn (7.0 rồi 5.0): vẫn giữ lần 7.0 (B, 3.0). */
    @Test
    void hocCaiThienDiemThapHon_giuLanCu_BR12() {
        Transcript t = TranscriptService.buildTranscript(List.of(
                graded(IT101, HK_2025_2, "7.0", "7.0", "7.0"),
                graded(IT101, HK_2026_1, "5.0", "5.0", "5.0")));

        assertGpa("3.00", t.cumulativeGpa());
        assertEquals(3, t.accumulatedCredits());
        assertGpa("1.50", t.semesters().get(1).gpa());
    }

    /** Trượt cả hai lần: GPA tích lũy 0.00 (không để trống, BR-13), không có tín chỉ tích lũy. */
    @Test
    void truotCaHaiLan_gpaBangKhong_khongCoTinChi_BR11_BR13() {
        Transcript t = TranscriptService.buildTranscript(List.of(
                graded(IT101, HK_2025_2, "2.0", "2.0", "2.0"),
                graded(IT101, HK_2026_1, "3.0", "3.0", "3.0")));

        assertGpa("0.00", t.cumulativeGpa());
        assertEquals(0, t.accumulatedCredits());
        assertEquals(AcademicRank.WEAK, t.rank());
    }

    // ------------------------------------------------------------ các ca khác

    @Test
    void chuaCoHocPhanNao_gpaVaXepLoaiDeTrong_BR13() {
        Transcript t = TranscriptService.buildTranscript(List.of());

        assertTrue(t.semesters().isEmpty());
        assertNull(t.cumulativeGpa());
        assertNull(t.rank());
        assertEquals(0, t.accumulatedCredits());
    }

    @Test
    void chiCoDiemThanhPhanChuaDu_gpaDeTrong_BR08_BR13() {
        Transcript t = TranscriptService.buildTranscript(List.of(
                enrollment(PE101, HK_2025_2, "9.0", null, null)));

        assertEquals(1, t.semesters().size());
        assertNull(t.semesters().get(0).gpa());
        assertNull(t.cumulativeGpa());
    }

    @Test
    void dauVaoLonXon_hocKyXepTheoThoiGian() {
        Transcript t = TranscriptService.buildTranscript(List.of(
                graded(MATH102, HK_2026_1, "7.0", "7.0", "7.0"),
                graded(IT101, HK_2025_2, "7.0", "7.0", "7.0"),
                graded(ENG101, HK_2026_1, "7.0", "7.0", "7.0")));

        assertEquals("2025-2", t.semesters().get(0).semester().getSemesterCode());
        assertEquals("2026-1", t.semesters().get(1).semester().getSemesterCode());
        List<Enrollment> hk2 = t.semesters().get(1).enrollments();
        assertEquals("ENG101-01", hk2.get(0).getSection().getSectionCode());
        assertEquals("MATH102-01", hk2.get(1).getSection().getSectionCode());
    }

    @Test
    void isPassed_tuBonTroLen_BR11() {
        assertTrue(TranscriptService.isPassed(withTotal("4.0")));
        assertTrue(TranscriptService.isPassed(withTotal("10.0")));
        assertFalse(TranscriptService.isPassed(withTotal("3.9")));
        assertFalse(TranscriptService.isPassed(withTotal(null)));
    }

    @Test
    void getTranscript_docQuaDao() throws SQLException {
        FakeEnrollmentDAO dao = new FakeEnrollmentDAO(new FakeScheduleDAO());
        dao.byId.put(1, graded(IT101, HK_2025_2, "9.0", "7.0", "6.5"));
        Student other = new Student(2, "SV2024002", "Trần Thị Bích Ngọc", LocalDate.of(2006, 7, 25),
                Gender.FEMALE, null, null, "CNTT-K24A", 2024, StudentStatus.STUDYING);
        Enrollment otherStudent = graded(MATH101, HK_2025_2, "8.0", "8.0", "9.0");
        otherStudent.setStudent(other);
        dao.byId.put(2, otherStudent);

        Transcript t = new TranscriptService(dao).getTranscript(STUDENT.getId());

        assertEquals(1, t.semesters().get(0).enrollments().size());
        assertGpa("2.50", t.cumulativeGpa());
    }

    @Test
    void getTranscript_loiCsdl_nemBusinessException() {
        FakeEnrollmentDAO dao = new FakeEnrollmentDAO(new FakeScheduleDAO());
        dao.failOnFindByStudent = new SQLException("mất kết nối");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> new TranscriptService(dao).getTranscript(1));
        assertTrue(ex.getMessage().contains("tải bảng điểm"));
    }

    // ------------------------------------------------------------ hàm hỗ trợ

    private static void assertGpa(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "GPA mong đợi " + expected + " nhưng là " + actual);
        assertEquals(2, actual.scale(), "GPA phải làm tròn 2 chữ số (BR-13)");
    }

    /** Lượt đăng ký có đủ 3 điểm thành phần; tổng, chữ, hệ 4 tính bằng GpaCalculator như khi lưu. */
    private static Enrollment graded(Course course, Semester semester, String cc, String gk, String ck) {
        return enrollment(course, semester, cc, gk, ck);
    }

    private static Enrollment enrollment(Course course, Semester semester, String cc, String gk, String ck) {
        BigDecimal attendance = cc != null ? new BigDecimal(cc) : null;
        BigDecimal midterm = gk != null ? new BigDecimal(gk) : null;
        BigDecimal finalExam = ck != null ? new BigDecimal(ck) : null;
        BigDecimal total = GpaCalculator.calcTotal(attendance, midterm, finalExam);
        int id = nextId++;
        ClassSection section = new ClassSection(id, course.getCourseCode() + "-01", course, semester, null, 40);
        return new Enrollment(id, STUDENT, section, null, attendance, midterm, finalExam,
                total, GpaCalculator.toLetter(total), GpaCalculator.toGpa4(total));
    }

    private static Enrollment withTotal(String total) {
        Enrollment e = new Enrollment();
        e.setTotal(total != null ? new BigDecimal(total) : null);
        return e;
    }
}
