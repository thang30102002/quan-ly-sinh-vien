package com.qlsv.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.exception.BusinessException;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Gender;
import com.qlsv.model.Semester;
import com.qlsv.model.Student;
import com.qlsv.model.StudentStatus;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Test xuất Excel (#17): ghi file vào thư mục tạm rồi mở lại bằng POI để kiểm tra nội dung.
 */
class ExcelExportServiceTest {

    @TempDir
    Path dir;

    private final ExcelExportService service = new ExcelExportService();
    /** Cố định Locale.US để số luôn ra "9.0"; máy dùng vi_VN sẽ định dạng thành "9,0". */
    private final DataFormatter formatter = new DataFormatter(Locale.US);

    private Semester hk1;
    private Semester hk2;
    private Course it101;
    private Course eng101;
    private ClassSection section;
    private Student an;
    private Student binh;

    @BeforeEach
    void setUp() {
        hk1 = new Semester(1, "2025-2", "Học kỳ 2 năm học 2025–2026",
                LocalDate.of(2026, 1, 12), LocalDate.of(2026, 5, 31), false);
        hk2 = new Semester(2, "2026-1", "Học kỳ 1 năm học 2026–2027",
                LocalDate.of(2026, 9, 7), LocalDate.of(2027, 1, 17), true);
        it101 = new Course(1, "IT101", "Nhập môn lập trình", 3, null);
        eng101 = new Course(2, "ENG101", "Tiếng Anh 1", 2, null);
        section = new ClassSection(1, "IT101-01", it101, hk2, "Nguyễn Thị Hằng", 40);
        an = new Student(1, "SV2026001", "Nguyễn Văn An", LocalDate.of(2006, 1, 5), Gender.MALE,
                "an@example.com", "0912345678", "CNTT-K26A", 2026, StudentStatus.STUDYING);
        binh = new Student(2, "SV2026002", "Trần Thị Bình", LocalDate.of(2006, 2, 2), Gender.FEMALE,
                null, null, "CNTT-K26A", 2026, StudentStatus.RESERVED);
    }

    // ---------- Bảng điểm lớp học phần ----------

    @Test
    void bangDiemLop_tiengVietDungVaDiemLaSo_BR09() throws IOException {
        // CC 9.0, GK 8.0, CK 8.5 → 0.9 + 2.4 + 5.1 = 8.4 → B+
        Enrollment graded = graded(an, section, "9.0", "8.0", "8.5");
        Enrollment notGraded = new Enrollment(binh, section);
        notGraded.setAttendance(new BigDecimal("7.5"));
        Path file = dir.resolve("lop.xlsx");

        service.exportSectionGrades(section, List.of(graded, notGraded), file);

        try (Workbook wb = open(file)) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals("Bảng điểm IT101-01", sheet.getSheetName());
            assertEquals("BẢNG ĐIỂM LỚP HỌC PHẦN", text(sheet, 0, 0));
            assertEquals("Lớp học phần: IT101-01 - Nhập môn lập trình (3 tín chỉ)", text(sheet, 1, 0));
            assertTrue(text(sheet, 2, 0).contains("Học kỳ 1 năm học 2026–2027"));
            assertTrue(text(sheet, 2, 0).contains("Giảng viên: Nguyễn Thị Hằng"));

            int header = findRow(sheet, "STT");
            assertEquals("Chuyên cần", text(sheet, header, 4));
            assertEquals("Kết quả", text(sheet, header, 10));

            Row r1 = sheet.getRow(header + 1);
            assertEquals(1.0, r1.getCell(0).getNumericCellValue());
            assertEquals("SV2026001", r1.getCell(1).getStringCellValue());
            assertEquals("Nguyễn Văn An", r1.getCell(2).getStringCellValue());
            // điểm ghi dạng số để tính được trong Excel, hiển thị 1 chữ số thập phân
            assertEquals(CellType.NUMERIC, r1.getCell(4).getCellType());
            assertEquals("9.0", formatter.formatCellValue(r1.getCell(4)));
            assertEquals(8.4, r1.getCell(7).getNumericCellValue(), 1e-9);
            assertEquals("B+", r1.getCell(8).getStringCellValue());
            assertEquals("3.5", formatter.formatCellValue(r1.getCell(9)));
            assertEquals("Đạt", r1.getCell(10).getStringCellValue());

            // chưa đủ 3 điểm: ô trống, không ghi 0 (BR-08, BR-09)
            Row r2 = sheet.getRow(header + 2);
            assertEquals("Trần Thị Bình", r2.getCell(2).getStringCellValue());
            assertEquals("7.5", formatter.formatCellValue(r2.getCell(4)));
            assertEquals(CellType.BLANK, r2.getCell(5).getCellType());
            assertEquals(CellType.BLANK, r2.getCell(7).getCellType());
            assertEquals("Chưa có điểm", r2.getCell(10).getStringCellValue());

            assertTrue(findRow(sheet, "Sĩ số: 2 · Đã đủ điểm: 1 · Đạt: 1") > header);
        }
    }

    @Test
    void bangDiemLop_diemTruot_ghiTruot_BR11() throws IOException {
        // 3.95 → 4.0 vẫn đạt (làm tròn nửa lên); 3.8 → trượt
        Enrollment pass = graded(an, section, "4.0", "3.5", "4.2");   // 0.4+1.05+2.52 = 3.97 → 4.0
        Enrollment fail = graded(binh, section, "3.0", "3.0", "4.0"); // 0.3+0.9+2.4 = 3.6
        Path file = dir.resolve("lop.xlsx");

        service.exportSectionGrades(section, List.of(pass, fail), file);

        try (Workbook wb = open(file)) {
            Sheet sheet = wb.getSheetAt(0);
            int header = findRow(sheet, "STT");
            assertEquals("4.0", formatter.formatCellValue(sheet.getRow(header + 1).getCell(7)));
            assertEquals("Đạt", text(sheet, header + 1, 10));
            assertEquals("Trượt", text(sheet, header + 2, 10));
            assertEquals("F", text(sheet, header + 2, 8));
        }
    }

    @Test
    void bangDiemLop_lopTrong_vanXuatTieuDe() throws IOException {
        Path file = dir.resolve("trong.xlsx");
        service.exportSectionGrades(section, List.of(), file);

        try (Workbook wb = open(file)) {
            Sheet sheet = wb.getSheetAt(0);
            assertTrue(findRow(sheet, "STT") > 0);
            assertTrue(findRow(sheet, "Sĩ số: 0 · Đã đủ điểm: 0 · Đạt: 0") > 0);
        }
    }

    // ---------- Bảng điểm cá nhân ----------

    @Test
    void bangDiemCaNhan_nhomTheoHocKy_gpaTichLuyLayLanCaoNhat_BR12() throws IOException {
        // IT101 học hai lần: 3.0 (F) ở HK 2025-2, 6.0 (C) ở HK 2026-1; ENG101 8.5 (A) ở HK 2025-2
        List<Enrollment> list = List.of(
                graded(an, new ClassSection(1, "IT101-01", it101, hk1, null, 40), "3.0", "3.0", "3.0"),
                graded(an, new ClassSection(2, "ENG101-01", eng101, hk1, null, 40), "8.5", "8.5", "8.5"),
                graded(an, new ClassSection(3, "IT101-02", it101, hk2, null, 40), "6.0", "6.0", "6.0"));
        Transcript transcript = TranscriptService.buildTranscript(list);
        Path file = dir.resolve("canhan.xlsx");

        service.exportTranscript(an, transcript, file);

        try (Workbook wb = open(file)) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals("Bảng điểm SV2026001", sheet.getSheetName());
            assertEquals("BẢNG ĐIỂM CÁ NHÂN", text(sheet, 0, 0));
            assertEquals("Sinh viên: SV2026001 - Nguyễn Văn An", text(sheet, 1, 0));
            assertTrue(text(sheet, 2, 0).contains("Trạng thái: Đang học"));

            int sem1 = findRow(sheet, "Học kỳ 2025-2 - Học kỳ 2 năm học 2025–2026");
            assertEquals("ENG101-01", text(sheet, sem1 + 1, 0));
            assertEquals("Tiếng Anh 1", text(sheet, sem1 + 1, 1));
            assertEquals(2.0, sheet.getRow(sem1 + 1).getCell(2).getNumericCellValue());
            assertEquals("Trượt", text(sheet, sem1 + 2, 9));
            // GPA HK 2025-2 = (0×3 + 4×2) / 5 = 1.60 → Yếu
            assertEquals("GPA học kỳ", text(sheet, sem1 + 3, 0));
            assertEquals("Đạt 2/5 tín chỉ", text(sheet, sem1 + 3, 1));
            assertEquals("1.60", formatter.formatCellValue(sheet.getRow(sem1 + 3).getCell(8)));
            assertEquals("Yếu", text(sheet, sem1 + 3, 9));

            assertTrue(findRow(sheet, "Học kỳ 2026-1 - Học kỳ 1 năm học 2026–2027") > sem1);

            // Tích lũy: IT101 lấy 6.0 (C, 2.0) → (2.0×3 + 4.0×2) / 5 = 2.80 → Khá, 5 tín chỉ
            int gpa = findRow(sheet, "GPA tích lũy");
            assertEquals("2.80", text(sheet, gpa, 1));
            assertEquals(5.0, sheet.getRow(findRow(sheet, "Tín chỉ tích lũy")).getCell(1).getNumericCellValue());
            assertEquals("Khá", text(sheet, findRow(sheet, "Xếp loại"), 1));
        }
    }

    @Test
    void bangDiemCaNhan_chuaCoDiem_gpaHienGachNgang_BR13() throws IOException {
        Enrollment registered = new Enrollment(binh, section);
        Transcript transcript = TranscriptService.buildTranscript(List.of(registered));
        Path file = dir.resolve("chuacodiem.xlsx");

        service.exportTranscript(binh, transcript, file);

        try (Workbook wb = open(file)) {
            Sheet sheet = wb.getSheetAt(0);
            int sem = findRow(sheet, "Học kỳ 2026-1 - Học kỳ 1 năm học 2026–2027");
            assertEquals("Chưa có điểm", text(sheet, sem + 1, 9));
            assertEquals("–", text(sheet, sem + 2, 8));
            assertEquals("–", text(sheet, findRow(sheet, "GPA tích lũy"), 1));
            assertEquals("–", text(sheet, findRow(sheet, "Xếp loại"), 1));
            assertEquals(0.0, sheet.getRow(findRow(sheet, "Tín chỉ tích lũy")).getCell(1).getNumericCellValue());
        }
    }

    // ---------- Danh sách sinh viên ----------

    @Test
    void danhSachSinhVien_giuSo0DauSoDienThoai_vaNgaySinhDdMmYyyy() throws IOException {
        Path file = dir.resolve("ds.xlsx");
        service.exportStudents(List.of(an, binh), file);

        try (Workbook wb = open(file)) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals("Danh sách sinh viên", sheet.getSheetName());
            assertEquals("Tổng số: 2 sinh viên", text(sheet, 1, 0));
            int header = findRow(sheet, "STT");

            Row r1 = sheet.getRow(header + 1);
            assertEquals("SV2026001", r1.getCell(1).getStringCellValue());
            assertEquals("05/01/2006", formatter.formatCellValue(r1.getCell(3)));
            assertEquals("Nam", r1.getCell(4).getStringCellValue());
            // số điện thoại là ô chữ nên Excel không bỏ số 0 ở đầu
            assertEquals(CellType.STRING, r1.getCell(6).getCellType());
            assertEquals("0912345678", r1.getCell(6).getStringCellValue());
            assertEquals("Đang học", r1.getCell(9).getStringCellValue());

            Row r2 = sheet.getRow(header + 2);
            assertEquals("Nữ", r2.getCell(4).getStringCellValue());
            assertEquals(CellType.BLANK, r2.getCell(5).getCellType());
            assertEquals("Bảo lưu", r2.getCell(9).getStringCellValue());
            assertNull(sheet.getRow(header + 3));
        }
    }

    // ---------- Ghi file ----------

    @Test
    void ghiDeFileCu_vaKhongDeLaiFileTam() throws IOException {
        Path file = dir.resolve("ds.xlsx");
        Files.writeString(file, "nội dung cũ");

        service.exportStudents(List.of(an), file);

        try (Workbook wb = open(file)) {
            assertEquals("DANH SÁCH SINH VIÊN", text(wb.getSheetAt(0), 0, 0));
        }
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(List.of(file), files.toList());
        }
    }

    @Test
    void thuMucKhongTonTai_nemBusinessExceptionTiengViet() {
        Path file = dir.resolve("khong-co").resolve("ds.xlsx");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.exportStudents(List.of(an), file));
        assertEquals("Không ghi được file ds.xlsx. Thư mục " + file.getParent().toAbsolutePath()
                + " không tồn tại. Hãy chọn thư mục khác.", ex.getMessage());
        assertFalse(Files.exists(file));
    }

    @Test
    void tenFileGoiY() {
        assertEquals("BangDiem_IT101-01_2026-1.xlsx", ExcelExportService.sectionFileName(section));
        assertEquals("BangDiem_SV2026001.xlsx", ExcelExportService.transcriptFileName(an));
        assertEquals("DanhSachSinhVien.xlsx", ExcelExportService.studentsFileName());
    }

    @Test
    void themDuoiXlsxKhiThieu() {
        assertEquals(dir.resolve("a.xlsx"), ExcelExportService.withExtension(dir.resolve("a")));
        assertEquals(dir.resolve("a.XLSX"), ExcelExportService.withExtension(dir.resolve("a.XLSX")));
        assertEquals(dir.resolve("a.csv.xlsx"), ExcelExportService.withExtension(dir.resolve("a.csv")));
    }

    // ---------- Tiện ích ----------

    private static Enrollment graded(Student student, ClassSection section, String cc, String gk, String ck) {
        BigDecimal a = new BigDecimal(cc);
        BigDecimal m = new BigDecimal(gk);
        BigDecimal f = new BigDecimal(ck);
        BigDecimal total = GpaCalculator.calcTotal(a, m, f);
        return new Enrollment(student, section, null, a, m, f,
                total, GpaCalculator.toLetter(total), GpaCalculator.toGpa4(total));
    }

    private static Workbook open(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            return new XSSFWorkbook(in);
        }
    }

    private String text(Sheet sheet, int row, int col) {
        Row r = sheet.getRow(row);
        Cell cell = r != null ? r.getCell(col) : null;
        return cell != null ? formatter.formatCellValue(cell) : "";
    }

    /** Số thứ tự dòng đầu tiên có cột A đúng bằng {@code value}. */
    private int findRow(Sheet sheet, String value) {
        for (Row row : sheet) {
            Cell cell = row.getCell(0);
            if (cell != null && value.equals(formatter.formatCellValue(cell))) {
                return row.getRowNum();
            }
        }
        throw new AssertionError("Không có dòng nào bắt đầu bằng: " + value);
    }
}
