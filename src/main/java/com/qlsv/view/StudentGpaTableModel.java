package com.qlsv.view;

import com.qlsv.service.StudentGpa;

import java.math.BigDecimal;

/**
 * Danh sách sinh viên kèm GPA học kỳ, dùng cho bảng Top N và bảng cảnh báo học vụ (#16).
 * Cột STT là thứ hạng trong danh sách (dòng đầu là 1). Cột GPA là {@link BigDecimal} (null nếu chưa có)
 * để sắp xếp theo số; Panel hiển thị null thành "–".
 */
public class StudentGpaTableModel extends ListTableModel<StudentGpa> {

    public static final int COL_STT = 0;
    public static final int COL_STUDENT_CODE = 1;
    public static final int COL_FULL_NAME = 2;
    public static final int COL_CLASS = 3;
    public static final int COL_STATUS = 4;
    public static final int COL_REGISTERED = 5;
    public static final int COL_PASSED = 6;
    public static final int COL_GPA = 7;
    public static final int COL_RANK = 8;

    public StudentGpaTableModel() {
        super(new String[] {"STT", "Mã SV", "Họ tên", "Lớp", "Trạng thái", "TC đăng ký", "TC đạt",
                        "GPA học kỳ", "Xếp loại"},
              new Class<?>[] {Integer.class, String.class, String.class, String.class, String.class,
                        Integer.class, Integer.class, BigDecimal.class, String.class});
    }

    @Override
    public Object getValueAt(int row, int column) {
        return column == COL_STT ? row + 1 : super.getValueAt(row, column);
    }

    @Override
    protected Object valueAt(StudentGpa s, int column) {
        return switch (column) {
            case COL_STT -> null; // đã xử lý ở getValueAt
            case COL_STUDENT_CODE -> s.student().getStudentCode();
            case COL_FULL_NAME -> s.student().getFullName();
            case COL_CLASS -> s.student().getClassName();
            case COL_STATUS -> s.student().getStatus() != null ? s.student().getStatus().getLabel() : null;
            case COL_REGISTERED -> s.registeredCredits();
            case COL_PASSED -> s.passedCredits();
            case COL_GPA -> s.gpa();
            case COL_RANK -> s.rank() != null ? s.rank().getLabel() : "–";
            default -> throw new IndexOutOfBoundsException("Không có cột " + column);
        };
    }
}
