package com.qlsv.service;

import com.qlsv.exception.BusinessException;
import com.qlsv.exception.ValidationException;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Student;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

/**
 * Đọc điểm thành phần của một lớp học phần từ file Excel (#17, docs/yeu-cau.md mục 3.5).
 * <p>
 * Chỉ đọc và kiểm tra, không lưu: kết quả để Controller điền vào bảng nhập điểm ở trạng thái
 * chưa lưu, người dùng xem lại rồi mới bấm "Lưu điểm".
 * <p>
 * Tìm dòng tiêu đề có các cột "Mã SV", "Chuyên cần", "Giữa kỳ", "Cuối kỳ" (thứ tự cột tùy ý), nên
 * dùng được file do {@link ExcelExportService#exportSectionGrades} xuất ra.
 */
public class ExcelGradeImportService {

    static final String COL_STUDENT_CODE = "Mã SV";
    static final String COL_ATTENDANCE = "Chuyên cần";
    static final String COL_MIDTERM = "Giữa kỳ";
    static final String COL_FINAL = "Cuối kỳ";
    /** Dòng ghi lớp ở đầu file xuất, vd "Lớp học phần: IT101-01 - Nhập môn lập trình (3 tín chỉ)". */
    static final String SECTION_PREFIX = "Lớp học phần:";
    /** Dòng ghi học kỳ ở đầu file xuất, vd "Học kỳ: 2025-2 - Học kỳ 2 · Giảng viên: ...". */
    static final String SEMESTER_PREFIX = "Học kỳ:";
    /** Mã học kỳ theo BR-03, vd 2026-1. */
    private static final Pattern SEMESTER_CODE = Pattern.compile("^\\d{4}-[123]$");

    /** Chỉ tìm dòng tiêu đề trong chừng này dòng đầu. */
    private static final int HEADER_SEARCH_ROWS = 30;

    /**
     * Điểm đọc được của một sinh viên. Điểm null là ô trống: giữ nguyên điểm đang có.
     *
     * @param rowNumber số dòng trong Excel (tính từ 1)
     */
    public record GradeRow(int rowNumber, Enrollment enrollment,
                           BigDecimal attendance, BigDecimal midterm, BigDecimal finalExam) {
    }

    /**
     * Kết quả đọc file.
     *
     * @param rows   các dòng hợp lệ có ít nhất một điểm
     * @param errors các dòng bị bỏ qua, dạng "Dòng 8: lý do"
     */
    public record Result(List<GradeRow> rows, List<String> errors) {
        public Result {
            rows = List.copyOf(rows);
            errors = List.copyOf(errors);
        }
    }

    private final DataFormatter formatter = new DataFormatter();

    /**
     * Đọc điểm từ sheet đầu tiên của file.
     *
     * @param section     lớp đang chọn ở màn hình nhập điểm
     * @param enrollments các sinh viên của lớp (đang hiển thị), để ghép theo mã sinh viên
     * @throws ValidationException file không có dòng tiêu đề với đủ các cột cần thiết
     * @throws BusinessException   không đọc được file, hoặc file là bảng điểm của lớp khác
     *                             (khác mã lớp, hoặc cùng mã lớp nhưng khác học kỳ)
     */
    public Result readSectionGrades(Path file, ClassSection section, List<Enrollment> enrollments) {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(section, "section");
        Objects.requireNonNull(enrollments, "enrollments");

        try (Workbook wb = WorkbookFactory.create(file.toFile(), null, true)) {
            return read(wb.getSheetAt(0), section, enrollments);
        } catch (ValidationException | BusinessException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new BusinessException(readErrorMessage(file, e), e);
        }
    }

    /**
     * Thông báo tiếng Việt cho lỗi mở file. Không nối {@code e.getMessage()} vì đó là câu tiếng Anh
     * của Java/POI, vd "Can't open workbook - unsupported file type: UNKNOWN".
     */
    private static String readErrorMessage(Path file, Exception e) {
        String prefix = "Không đọc được file " + file.getFileName() + ". ";
        // POI báo cả hai trường hợp dưới bằng java.io.FileNotFoundException, nên xét trạng thái file
        if (e instanceof NoSuchFileException || !Files.exists(file)) {
            return prefix + "File không tồn tại hoặc đã bị xóa, đổi tên.";
        }
        if (e instanceof AccessDeniedException || !Files.isReadable(file)) {
            return prefix + "Không có quyền đọc file, hoặc file đang mở bằng chương trình khác. "
                    + "Hãy đóng file rồi thử lại.";
        }
        if (e instanceof EncryptedDocumentException) {
            return prefix + "File đang đặt mật khẩu. Hãy bỏ mật khẩu rồi nhập lại.";
        }
        if (e instanceof FileSystemException) {
            return prefix + "File đang mở bằng chương trình khác. Hãy đóng file rồi thử lại.";
        }
        // POI ném RuntimeException (vd NotOfficeXmlFileException) khi file không phải Excel
        return prefix + "Hãy chọn file Excel (.xlsx hoặc .xls) còn mở được bằng Excel.";
    }

    private Result read(Sheet sheet, ClassSection section, List<Enrollment> enrollments) {
        Map<String, Enrollment> byCode = new HashMap<>();
        for (Enrollment e : enrollments) {
            Student s = e.getStudent();
            if (s != null && s.getStudentCode() != null) {
                byCode.put(normalizeCode(s.getStudentCode()), e);
            }
        }

        int headerRow = -1;
        Map<String, Integer> columns = Map.of();
        for (int r = sheet.getFirstRowNum(); r <= Math.min(sheet.getLastRowNum(), HEADER_SEARCH_ROWS); r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            checkFileSection(row, section);
            Map<String, Integer> found = headerColumns(row);
            if (found.containsKey(COL_STUDENT_CODE)) {
                headerRow = r;
                columns = found;
                break;
            }
        }
        if (headerRow < 0) {
            throw new ValidationException("Không tìm thấy dòng tiêu đề có cột \"" + COL_STUDENT_CODE
                    + "\" trong " + HEADER_SEARCH_ROWS + " dòng đầu của file");
        }
        for (String required : List.of(COL_ATTENDANCE, COL_MIDTERM, COL_FINAL)) {
            if (!columns.containsKey(required)) {
                throw new ValidationException("File thiếu cột \"" + required + "\" ở dòng tiêu đề (dòng "
                        + (headerRow + 1) + ")");
            }
        }

        List<GradeRow> rows = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Map<String, Integer> seen = new HashMap<>();
        for (int r = headerRow + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            int rowNumber = r + 1;
            String code = normalizeCode(text(row.getCell(columns.get(COL_STUDENT_CODE))));
            if (code.isEmpty()) {
                continue; // dòng trống hoặc dòng tổng kết cuối bảng
            }
            try {
                Integer firstRow = seen.putIfAbsent(code, rowNumber);
                if (firstRow != null) {
                    throw new ValidationException("Mã sinh viên " + code + " lặp lại (đã có ở dòng " + firstRow + ")");
                }
                Enrollment enrollment = byCode.get(code);
                if (enrollment == null) {
                    throw new ValidationException("Sinh viên " + code + " không thuộc lớp " + section.getSectionCode());
                }
                BigDecimal attendance = score(row.getCell(columns.get(COL_ATTENDANCE)), "Điểm chuyên cần");
                BigDecimal midterm = score(row.getCell(columns.get(COL_MIDTERM)), "Điểm giữa kỳ");
                BigDecimal finalExam = score(row.getCell(columns.get(COL_FINAL)), "Điểm cuối kỳ");
                if (attendance != null || midterm != null || finalExam != null) {
                    rows.add(new GradeRow(rowNumber, enrollment, attendance, midterm, finalExam));
                }
            } catch (ValidationException e) {
                errors.add("Dòng " + rowNumber + ": " + e.getMessage());
            }
        }
        return new Result(rows, errors);
    }

    /**
     * Dòng "Lớp học phần: X - ..." hoặc "Học kỳ: Y - ..." ở đầu file ghi lớp, học kỳ khác lớp đang
     * chọn thì từ chối cả file. Phải so cả học kỳ vì mã lớp chỉ duy nhất trong một học kỳ (BR-24):
     * IT101-01 của HK 2025-2 và của HK 2026-1 là hai lớp khác nhau, nhập nhầm thì điểm lần học cũ
     * bị ghi vào lần học lại (BR-12).
     */
    private void checkFileSection(Row row, ClassSection section) {
        Cell first = row.getCell(0);
        String value = first != null ? text(first) : "";
        if (value.startsWith(SECTION_PREFIX)) {
            String fileCode = normalizeCode(firstToken(value, SECTION_PREFIX));
            if (!fileCode.isEmpty() && !fileCode.equals(normalizeCode(section.getSectionCode()))) {
                throw new BusinessException("File là bảng điểm của lớp " + fileCode + ", không phải lớp "
                        + section.getSectionCode() + " đang chọn. Hãy chọn đúng lớp rồi nhập lại.");
            }
        } else if (value.startsWith(SEMESTER_PREFIX) && section.getSemester() != null) {
            String fileSemester = firstToken(value, SEMESTER_PREFIX);
            String semester = section.getSemester().getSemesterCode();
            // File xuất từ lớp chưa có học kỳ thì dòng này không có mã học kỳ: bỏ qua
            if (SEMESTER_CODE.matcher(fileSemester).matches() && !fileSemester.equals(semester)) {
                throw new BusinessException("File là bảng điểm của lớp " + section.getSectionCode()
                        + " học kỳ " + fileSemester + ", không phải học kỳ " + semester
                        + " của lớp đang chọn. Hãy chọn đúng lớp và học kỳ rồi nhập lại.");
            }
        }
    }

    /** Từ đầu tiên sau tiền tố, vd "IT101-01" trong "Lớp học phần: IT101-01 - Nhập môn...". */
    private static String firstToken(String value, String prefix) {
        String rest = value.substring(prefix.length()).trim();
        return rest.split("\\s+", 2)[0];
    }

    /** Vị trí các cột cần đọc trong một dòng (so tên cột không phân biệt hoa thường). */
    private Map<String, Integer> headerColumns(Row row) {
        Map<String, Integer> found = new HashMap<>();
        for (Cell cell : row) {
            String name = text(cell);
            for (String col : List.of(COL_STUDENT_CODE, COL_ATTENDANCE, COL_MIDTERM, COL_FINAL)) {
                if (name.equalsIgnoreCase(col)) {
                    found.putIfAbsent(col, cell.getColumnIndex());
                }
            }
        }
        return found;
    }

    /**
     * Đọc một ô điểm và kiểm tra BR-08 bằng {@link GradeService#parseScore}, như khi gõ tay.
     * Ô chữ có dấu phẩy thập phân ("8,5") cũng nhận.
     *
     * @return null nếu ô trống
     */
    private BigDecimal score(Cell cell, String label) {
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        return switch (type) {
            case BLANK -> null;
            // valueOf dùng Double.toString nên 8.5 → "8.5", 7.3 → "7.3" (không ra 7.29999…)
            case NUMERIC -> GradeService.parseScore(BigDecimal.valueOf(cell.getNumericCellValue()), label);
            case STRING -> GradeService.parseScore(cell.getStringCellValue().trim().replace(',', '.'), label);
            default -> throw new ValidationException(label + " phải là số trong khoảng 0 đến 10 (BR-08)");
        };
    }

    private String text(Cell cell) {
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }

    private static String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }
}
