package com.qlsv.view;

import com.qlsv.model.Enrollment;
import com.qlsv.service.SemesterTranscript;
import com.qlsv.service.Transcript;
import com.qlsv.service.TranscriptService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Bảng điểm cá nhân nhóm theo học kỳ: mỗi học kỳ có một dòng tiêu đề, các dòng học phần
 * và một dòng tổng kết (GPA kỳ, tín chỉ, xếp loại). Bảng không sắp xếp được vì sẽ phá nhóm.
 */
public class TranscriptTableModel extends ListTableModel<TranscriptTableModel.Row> {

    public static final int COL_SECTION = 0;
    public static final int COL_COURSE = 1;
    public static final int COL_CREDITS = 2;
    public static final int COL_ATTENDANCE = 3;
    public static final int COL_MIDTERM = 4;
    public static final int COL_FINAL = 5;
    public static final int COL_TOTAL = 6;
    public static final int COL_LETTER = 7;
    public static final int COL_GPA4 = 8;
    public static final int COL_RESULT = 9;

    static final String PASSED = "Đạt";
    static final String FAILED = "Trượt";
    static final String NO_GRADE = "Chưa có điểm";

    /** Loại dòng trong bảng. */
    public enum Kind { SEMESTER_HEADER, COURSE, SEMESTER_SUMMARY }

    /**
     * Một dòng của bảng.
     *
     * @param enrollment chỉ có ở dòng học phần
     */
    public record Row(Kind kind, SemesterTranscript semester, Enrollment enrollment) {
    }

    public TranscriptTableModel() {
        super(new String[] {"Mã lớp", "Học phần", "Tín chỉ", "Chuyên cần", "Giữa kỳ", "Cuối kỳ",
                        "Tổng kết", "Điểm chữ", "Hệ 4", "Kết quả"},
              new Class<?>[] {String.class, String.class, Object.class, Object.class, Object.class,
                        Object.class, Object.class, String.class, Object.class, String.class});
    }

    /** Hiện bảng điểm; null thì xóa trắng bảng. */
    public void setTranscript(Transcript transcript) {
        setItems(rowsOf(transcript));
    }

    static List<Row> rowsOf(Transcript transcript) {
        List<Row> rows = new ArrayList<>();
        if (transcript == null) {
            return rows;
        }
        for (SemesterTranscript semester : transcript.semesters()) {
            rows.add(new Row(Kind.SEMESTER_HEADER, semester, null));
            for (Enrollment e : semester.enrollments()) {
                rows.add(new Row(Kind.COURSE, semester, e));
            }
            rows.add(new Row(Kind.SEMESTER_SUMMARY, semester, null));
        }
        return rows;
    }

    @Override
    protected Object valueAt(Row row, int column) {
        return switch (row.kind()) {
            case SEMESTER_HEADER -> column == COL_SECTION ? headerText(row.semester()) : null;
            case SEMESTER_SUMMARY -> summaryValue(row.semester(), column);
            case COURSE -> courseValue(row.enrollment(), column);
        };
    }

    private static String headerText(SemesterTranscript semester) {
        return "Học kỳ " + semester.semester().getSemesterCode() + " - " + semester.semester().getName();
    }

    private static Object summaryValue(SemesterTranscript semester, int column) {
        return switch (column) {
            case COL_COURSE -> "GPA học kỳ: " + formatGpa(semester.gpa())
                    + " · Đạt " + semester.passedCredits() + "/" + semester.registeredCredits() + " tín chỉ";
            case COL_CREDITS -> semester.registeredCredits();
            case COL_GPA4 -> formatGpa(semester.gpa());
            case COL_RESULT -> semester.rank() != null ? semester.rank().getLabel() : null;
            default -> null;
        };
    }

    private static Object courseValue(Enrollment e, int column) {
        return switch (column) {
            case COL_SECTION -> e.getSection().getSectionCode();
            case COL_COURSE -> e.getSection().getCourse().getName();
            case COL_CREDITS -> e.getSection().getCourse().getCredits();
            case COL_ATTENDANCE -> e.getAttendance();
            case COL_MIDTERM -> e.getMidterm();
            case COL_FINAL -> e.getFinalExam();
            case COL_TOTAL -> e.getTotal();
            case COL_LETTER -> e.getLetter();
            case COL_GPA4 -> e.getGpa4();
            case COL_RESULT -> e.getTotal() == null ? NO_GRADE
                    : TranscriptService.isPassed(e) ? PASSED : FAILED;
            default -> throw new IndexOutOfBoundsException("Không có cột " + column);
        };
    }

    /** GPA dạng "3.50", chưa có thì "–" (BR-13: không hiển thị 0). */
    public static String formatGpa(BigDecimal gpa) {
        return gpa != null ? gpa.toPlainString() : "–";
    }
}
