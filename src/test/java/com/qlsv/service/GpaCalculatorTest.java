package com.qlsv.service;

import com.qlsv.exception.ValidationException;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Enrollment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test GpaCalculator (BR-08, BR-09, BR-10, BR-13), không cần CSDL.
 * So sánh BigDecimal bằng assertEquals nên kiểm tra cả số chữ số thập phân (8.5 khác 8.50).
 */
class GpaCalculatorTest {

    // ---------------------------------------------------------------- calcTotal (BR-08, BR-09)

    @ParameterizedTest(name = "BR-09: CC={0}, GK={1}, CK={2} → {3}")
    @CsvSource({
            // ví dụ mục 5.1 docs/yeu-cau.md
            "9,    7,   6.5,  6.9",
            // đúng nửa thì làm tròn lên
            "3.5,  4,   4,    4.0",  // 3.95
            "8,    8.5, 8.5,  8.5",  // 8.45
            "6,    6.5, 6.5,  6.5",  // 6.45
            "8,    7.5, 7,    7.3",  // 7.25
            "0.5,  0,   0,    0.1",  // 0.05
            "9.5,  10,  10,   10.0", // 9.95
            // sát dưới và sát trên nửa
            "3.4,  4,   4,    3.9",  // 3.94
            "3.6,  4,   4,    4.0",  // 3.96
            "7.9,  8.5, 8.5,  8.4",  // 8.44
            "0.4,  0,   0,    0.0",  // 0.04
            // mỗi trọng số riêng: đổi chỗ hai trọng số là sai ngay
            "10,   0,   0,    1.0",
            "0,    10,  0,    3.0",
            "0,    0,   10,   6.0",
            // hai đầu khoảng điểm
            "0,    0,   0,    0.0",
            "10,   10,  10,   10.0",
            // thừa số 0 ở cuối vẫn là 1 chữ số thập phân
            "8.00, 8.50, 8.50, 8.5"
    })
    void calcTotal_tinhDungCongThucVaLamTronNuaLen_BR09(BigDecimal attendance, BigDecimal midterm,
                                                       BigDecimal finalExam, BigDecimal expected) {
        assertEquals(expected, GpaCalculator.calcTotal(attendance, midterm, finalExam));
    }

    /**
     * Thử mọi bộ ba điểm hợp lệ 0.0, 0.1, …, 10.0 (101³ bộ). Kết quả mong đợi tính bằng số nguyên
     * để độc lập với code: 10 × điểm tổng kết = (CC + 3×GK + 6×CK) / 10 theo đơn vị 0.1 điểm.
     */
    @Test
    void calcTotal_moiBoDiemHopLe_khopCachTinhBangSoNguyen_BR09() {
        for (int cc = 0; cc <= 100; cc++) {
            for (int gk = 0; gk <= 100; gk++) {
                for (int ck = 0; ck <= 100; ck++) {
                    int expectedTenths = (cc + 3 * gk + 6 * ck + 5) / 10;
                    BigDecimal actual = GpaCalculator.calcTotal(tenths(cc), tenths(gk), tenths(ck));
                    if (!tenths(expectedTenths).equals(actual)) {
                        assertEquals(tenths(expectedTenths), actual,
                                "CC=" + tenths(cc) + ", GK=" + tenths(gk) + ", CK=" + tenths(ck));
                    }
                }
            }
        }
    }

    @ParameterizedTest(name = "BR-09: thiếu điểm ({0}, {1}, {2}) → null")
    @CsvSource({
            " , 8, 8",
            "8,  , 8",
            "8, 8,  ",
            "8,  ,  ",
            " , 8,  ",
            " ,  , 8",
            " ,  ,  ",
            "0,  , 0"
    })
    void calcTotal_chuaDuBaDiem_traVeNull_BR09(BigDecimal attendance, BigDecimal midterm,
                                              BigDecimal finalExam) {
        assertNull(GpaCalculator.calcTotal(attendance, midterm, finalExam));
    }

    @ParameterizedTest(name = "BR-08: điểm {0} nằm ngoài 0–10")
    @ValueSource(strings = {"-0.1", "10.1", "-0.01", "10.01", "-10", "100"})
    void calcTotal_diemNgoaiKhoang_nemValidationException_BR08(BigDecimal invalid) {
        assertInvalidAtEveryPosition(invalid, "phải từ 0 đến 10 (BR-08)");
    }

    @ParameterizedTest(name = "BR-08: điểm {0} có hơn 1 chữ số thập phân")
    @ValueSource(strings = {"8.25", "0.01", "9.99", "5.050"})
    void calcTotal_hon1ChuSoThapPhan_nemValidationException_BR08(BigDecimal invalid) {
        assertInvalidAtEveryPosition(invalid, "chỉ được có tối đa 1 chữ số thập phân (BR-08)");
    }

    @Test
    void calcTotal_diemSaiKhiConThieuDiemKhac_vanBaoLoi_BR08() {
        BigDecimal invalid = new BigDecimal("10.1");
        assertThrows(ValidationException.class, () -> GpaCalculator.calcTotal(invalid, null, null));
        assertThrows(ValidationException.class, () -> GpaCalculator.calcTotal(null, invalid, null));
        assertThrows(ValidationException.class, () -> GpaCalculator.calcTotal(null, null, invalid));
    }

    // ---------------------------------------------------------------- toLetter, toGpa4 (BR-10)

    @ParameterizedTest(name = "BR-10: {0} → {1}, hệ 4 = {2}")
    @CsvSource({
            "10,  A,  4.0",
            "8.5, A,  4.0",
            "8.4, B+, 3.5",
            "8.0, B+, 3.5",
            "7.9, B,  3.0",
            "7.0, B,  3.0",
            "6.9, C+, 2.5",
            "6.5, C+, 2.5",
            "6.4, C,  2.0",
            "5.5, C,  2.0",
            "5.4, D+, 1.5",
            "5.0, D+, 1.5",
            "4.9, D,  1.0",
            "4.0, D,  1.0",
            "3.9, F,  0.0",
            "0,   F,  0.0"
    })
    void quyDoi_cacMocTrongBang_BR10(BigDecimal total, String letter, BigDecimal gpa4) {
        assertEquals(letter, GpaCalculator.toLetter(total));
        assertEquals(gpa4, GpaCalculator.toGpa4(total));
    }

    @ParameterizedTest(name = "BR-10: {0} làm tròn rồi mới quy đổi → {1}, hệ 4 = {2}")
    @CsvSource({
            "8.45, A,  4.0",
            "8.44, B+, 3.5",
            "3.95, D,  1.0",
            "3.94, F,  0.0",
            "8.50, A,  4.0",
            "10.0, A,  4.0",
            "0.00, F,  0.0"
    })
    void quyDoi_dungDiemSauKhiLamTron_BR10(BigDecimal total, String letter, BigDecimal gpa4) {
        assertEquals(letter, GpaCalculator.toLetter(total));
        assertEquals(gpa4, GpaCalculator.toGpa4(total));
    }

    @Test
    void quyDoi_chuaCoDiemTongKet_traVeNull_BR10() {
        assertNull(GpaCalculator.toLetter(null));
        assertNull(GpaCalculator.toGpa4(null));
    }

    @ParameterizedTest(name = "BR-10: điểm tổng kết {0} nằm ngoài 0–10")
    @ValueSource(strings = {"-0.1", "10.1", "-0.04", "10.04"})
    void quyDoi_diemTongKetNgoaiKhoang_nemValidationException_BR10(BigDecimal invalid) {
        ValidationException letterError = assertThrows(ValidationException.class,
                () -> GpaCalculator.toLetter(invalid));
        assertEquals("Điểm tổng kết phải từ 0 đến 10 (BR-10)", letterError.getMessage());
        assertThrows(ValidationException.class, () -> GpaCalculator.toGpa4(invalid));
    }

    // ---------------------------------------------------------------- calcGpa (BR-13)

    @Test
    void calcGpa_danhSachRongHoacNull_traVeNull_khongChiaCho0_BR13() {
        assertNull(GpaCalculator.calcGpa(List.of()));
        assertNull(GpaCalculator.calcGpa(null));
    }

    @Test
    void calcGpa_chuaMonNaoCoDiemTongKet_traVeNullChuKhongPhai0_BR13() {
        assertNull(GpaCalculator.calcGpa(List.of(enrollment(3, null), enrollment(4, null))));
    }

    /** SV2024001, HK 2025-2 trong seed.sql: (2.5×3 + 4.0×4 + 4.0×2) / 9 = 31.5 / 9 = 3.50. */
    @Test
    void calcGpa_viDuTinhTay_nhanTheoSoTinChi_BR13() {
        assertEquals(new BigDecimal("3.50"), GpaCalculator.calcGpa(List.of(
                enrollment(3, "6.9"), enrollment(4, "8.6"), enrollment(2, "8.5"))));
    }

    /** SV2024003, HK 2025-2 trong seed.sql: (0×3 + 2.5×3 + 4.0×1) / 7 = 11.5 / 7 = 1.642… */
    @Test
    void calcGpa_diemFVanTinhVaoTinChi_BR13() {
        assertEquals(new BigDecimal("1.64"), GpaCalculator.calcGpa(List.of(
                enrollment(3, "2.6"), enrollment(3, "6.7"), enrollment(1, "9.1"))));
    }

    @Test
    void calcGpa_toanDiemF_bang0ChuKhongPhaiNull_BR13() {
        assertEquals(new BigDecimal("0.00"),
                GpaCalculator.calcGpa(List.of(enrollment(3, "3.9"), enrollment(2, "0"))));
    }

    @Test
    void calcGpa_toanDiemA_bang4_BR13() {
        assertEquals(new BigDecimal("4.00"),
                GpaCalculator.calcGpa(List.of(enrollment(3, "10"), enrollment(6, "8.5"))));
    }

    /** Môn chưa có điểm không được cộng tín chỉ vào mẫu số: 3.0×3 / 3 = 3.00, không phải 9 / 7. */
    @Test
    void calcGpa_boQuaMonChuaCoDiemTongKet_BR13() {
        assertEquals(new BigDecimal("3.00"),
                GpaCalculator.calcGpa(List.of(enrollment(3, "7.0"), enrollment(4, null))));
    }

    /** Môn mới có một phần điểm thì chưa có điểm tổng kết nên chưa tính (SV2024007 trong seed.sql). */
    @Test
    void calcGpa_monMoiCoDiemChuyenCan_chuaTinh_BR13() {
        Enrollment partial = enrollment(1, null);
        partial.setAttendance(new BigDecimal("9.0"));
        assertEquals(new BigDecimal("1.00"),
                GpaCalculator.calcGpa(List.of(enrollment(3, "4.6"), partial)));
    }

    @Test
    void calcGpa_lamTron2ChuSoNuaLen_BR13() {
        // (4.0×1 + 3.5×3) / 4 = 14.5 / 4 = 3.625 → 3.63 (làm tròn nửa chẵn sẽ ra 3.62)
        assertEquals(new BigDecimal("3.63"),
                GpaCalculator.calcGpa(List.of(enrollment(1, "9"), enrollment(3, "8"))));
        // (4.0×2 + 3.5×1) / 3 = 11.5 / 3 = 3.8333… → 3.83
        assertEquals(new BigDecimal("3.83"),
                GpaCalculator.calcGpa(List.of(enrollment(2, "9"), enrollment(1, "8"))));
        // (4.0×1 + 3.5×2) / 3 = 11 / 3 = 3.6666… → 3.67
        assertEquals(new BigDecimal("3.67"),
                GpaCalculator.calcGpa(List.of(enrollment(1, "9"), enrollment(2, "8"))));
    }

    @Test
    void calcGpa_quyDoiTuTotal_khongDungGpa4DaLuu_BR13() {
        Enrollment stale = enrollment(3, "8.5");
        stale.setLetter("F");
        stale.setGpa4(new BigDecimal("0.0"));
        assertEquals(new BigDecimal("4.00"), GpaCalculator.calcGpa(List.of(stale)));
    }

    // ---------------------------------------------------------------- tiện ích

    /** 85 → 8.5 (luôn có 1 chữ số thập phân). */
    private static BigDecimal tenths(int value) {
        return BigDecimal.valueOf(value, 1);
    }

    private static Enrollment enrollment(int credits, String total) {
        ClassSection section = new ClassSection();
        section.setCourse(new Course("IT101", "Nhập môn lập trình", credits, null));
        Enrollment enrollment = new Enrollment();
        enrollment.setSection(section);
        enrollment.setTotal(total == null ? null : new BigDecimal(total));
        return enrollment;
    }

    /** Điểm sai phải bị chặn ở cả ba vị trí, và thông báo nêu đúng tên cột điểm. */
    private static void assertInvalidAtEveryPosition(BigDecimal invalid, String expectedReason) {
        BigDecimal ok = new BigDecimal("8");
        assertInvalid("Điểm chuyên cần " + expectedReason, invalid, ok, ok);
        assertInvalid("Điểm giữa kỳ " + expectedReason, ok, invalid, ok);
        assertInvalid("Điểm cuối kỳ " + expectedReason, ok, ok, invalid);
    }

    private static void assertInvalid(String expectedMessage, BigDecimal attendance,
                                      BigDecimal midterm, BigDecimal finalExam) {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> GpaCalculator.calcTotal(attendance, midterm, finalExam));
        assertTrue(ex.getMessage().contains(expectedMessage), ex.getMessage());
    }
}
