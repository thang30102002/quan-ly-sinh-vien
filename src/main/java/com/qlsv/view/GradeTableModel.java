package com.qlsv.view;

import com.qlsv.model.Enrollment;
import com.qlsv.model.Student;
import com.qlsv.service.GpaCalculator;
import com.qlsv.service.GradeService;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Bảng nhập điểm cho một lớp học phần; cho sửa trực tiếp 3 cột điểm thành phần.
 */
public class GradeTableModel extends ListTableModel<Enrollment> {

    public static final int COL_STT = 0;
    public static final int COL_STUDENT_CODE = 1;
    public static final int COL_FULL_NAME = 2;
    public static final int COL_ATTENDANCE = 3;
    public static final int COL_MIDTERM = 4;
    public static final int COL_FINAL = 5;
    public static final int COL_TOTAL = 6;
    public static final int COL_LETTER = 7;
    public static final int COL_GPA4 = 8;
    public static final int COL_RESULT = 9;

    private static final BigDecimal PASS_THRESHOLD = new BigDecimal("4.0");

    private static final String[] COLUMNS = {
        "STT", "Mã SV", "Họ tên", "Chuyên cần", "Giữa kỳ", "Cuối kỳ",
        "Tổng kết", "Điểm chữ", "Hệ 4", "Kết quả"
    };

    private static final Class<?>[] TYPES = {
        Integer.class, String.class, String.class, String.class, String.class, String.class,
        String.class, String.class, String.class, String.class
    };

    public GradeTableModel() {
        super(COLUMNS, TYPES);
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        return column >= COL_ATTENDANCE && column <= COL_FINAL;
    }

    @Override
    protected Object valueAt(Enrollment enrollment, int column) {
        return null;
    }

    @Override
    public Object getValueAt(int row, int column) {
        Enrollment enrollment = getItemAt(row);
        Student student = enrollment.getStudent();
        return switch (column) {
            case COL_STT -> row + 1;
            case COL_STUDENT_CODE -> student != null ? student.getStudentCode() : "";
            case COL_FULL_NAME -> student != null ? student.getFullName() : "";
            case COL_ATTENDANCE -> formatScore(enrollment.getAttendance());
            case COL_MIDTERM -> formatScore(enrollment.getMidterm());
            case COL_FINAL -> formatScore(enrollment.getFinalExam());
            case COL_TOTAL -> formatScore(enrollment.getTotal());
            case COL_LETTER -> Objects.toString(enrollment.getLetter(), "");
            case COL_GPA4 -> formatScore(enrollment.getGpa4());
            case COL_RESULT -> formatResult(enrollment.getTotal());
            default -> throw new IndexOutOfBoundsException("Không có cột " + column);
        };
    }

    @Override
    public void setValueAt(Object aValue, int row, int column) {
        if (!isCellEditable(row, column)) {
            return;
        }
        Enrollment enrollment = getItemAt(row);
        BigDecimal score = GradeService.parseScore(aValue, columnScoreLabel(column));
        switch (column) {
            case COL_ATTENDANCE -> enrollment.setAttendance(score);
            case COL_MIDTERM -> enrollment.setMidterm(score);
            case COL_FINAL -> enrollment.setFinalExam(score);
            default -> {
                return;
            }
        }
        BigDecimal total = GpaCalculator.calcTotal(
                enrollment.getAttendance(), enrollment.getMidterm(), enrollment.getFinalExam());
        enrollment.setTotal(total);
        enrollment.setLetter(GpaCalculator.toLetter(total));
        enrollment.setGpa4(GpaCalculator.toGpa4(total));
        fireTableRowsUpdated(row, row);
    }

    public static String columnScoreLabel(int column) {
        return switch (column) {
            case COL_ATTENDANCE -> "Điểm chuyên cần";
            case COL_MIDTERM -> "Điểm giữa kỳ";
            case COL_FINAL -> "Điểm cuối kỳ";
            default -> "Điểm";
        };
    }

    private static String formatScore(BigDecimal score) {
        return score == null ? "" : score.toPlainString();
    }

    private static String formatResult(BigDecimal total) {
        if (total == null) {
            return "";
        }
        return total.compareTo(PASS_THRESHOLD) >= 0 ? "Đạt" : "Trượt";
    }
}
