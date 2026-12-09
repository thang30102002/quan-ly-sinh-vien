package com.qlsv.service;

import com.qlsv.exception.BusinessException;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Semester;
import com.qlsv.model.Student;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Xuất dữ liệu ra file Excel .xlsx (UC11, #17): bảng điểm lớp học phần, bảng điểm cá nhân
 * và danh sách sinh viên.
 * <p>
 * File .xlsx lưu chữ theo Unicode nên Excel hiển thị đúng tiếng Việt trên mọi máy, không phụ
 * thuộc bảng mã hay dấu phân cách như CSV. Điểm, tín chỉ, GPA ghi dạng số (tính toán được trong
 * Excel); mã sinh viên, số điện thoại ghi dạng chữ để không mất số 0 ở đầu.
 * <p>
 * Không truy cập CSDL: nơi gọi truyền dữ liệu đã tải sẵn.
 */
public class ExcelExportService {

    /** Đuôi file mặc định. */
    public static final String EXTENSION = ".xlsx";

    static final String PASSED = "Đạt";
    static final String FAILED = "Trượt";
    static final String NO_GRADE = "Chưa có điểm";
    /** Hiển thị khi chưa có GPA (BR-13: không hiển thị 0). */
    static final String NO_GPA = "–";

    private static final String FORMAT_SCORE = "0.0";
    private static final String FORMAT_GPA = "0.00";
    private static final String FORMAT_INT = "0";
    private static final String FORMAT_DATE = "dd/mm/yyyy";

    /**
     * Xuất bảng điểm một lớp học phần.
     *
     * @param section     lớp học phần (mã lớp, học phần, học kỳ, giảng viên ghi ở đầu trang)
     * @param enrollments các sinh viên của lớp, theo thứ tự muốn in
     * @param file        file đích; đã có thì ghi đè
     * @throws BusinessException không ghi được file
     */
    public void exportSectionGrades(ClassSection section, List<Enrollment> enrollments, Path file) {
        Objects.requireNonNull(section, "section");
        Objects.requireNonNull(enrollments, "enrollments");

        SheetWriter w = new SheetWriter("Bảng điểm " + section.getSectionCode());
        Course course = section.getCourse();
        Semester semester = section.getSemester();
        w.title("BẢNG ĐIỂM LỚP HỌC PHẦN");
        w.text("Lớp học phần: " + section.getSectionCode()
                + (course != null ? " - " + course.getName() + " (" + course.getCredits() + " tín chỉ)" : ""));
        w.text("Học kỳ: " + (semester != null ? semester.getSemesterCode() + " - " + semester.getName() : "")
                + (isBlank(section.getLecturerName()) ? "" : " · Giảng viên: " + section.getLecturerName()));
        w.text("Điểm tổng kết = Chuyên cần × 10% + Giữa kỳ × 30% + Cuối kỳ × 60%");
        w.blank();

        w.header(
                col("STT", 6, FORMAT_INT),
                col("Mã SV", 13, null),
                col("Họ tên", 28, null),
                col("Lớp sinh hoạt", 15, null),
                col("Chuyên cần", 11, FORMAT_SCORE),
                col("Giữa kỳ", 10, FORMAT_SCORE),
                col("Cuối kỳ", 10, FORMAT_SCORE),
                col("Tổng kết", 10, FORMAT_SCORE),
                col("Điểm chữ", 10, null),
                col("Hệ 4", 8, FORMAT_SCORE),
                col("Kết quả", 14, null));

        int stt = 0;
        int graded = 0;
        int passed = 0;
        for (Enrollment e : enrollments) {
            Student s = e.getStudent();
            w.row(false, ++stt,
                    s != null ? s.getStudentCode() : null,
                    s != null ? s.getFullName() : null,
                    s != null ? s.getClassName() : null,
                    e.getAttendance(), e.getMidterm(), e.getFinalExam(),
                    e.getTotal(), e.getLetter(), e.getGpa4(), result(e));
            if (e.getTotal() != null) {
                graded++;
                if (TranscriptService.isPassed(e)) {
                    passed++;
                }
            }
        }
        w.blank();
        w.text("Sĩ số: " + enrollments.size() + " · Đã đủ điểm: " + graded + " · Đạt: " + passed);
        w.save(file);
    }

    /**
     * Xuất bảng điểm cá nhân: các học kỳ (mỗi học kỳ một dòng tiêu đề, các học phần, một dòng
     * GPA học kỳ) rồi GPA tích lũy, tín chỉ tích lũy, xếp loại (BR-11, BR-12, BR-13).
     *
     * @throws BusinessException không ghi được file
     */
    public void exportTranscript(Student student, Transcript transcript, Path file) {
        Objects.requireNonNull(student, "student");
        Objects.requireNonNull(transcript, "transcript");

        SheetWriter w = new SheetWriter("Bảng điểm " + student.getStudentCode());
        w.title("BẢNG ĐIỂM CÁ NHÂN");
        w.text("Sinh viên: " + student.getStudentCode() + " - " + student.getFullName());
        w.text("Lớp sinh hoạt: " + Objects.toString(student.getClassName(), "")
                + " · Khóa: " + student.getIntakeYear()
                + " · Trạng thái: " + (student.getStatus() != null ? student.getStatus().getLabel() : ""));
        w.blank();

        w.header(
                col("Mã lớp", 22, null),
                col("Học phần", 34, null),
                col("Tín chỉ", 8, FORMAT_INT),
                col("Chuyên cần", 11, FORMAT_SCORE),
                col("Giữa kỳ", 10, FORMAT_SCORE),
                col("Cuối kỳ", 10, FORMAT_SCORE),
                col("Tổng kết", 10, FORMAT_SCORE),
                col("Điểm chữ", 10, null),
                col("Hệ 4", 8, FORMAT_GPA),
                col("Kết quả", 14, null));

        for (SemesterTranscript st : transcript.semesters()) {
            Semester sem = st.semester();
            w.row(true, "Học kỳ " + sem.getSemesterCode() + " - " + sem.getName());
            for (Enrollment e : st.enrollments()) {
                ClassSection section = e.getSection();
                Course course = section.getCourse();
                w.row(false, section.getSectionCode(), course.getName(), course.getCredits(),
                        e.getAttendance(), e.getMidterm(), e.getFinalExam(),
                        e.getTotal(), e.getLetter(), e.getGpa4(), result(e));
            }
            w.row(true, "GPA học kỳ",
                    "Đạt " + st.passedCredits() + "/" + st.registeredCredits() + " tín chỉ",
                    st.registeredCredits(), null, null, null, null, null,
                    gpaOrDash(st.gpa()), st.rank() != null ? st.rank().getLabel() : null);
        }

        w.blank();
        // Cột "Học phần" là cột chữ, ghi GPA dạng chữ "3.50" để giữ đủ 2 chữ số như trên màn hình
        BigDecimal cumulative = transcript.cumulativeGpa();
        w.row(true, "GPA tích lũy", cumulative != null ? cumulative.toPlainString() : NO_GPA);
        w.row(true, "Tín chỉ tích lũy", transcript.accumulatedCredits());
        w.row(true, "Xếp loại", transcript.rank() != null ? transcript.rank().getLabel() : NO_GPA);
        w.text("Học lại một học phần thì GPA và tín chỉ tích lũy tính lần điểm cao nhất.");
        w.save(file);
    }

    /**
     * Xuất danh sách sinh viên.
     *
     * @throws BusinessException không ghi được file
     */
    public void exportStudents(List<Student> students, Path file) {
        Objects.requireNonNull(students, "students");

        SheetWriter w = new SheetWriter("Danh sách sinh viên");
        w.title("DANH SÁCH SINH VIÊN");
        w.text("Tổng số: " + students.size() + " sinh viên");
        w.blank();

        w.header(
                col("STT", 6, FORMAT_INT),
                col("Mã SV", 13, null),
                col("Họ tên", 28, null),
                col("Ngày sinh", 12, FORMAT_DATE),
                col("Giới tính", 10, null),
                col("Email", 28, null),
                col("Số điện thoại", 14, null),
                col("Lớp sinh hoạt", 15, null),
                col("Khóa", 8, FORMAT_INT),
                col("Trạng thái", 13, null));

        int stt = 0;
        for (Student s : students) {
            w.row(false, ++stt, s.getStudentCode(), s.getFullName(), s.getDob(),
                    s.getGender() != null ? s.getGender().getLabel() : null,
                    s.getEmail(), s.getPhone(), s.getClassName(), s.getIntakeYear(),
                    s.getStatus() != null ? s.getStatus().getLabel() : null);
        }
        w.save(file);
    }

    /** Tên file gợi ý, vd {@code BangDiem_IT101-01_2026-1.xlsx}. */
    public static String sectionFileName(ClassSection section) {
        Semester semester = section.getSemester();
        return safeFileName("BangDiem_" + section.getSectionCode()
                + (semester != null ? "_" + semester.getSemesterCode() : "")) + EXTENSION;
    }

    /** Tên file gợi ý, vd {@code BangDiem_SV2026001.xlsx}. */
    public static String transcriptFileName(Student student) {
        return safeFileName("BangDiem_" + student.getStudentCode()) + EXTENSION;
    }

    /** Tên file gợi ý cho danh sách sinh viên. */
    public static String studentsFileName() {
        return "DanhSachSinhVien" + EXTENSION;
    }

    /** Thêm đuôi .xlsx nếu người dùng gõ tên file không có đuôi (không phân biệt hoa thường). */
    public static Path withExtension(Path file) {
        String name = file.getFileName().toString();
        if (name.toLowerCase().endsWith(EXTENSION)) {
            return file;
        }
        return file.resolveSibling(name + EXTENSION);
    }

    /** Bỏ các ký tự Windows không cho dùng trong tên file. */
    private static String safeFileName(String name) {
        return name.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
    }

    private static String result(Enrollment e) {
        if (e.getTotal() == null) {
            return NO_GRADE;
        }
        return TranscriptService.isPassed(e) ? PASSED : FAILED;
    }

    private static Object gpaOrDash(BigDecimal gpa) {
        return gpa != null ? gpa : NO_GPA;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static Column col(String header, int width, String format) {
        return new Column(header, width, format);
    }

    /**
     * Một cột của bảng.
     *
     * @param width  độ rộng tính theo số ký tự
     * @param format định dạng số Excel của cột; null nếu cột chữ
     */
    private record Column(String header, int width, String format) {
    }

    /** Ghi lần lượt từng dòng vào một sheet, rồi lưu cả workbook ra file. */
    private static final class SheetWriter {

        private final Workbook workbook = new XSSFWorkbook();
        private final Sheet sheet;
        private final CellStyle titleStyle;
        private final CellStyle headerStyle;
        private final Font boldFont;
        private List<Column> columns = List.of();
        /** Kiểu ô theo cột, chữ thường và chữ đậm. */
        private final List<CellStyle> plainStyles = new ArrayList<>();
        private final List<CellStyle> boldStyles = new ArrayList<>();
        private int nextRow;

        SheetWriter(String sheetName) {
            sheet = workbook.createSheet(WorkbookUtil.createSafeSheetName(sheetName));

            boldFont = workbook.createFont();
            boldFont.setBold(true);

            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            titleStyle = workbook.createCellStyle();
            titleStyle.setFont(titleFont);

            headerStyle = workbook.createCellStyle();
            headerStyle.setFont(boldFont);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            border(headerStyle);
        }

        void title(String text) {
            Cell cell = sheet.createRow(nextRow++).createCell(0);
            cell.setCellValue(text);
            cell.setCellStyle(titleStyle);
        }

        void text(String text) {
            sheet.createRow(nextRow++).createCell(0).setCellValue(text);
        }

        void blank() {
            nextRow++;
        }

        void header(Column... cols) {
            columns = Arrays.asList(cols);
            Row row = sheet.createRow(nextRow++);
            for (int i = 0; i < cols.length; i++) {
                Cell cell = row.createCell(i);
                cell.setCellValue(cols[i].header());
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, cols[i].width() * 256);
                plainStyles.add(cellStyle(cols[i], false));
                boldStyles.add(cellStyle(cols[i], true));
            }
            // Cuộn xuống vẫn thấy dòng tiêu đề cột
            sheet.createFreezePane(0, nextRow);
        }

        /** Ghi một dòng dữ liệu; null thì để ô trống. */
        void row(boolean bold, Object... values) {
            Row row = sheet.createRow(nextRow++);
            for (int i = 0; i < values.length; i++) {
                Cell cell = row.createCell(i);
                if (i < columns.size()) {
                    cell.setCellStyle((bold ? boldStyles : plainStyles).get(i));
                }
                setValue(cell, values[i]);
            }
        }

        private static void setValue(Cell cell, Object value) {
            if (value == null) {
                return;
            }
            if (value instanceof BigDecimal d) {
                // Điểm đã làm tròn 1–2 chữ số nên đổi sang double không lệch khi hiển thị
                cell.setCellValue(d.doubleValue());
            } else if (value instanceof Number n) {
                cell.setCellValue(n.doubleValue());
            } else if (value instanceof LocalDate date) {
                cell.setCellValue(date);
            } else {
                cell.setCellValue(value.toString());
            }
        }

        private CellStyle cellStyle(Column column, boolean bold) {
            CellStyle style = workbook.createCellStyle();
            border(style);
            if (bold) {
                style.setFont(boldFont);
            }
            if (column.format() != null) {
                style.setDataFormat(workbook.createDataFormat().getFormat(column.format()));
                style.setAlignment(HorizontalAlignment.CENTER);
            }
            return style;
        }

        private static void border(CellStyle style) {
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
        }

        /**
         * Ghi ra file tạm cùng thư mục rồi đổi tên, để lỗi giữa chừng không làm hỏng file cũ.
         *
         * @throws BusinessException không ghi được, vd thư mục không tồn tại hoặc file đang mở trong Excel
         */
        void save(Path file) {
            Objects.requireNonNull(file, "file");
            Path target = file.toAbsolutePath();
            Path temp = null;
            try (workbook) {
                temp = Files.createTempFile(target.getParent(), ".qlsv-", ".tmp");
                try (OutputStream out = Files.newOutputStream(temp)) {
                    workbook.write(out);
                }
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                deleteQuietly(temp);
                throw new BusinessException(writeErrorMessage(target, e), e);
            }
        }

        /**
         * Thông báo tiếng Việt cho lỗi ghi file. Không nối {@code e.getMessage()}: đó là câu tiếng Anh
         * hoặc chỉ là đường dẫn file tạm ".qlsv-….tmp", người dùng không hiểu được.
         */
        private static String writeErrorMessage(Path target, IOException e) {
            String prefix = "Không ghi được file " + target.getFileName() + ". ";
            if (e instanceof NoSuchFileException) {
                return prefix + "Thư mục " + target.getParent() + " không tồn tại. Hãy chọn thư mục khác.";
            }
            if (e instanceof AccessDeniedException) {
                return prefix + "Không có quyền ghi vào thư mục này, hoặc file đang mở trong Excel. "
                        + "Hãy đóng file hoặc chọn thư mục khác rồi thử lại.";
            }
            if (e instanceof FileSystemException) {
                return prefix + "File đang mở trong Excel hoặc chương trình khác. Hãy đóng file rồi thử lại.";
            }
            return prefix + "Hãy kiểm tra ổ đĩa còn chỗ trống, đóng file nếu đang mở trong Excel rồi thử lại.";
        }

        private static void deleteQuietly(Path temp) {
            if (temp == null) {
                return;
            }
            try {
                Files.deleteIfExists(temp);
            } catch (IOException ignored) {
                // File tạm sót lại không ảnh hưởng gì
            }
        }
    }
}
