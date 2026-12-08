package com.qlsv.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.exception.BusinessException;
import com.qlsv.exception.ValidationException;
import com.qlsv.model.AcademicRank;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Gender;
import com.qlsv.model.Semester;
import com.qlsv.model.Student;
import com.qlsv.model.StudentStatus;
import com.qlsv.testutil.FakeClassSectionDAO;
import com.qlsv.testutil.FakeEnrollmentDAO;
import com.qlsv.testutil.FakeScheduleDAO;
import com.qlsv.testutil.SeedReportData;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Thống kê, báo cáo (#16, mục 3.5): Top N GPA học kỳ, phân bố xếp loại (mục 5.3), đạt/trượt theo
 * lớp học phần (BR-11), cảnh báo học vụ. Các ca "seed" dùng điểm tổng kết HK 2025-2 trong
 * database/seed.sql ({@link SeedReportData}) và đối chiếu với kết quả tính tay ghi ở từng test.
 */
class ReportServiceTest {

    private static final Semester HK = new Semester(2, "2026-1", "Học kỳ 1 năm học 2026–2027",
            LocalDate.of(2026, 9, 7), LocalDate.of(2027, 1, 17), true);

    private final SeedReportData seed = new SeedReportData();

    private List<StudentGpa> seedGpas(String className) {
        return ReportService.semesterGpas(seed.enrollments(), className);
    }

    // ------------------------------------------------------------------ đối chiếu seed.sql

    /**
     * GPA học kỳ 2025-2 tính tay: SV2024001 (2.5×3 + 4×4 + 4×2)/9 = 3.50; SV2025001 (4×2 + 3×4)/6 = 3.33;
     * SV2024006 (4×3 + 2×3)/6 = 3.00; SV2024002 (1×3 + 4×4)/7 = 2.71; SV2024004 (3×2 + 3.5×3 + 1.5×3)/8 = 2.63.
     */
    @Test
    void seed_top5TheoGpaHocKy() {
        List<StudentGpa> top = ReportService.topByGpa(seedGpas(null), 5);

        assertEquals(List.of("SV2024001", "SV2025001", "SV2024006", "SV2024002", "SV2024004"), codes(top));
        assertEquals(new BigDecimal("3.50"), top.get(0).gpa());
        assertEquals(AcademicRank.GOOD, top.get(0).rank());
        assertEquals(9, top.get(0).registeredCredits());
        assertEquals(new BigDecimal("3.33"), top.get(1).gpa());
        assertEquals(new BigDecimal("2.63"), top.get(4).gpa());
        assertEquals(AcademicRank.FAIR, top.get(4).rank());
    }

    @Test
    void seed_locTheoLopSinhHoat_chiConSinhVienCuaLop() {
        List<StudentGpa> top = ReportService.topByGpa(seedGpas("CNTT-K24A"), 10);

        assertEquals(List.of("SV2024001", "SV2024002", "SV2024004", "SV2024003"), codes(top));
        assertEquals(new BigDecimal("1.64"), top.get(3).gpa());
    }

    /** 10 sinh viên có GPA: Giỏi 3.50, 3.33; Khá 3.00, 2.71, 2.63; Yếu 1.90, 1.64, 1.29, 1.00, 0.00. */
    @Test
    void seed_phanBoXepLoai() {
        List<RankCount> ranks = ReportService.rankDistribution(seedGpas(null));

        assertEquals(6, ranks.size());
        assertRank(ranks.get(0), AcademicRank.EXCELLENT, 0, "0.0");
        assertRank(ranks.get(1), AcademicRank.GOOD, 2, "20.0");
        assertRank(ranks.get(2), AcademicRank.FAIR, 3, "30.0");
        assertRank(ranks.get(3), AcademicRank.AVERAGE, 0, "0.0");
        assertRank(ranks.get(4), AcademicRank.WEAK, 5, "50.0");
        assertNull(ranks.get(5).rank());
        assertEquals(0, ranks.get(5).count());
    }

    /** SV2024009 có GPA 0.00 bị cảnh báo; SV2024007 có GPA đúng 1.00 (PHY101 4.6, D) thì không. */
    @Test
    void seed_canhBaoHocVu_nguongMacDinh_gpaDung1KhongBiCanhBao() {
        List<StudentGpa> warnings = ReportService.academicWarnings(seedGpas(null),
                ReportService.DEFAULT_WARNING_THRESHOLD);

        assertEquals(List.of("SV2024009"), codes(warnings));
        assertEquals(new BigDecimal("0.00"), warnings.get(0).gpa());
        assertEquals(StudentStatus.DROPPED, warnings.get(0).student().getStatus());
    }

    @Test
    void seed_canhBaoHocVu_nangNguong_thapNhatLenDau() {
        List<StudentGpa> warnings = ReportService.academicWarnings(seedGpas(null), new BigDecimal("1.50"));

        assertEquals(List.of("SV2024009", "SV2024007", "SV2024005"), codes(warnings));
    }

    /**
     * IT101-01: 7 SV, tổng kết 6.9, 4.0, 2.6, 8.1, 7.3, 9.4, 1.7 → đạt 5, trượt 2 (BR-11, 4.0 là đạt),
     * tỉ lệ 5/7 = 71.4%, TB 40.0/7 = 5.71; điểm chữ A1 B+1 B1 C+1 D1 F2.
     */
    @Test
    void seed_datTruotTheoLopHocPhan_BR11() {
        List<SectionStats> stats = ReportService.sectionStats(seed.sections(), seed.enrollments());

        assertEquals(List.of("ENG101-01", "IT101-01", "MATH101-01", "MATH102-01", "PE101-01", "PHY101-01"),
                stats.stream().map(SectionStats::code).toList());
        SectionStats it101 = stats.get(1);
        assertEquals(7, it101.enrolled());
        assertEquals(7, it101.graded());
        assertEquals(5, it101.passed());
        assertEquals(2, it101.failed());
        assertEquals(new BigDecimal("71.4"), it101.passRate());
        assertEquals(new BigDecimal("5.71"), it101.averageTotal());
        assertEquals(Map.of("A", 1, "B+", 1, "B", 1, "C+", 1, "C", 0, "D+", 0, "D", 1, "F", 2),
                it101.letterCounts());
        assertEquals(ReportService.LETTERS, List.copyOf(it101.letterCounts().keySet()));
    }

    /** PE101-01: 3 SV nhưng SV2024007 mới có điểm chuyên cần → tỉ lệ và TB chỉ tính 2 người có điểm. */
    @Test
    void seed_lopCoSinhVienChuaCoDiem_tiLeTinhTrenNguoiCoDiem() {
        SectionStats pe101 = ReportService.sectionStats(seed.sections(), seed.enrollments()).get(4);

        assertEquals("PE101-01", pe101.code());
        assertEquals(3, pe101.enrolled());
        assertEquals(2, pe101.graded());
        assertEquals(2, pe101.passed());
        assertEquals(0, pe101.failed());
        assertEquals(new BigDecimal("100.0"), pe101.passRate());
        assertEquals(new BigDecimal("8.55"), pe101.averageTotal());
    }

    @Test
    void seed_danhSachLopSinhHoat_khongTrungVaXepTheoTen() {
        assertEquals(List.of("CNTT-K24A", "CNTT-K24B", "CNTT-K25A"),
                ReportService.classNames(seed.enrollments()));
    }

    // ------------------------------------------------------------------ ca biên

    @Test
    void topN_bangGpaThiXepTheoMaSinhVien_vaNLonHonSoSinhVien() {
        Course it = new Course(1, "IT101", "Nhập môn", 3, null);
        ClassSection cs = new ClassSection(1, "IT101-01", it, HK, null, 40);
        List<Enrollment> list = List.of(
                graded(1, student(3, "SV2026003", "A"), cs, "7.0"),
                graded(2, student(1, "SV2026001", "A"), cs, "7.0"),
                graded(3, student(2, "SV2026002", "A"), cs, "9.0"),
                graded(4, student(4, "SV2026004", "A"), cs, null));

        List<StudentGpa> top = ReportService.topByGpa(ReportService.semesterGpas(list, null), 100);

        // SV2026004 chưa có điểm nên không xếp hạng (BR-13)
        assertEquals(List.of("SV2026002", "SV2026001", "SV2026003"), codes(top));
    }

    @Test
    void topN_nNhoHon1_baoLoi() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> ReportService.topByGpa(seedGpas(null), 0));
        assertTrue(ex.getMessage().contains("N"));
    }

    @Test
    void hocKyChuaCoDiem_bangTrong_gpaVaTiLeDeTrong_BR13() {
        Course it = new Course(1, "IT101", "Nhập môn", 3, null);
        ClassSection cs = new ClassSection(1, "IT101-01", it, HK, null, 40);
        List<Enrollment> list = List.of(graded(1, student(1, "SV2026001", "A"), cs, null),
                graded(2, student(2, "SV2026002", "B"), cs, null));
        List<StudentGpa> gpas = ReportService.semesterGpas(list, null);

        assertEquals(2, gpas.size());
        assertNull(gpas.get(0).gpa());
        assertNull(gpas.get(0).rank());
        assertTrue(ReportService.topByGpa(gpas, 10).isEmpty());
        assertTrue(ReportService.academicWarnings(gpas, new BigDecimal("4.00")).isEmpty());

        List<RankCount> ranks = ReportService.rankDistribution(gpas);
        assertTrue(ranks.subList(0, 5).stream().allMatch(r -> r.count() == 0 && r.percent() == null));
        assertEquals(2, ranks.get(5).count());

        SectionStats stats = ReportService.sectionStats(List.of(cs), list).get(0);
        assertEquals(2, stats.enrolled());
        assertEquals(0, stats.graded());
        assertNull(stats.passRate());
        assertNull(stats.averageTotal());
    }

    @Test
    void lopChuaAiDangKy_vanCoDongSiSo0() {
        Course it = new Course(1, "IT101", "Nhập môn", 3, null);
        ClassSection empty = new ClassSection(9, "IT101-02", it, HK, null, 40);

        SectionStats stats = ReportService.sectionStats(List.of(empty), List.of()).get(0);

        assertEquals("IT101-02", stats.code());
        assertEquals(0, stats.enrolled());
        assertEquals(0, stats.passed());
        assertNull(stats.passRate());
    }

    /** IT102-01 (2 SV: 8.0 đạt, 3.0 trượt) và IT102-02 (1 SV: 5.0 đạt) gộp thành IT102: 2/3 = 66.7%. */
    @Test
    void gopTheoHocPhan_cacLopCungHocPhanThanhMotDong() {
        Course it102 = new Course(2, "IT102", "Cấu trúc dữ liệu", 3, null);
        Course it201 = new Course(3, "IT201", "Cơ sở dữ liệu", 3, null);
        ClassSection a = new ClassSection(1, "IT102-01", it102, HK, null, 40);
        ClassSection b = new ClassSection(2, "IT102-02", it102, HK, null, 40);
        ClassSection c = new ClassSection(3, "IT201-01", it201, HK, null, 40);
        List<Enrollment> list = List.of(
                graded(1, student(1, "SV2026001", "A"), a, "8.0"),
                graded(2, student(2, "SV2026002", "A"), a, "3.0"),
                graded(3, student(3, "SV2026003", "A"), b, "5.0"));

        List<SectionStats> stats = ReportService.courseStats(List.of(c, b, a), list);

        assertEquals(List.of("IT102", "IT201"), stats.stream().map(SectionStats::code).toList());
        SectionStats merged = stats.get(0);
        assertEquals(2, merged.sectionCount());
        assertEquals(3, merged.enrolled());
        assertEquals(2, merged.passed());
        assertEquals(1, merged.failed());
        assertEquals(new BigDecimal("66.7"), merged.passRate());
        assertEquals(new BigDecimal("5.33"), merged.averageTotal());
        assertEquals(0, stats.get(1).enrolled());
    }

    @Test
    void phanTram_lamTronNuaLen1ChuSo() {
        assertEquals(new BigDecimal("33.3"), ReportService.percent(1, 3));
        assertEquals(new BigDecimal("66.7"), ReportService.percent(2, 3));
        assertNull(ReportService.percent(0, 0));
    }

    // ------------------------------------------------------------------ ngưỡng cảnh báo

    @ParameterizedTest
    @CsvSource({"1, 1.00", "1.0, 1.00", "1.5, 1.50", "'1,25', 1.25", "0, 0.00", "4, 4.00", "' 2.5 ', 2.50"})
    void nguongCanhBao_hopLe(String text, String expected) {
        assertEquals(new BigDecimal(expected), ReportService.parseWarningThreshold(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "-1", "4.01", "5", "1.234", "1.", ".5"})
    void nguongCanhBao_saiDinhDangHoacNgoaiKhoang_baoLoi(String text) {
        assertThrows(ValidationException.class, () -> ReportService.parseWarningThreshold(text));
    }

    @Test
    void nguongCanhBao_null_baoLoi() {
        assertThrows(ValidationException.class, () -> ReportService.parseWarningThreshold(null));
    }

    // ------------------------------------------------------------------ tải dữ liệu

    @Test
    void taiDuLieu_layDangKyVaLopCuaHocKy() throws SQLException {
        FakeEnrollmentDAO enrollmentDAO = new FakeEnrollmentDAO(new FakeScheduleDAO());
        FakeClassSectionDAO sectionDAO = new FakeClassSectionDAO();
        seed.enrollments().forEach(e -> enrollmentDAO.byId.put(e.getId(), e));
        seed.sections().forEach(s -> sectionDAO.byId.put(s.getId(), s));

        ReportService.SemesterData data = new ReportService(enrollmentDAO, sectionDAO)
                .loadSemester(SeedReportData.HK_2025_2.getId());

        assertEquals(22, data.enrollments().size());
        assertEquals(6, data.sections().size());
    }

    @Test
    void taiDuLieu_loiCsdl_nemBusinessExceptionTiengViet() {
        FakeEnrollmentDAO failing = new FakeEnrollmentDAO(new FakeScheduleDAO());
        failing.failOnFindBySemester = new SQLException("connection refused");
        ReportService service = new ReportService(failing, new FakeClassSectionDAO());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.loadSemester(1));
        assertTrue(ex.getMessage().startsWith("Lỗi CSDL khi tải dữ liệu thống kê"));
    }

    // ------------------------------------------------------------------ hàm hỗ trợ

    private static void assertRank(RankCount r, AcademicRank rank, int count, String percent) {
        assertEquals(rank, r.rank());
        assertEquals(count, r.count());
        assertEquals(new BigDecimal(percent), r.percent());
    }

    private static List<String> codes(List<StudentGpa> list) {
        return list.stream().map(s -> s.student().getStudentCode()).toList();
    }

    private static Student student(int id, String code, String className) {
        return new Student(id, code, "Sinh viên " + code, LocalDate.of(2006, 1, 1), Gender.MALE,
                null, null, className, 2026, StudentStatus.STUDYING);
    }

    /** Lượt đăng ký có điểm tổng kết {@code total}; null là chưa có điểm. */
    private static Enrollment graded(int id, Student student, ClassSection section, String total) {
        BigDecimal t = total != null ? new BigDecimal(total) : null;
        return new Enrollment(id, student, section, null, null, null, null, t,
                t != null ? GpaCalculator.toLetter(t) : null, t != null ? GpaCalculator.toGpa4(t) : null);
    }
}
