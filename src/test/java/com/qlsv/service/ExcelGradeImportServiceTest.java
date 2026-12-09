package com.qlsv.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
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

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Test đọc điểm lớp học phần từ Excel (#17, docs/yeu-cau.md mục 3.5).
 */
class ExcelGradeImportServiceTest {

    @TempDir
    Path dir;

    private final ExcelGradeImportService service = new ExcelGradeImportService();

    private ClassSection section;
    private Enrollment an;
    private Enrollment binh;
    private Enrollment cuong;
    private List<Enrollment> enrollments;

    @BeforeEach
    void setUp() {
        Semester hk = new Semester(1, "2026-1", "Học kỳ 1", LocalDate.of(2026, 9, 7), LocalDate.of(2027, 1, 17), true);
        Course it101 = new Course(1, "IT101", "Nhập môn lập trình", 3, null);
        section = new ClassSection(1, "IT101-01", it101, hk, null, 40);
        an = new Enrollment(student(1, "SV2026001", "Nguyễn Văn An"), section);
        binh = new Enrollment(student(2, "SV2026002", "Trần Thị Bình"), section);
        cuong = new Enrollment(student(3, "SV2026003", "Lê Văn Cường"), section);
        Enrollment dung = new Enrollment(student(4, "SV2026004", "Phạm Thị Dung"), section);
        enrollments = List.of(an, binh, cuong, dung);
    }

    @Test
    void docLaiFileBangDiemDaXuat_ghepTheoMaSinhVien() throws IOException {
        an.setAttendance(new BigDecimal("9.0"));
        an.setMidterm(new BigDecimal("8.0"));
        an.setFinalExam(new BigDecimal("8.5"));
        binh.setMidterm(new BigDecimal("6.5"));
        Path file = dir.resolve("lop.xlsx");
        new ExcelExportService().exportSectionGrades(section, enrollments, file);

        ExcelGradeImportService.Result result = service.readSectionGrades(file, section, enrollments);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        // Cường, Dung không có điểm nào nên không có dòng kết quả; dòng "Sĩ số" cuối bảng bị bỏ qua
        assertEquals(2, result.rows().size());
        ExcelGradeImportService.GradeRow r1 = result.rows().get(0);
        assertSame(an, r1.enrollment());
        assertEquals(7, r1.rowNumber());
        assertEquals(new BigDecimal("9.0"), r1.attendance());
        assertEquals(new BigDecimal("8.5"), r1.finalExam());
        ExcelGradeImportService.GradeRow r2 = result.rows().get(1);
        assertSame(binh, r2.enrollment());
        assertNull(r2.attendance());
        assertEquals(new BigDecimal("6.5"), r2.midterm());
    }

    @Test
    void fileTuSoan_thuTuCotTuyY_nhanDauPhayVaMaChuThuong() throws IOException {
        Path file = write(
                new Object[] {"Họ tên", "Cuối kỳ", "mã sv", "Giữa kỳ", "Chuyên cần"},
                new Object[] {"An", 8.5, " sv2026001 ", 7, "9,5"},
                new Object[] {"Bình", null, "SV2026002", null, 10});

        ExcelGradeImportService.Result result = service.readSectionGrades(file, section, enrollments);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        assertEquals(2, result.rows().size());
        ExcelGradeImportService.GradeRow r1 = result.rows().get(0);
        assertSame(an, r1.enrollment());
        assertEquals(new BigDecimal("9.5"), r1.attendance());
        assertEquals(new BigDecimal("7.0"), r1.midterm());
        assertEquals(new BigDecimal("8.5"), r1.finalExam());
        assertEquals(new BigDecimal("10.0"), result.rows().get(1).attendance());
        assertNull(result.rows().get(1).midterm());
    }

    @Test
    void dongLoi_boQuaVaBaoSoDong_dongDungVanDoc_BR08() throws IOException {
        Path file = write(
                new Object[] {"Mã SV", "Chuyên cần", "Giữa kỳ", "Cuối kỳ"},
                new Object[] {"SV2026001", 9, 8, 7},          // dòng 2: đúng
                new Object[] {"SV2026999", 9, 8, 7},          // dòng 3: không thuộc lớp
                new Object[] {"SV2026001", 5, 5, 5},          // dòng 4: lặp mã
                new Object[] {"SV2026002", 11, 8, 7},         // dòng 5: > 10
                new Object[] {"SV2026003", 8.25, 8, 7},       // dòng 6: 2 chữ số thập phân
                new Object[] {null, null, null, null},        // dòng 7: trống
                new Object[] {"SV2026004", "abc", 8, 7});     // dòng 8: không phải số

        ExcelGradeImportService.Result result = service.readSectionGrades(file, section, enrollments);

        assertEquals(1, result.rows().size());
        assertSame(an, result.rows().get(0).enrollment());
        List<String> errors = result.errors();
        assertEquals(5, errors.size(), errors.toString());
        assertEquals("Dòng 3: Sinh viên SV2026999 không thuộc lớp IT101-01", errors.get(0));
        assertEquals("Dòng 4: Mã sinh viên SV2026001 lặp lại (đã có ở dòng 2)", errors.get(1));
        assertTrue(errors.get(2).startsWith("Dòng 5: Điểm chuyên cần"), errors.get(2));
        assertTrue(errors.get(2).contains("BR-08"));
        assertTrue(errors.get(3).startsWith("Dòng 6: Điểm chuyên cần"), errors.get(3));
        assertTrue(errors.get(4).startsWith("Dòng 8: Điểm chuyên cần"), errors.get(4));
    }

    @Test
    void fileCuaLopKhac_tuChoiCaFile() throws IOException {
        Path file = write(
                new Object[] {"Lớp học phần: IT101-02 - Nhập môn lập trình (3 tín chỉ)"},
                new Object[] {"STT", "Mã SV", "Chuyên cần", "Giữa kỳ", "Cuối kỳ"},
                new Object[] {1, "SV2026001", 9, 8, 7});

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.readSectionGrades(file, section, enrollments));
        assertTrue(ex.getMessage().startsWith("File là bảng điểm của lớp IT101-02, không phải lớp IT101-01"));
    }

    @Test
    void thieuCotDiem_baoThieuCot() throws IOException {
        Path file = write(
                new Object[] {"Mã SV", "Chuyên cần", "Cuối kỳ"},
                new Object[] {"SV2026001", 9, 7});

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.readSectionGrades(file, section, enrollments));
        assertEquals("File thiếu cột \"Giữa kỳ\" ở dòng tiêu đề (dòng 1)", ex.getMessage());
    }

    @Test
    void khongCoDongTieuDe_baoLoi() throws IOException {
        Path file = write(new Object[] {"Danh sách", "abc"});

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.readSectionGrades(file, section, enrollments));
        assertTrue(ex.getMessage().startsWith("Không tìm thấy dòng tiêu đề có cột \"Mã SV\""));
    }

    @Test
    void khongPhaiFileExcel_baoLoiTiengViet() throws IOException {
        Path file = dir.resolve("diem.xlsx");
        Files.writeString(file, "Mã SV,Chuyên cần\nSV2026001,9");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.readSectionGrades(file, section, enrollments));
        // Không kèm câu tiếng Anh của POI ("Can't open workbook - unsupported file type")
        assertEquals("Không đọc được file diem.xlsx. Hãy chọn file Excel (.xlsx hoặc .xls) còn mở được bằng Excel.",
                ex.getMessage());
    }

    @Test
    void fileKhongTonTai_baoLoiTiengViet() {
        Path file = dir.resolve("khong-co.xlsx");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.readSectionGrades(file, section, enrollments));
        assertEquals("Không đọc được file khong-co.xlsx. File không tồn tại hoặc đã bị xóa, đổi tên.", ex.getMessage());
    }

    @Test
    void fileCungMaLopKhacHocKy_tuChoiCaFile_BR24_BR12() throws IOException {
        // IT101-01 có ở cả HK 2025-2 và HK 2026-1 (BR-24). Nhập nhầm file của lần học trước thì
        // điểm trượt cũ bị điền vào lần học lại (BR-12), nên phải từ chối.
        Semester hkTruoc = new Semester(2, "2025-2", "Học kỳ 2", LocalDate.of(2026, 2, 2), LocalDate.of(2026, 6, 14), false);
        ClassSection lopCu = new ClassSection(2, "IT101-01", section.getCourse(), hkTruoc, null, 40);
        Enrollment cu = new Enrollment(an.getStudent(), lopCu);
        cu.setAttendance(new BigDecimal("5.0"));
        cu.setMidterm(new BigDecimal("3.0"));
        cu.setFinalExam(new BigDecimal("2.0"));
        Path file = dir.resolve("lop-cu.xlsx");
        new ExcelExportService().exportSectionGrades(lopCu, List.of(cu), file);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.readSectionGrades(file, section, enrollments));
        assertEquals("File là bảng điểm của lớp IT101-01 học kỳ 2025-2, không phải học kỳ 2026-1"
                + " của lớp đang chọn. Hãy chọn đúng lớp và học kỳ rồi nhập lại.", ex.getMessage());
    }

    @Test
    void dongHocKyKhongCoMaHocKy_khongTuChoi() throws IOException {
        // File xuất từ lớp chưa có học kỳ: dòng "Học kỳ:" không có mã nên không so được
        Path file = write(
                new Object[] {"Lớp học phần: IT101-01 - Nhập môn lập trình (3 tín chỉ)"},
                new Object[] {"Học kỳ:  · Giảng viên: ThS. Nguyễn Hữu Phước"},
                new Object[] {"STT", "Mã SV", "Chuyên cần", "Giữa kỳ", "Cuối kỳ"},
                new Object[] {1, "SV2026001", 9, 8, 7});

        ExcelGradeImportService.Result result = service.readSectionGrades(file, section, enrollments);

        assertEquals(1, result.rows().size());
        assertTrue(result.errors().isEmpty(), result.errors().toString());
    }

    // ---------- Tiện ích ----------

    private static Student student(int id, String code, String name) {
        return new Student(id, code, name, LocalDate.of(2006, 1, 1), Gender.MALE,
                null, null, "CNTT-K26A", 2026, StudentStatus.STUDYING);
    }

    /** Ghi file .xlsx một sheet; mỗi mảng là một dòng, null là ô trống, Number ghi dạng số. */
    private Path write(Object[]... rows) throws IOException {
        Path file = dir.resolve("diem.xlsx");
        try (Workbook wb = new XSSFWorkbook(); OutputStream out = Files.newOutputStream(file)) {
            Sheet sheet = wb.createSheet("Điểm");
            for (int r = 0; r < rows.length; r++) {
                Row row = sheet.createRow(r);
                for (int c = 0; c < rows[r].length; c++) {
                    Object v = rows[r][c];
                    if (v instanceof Number n) {
                        row.createCell(c).setCellValue(n.doubleValue());
                    } else if (v != null) {
                        row.createCell(c).setCellValue(v.toString());
                    }
                }
            }
            wb.write(out);
        }
        return file;
    }
}
