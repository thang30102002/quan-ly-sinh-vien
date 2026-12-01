package com.qlsv.view;

/**
 * Dữ liệu cho hai bảng ở tab Đăng ký: "Lớp có thể đăng ký" và "Lớp đã đăng ký".
 */
public class EnrollmentSectionTableModel extends ListTableModel<EnrollmentRow> {

    public static final int COL_CODE = 0;
    public static final int COL_COURSE_NAME = 1;
    public static final int COL_CREDITS = 2;
    public static final int COL_SCHEDULE = 3;
    public static final int COL_SEATS = 4;

    public EnrollmentSectionTableModel() {
        super(new String[] {"Mã lớp", "Học phần", "Tín chỉ", "Lịch học", "Sĩ số"},
              new Class<?>[] {String.class, String.class, Integer.class, String.class, EnrollmentRow.Seats.class});
    }

    @Override
    protected Object valueAt(EnrollmentRow row, int column) {
        return switch (column) {
            case COL_CODE -> row.section().getSectionCode();
            case COL_COURSE_NAME -> row.section().getCourse() != null ? row.section().getCourse().getName() : null;
            case COL_CREDITS -> row.credits();
            case COL_SCHEDULE -> row.scheduleText();
            case COL_SEATS -> row.seats();
            default -> throw new IndexOutOfBoundsException("Không có cột " + column);
        };
    }
}
