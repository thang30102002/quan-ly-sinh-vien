package com.qlsv.view;

import com.qlsv.service.ReportService;
import com.qlsv.service.SectionStats;

import java.math.BigDecimal;

/**
 * Thống kê đạt/trượt theo lớp học phần, hoặc theo học phần khi gộp (mục 3.5): sĩ số, số có điểm,
 * đạt, trượt, tỉ lệ đạt, điểm trung bình và số sinh viên theo từng điểm chữ A…F.
 * Tỉ lệ và điểm TB là {@link BigDecimal} (null nếu chưa ai có điểm) để sắp xếp theo số.
 */
public class SectionStatsTableModel extends ListTableModel<SectionStats> {

    public static final int COL_CODE = 0;
    public static final int COL_COURSE = 1;
    public static final int COL_SECTIONS = 2;
    public static final int COL_ENROLLED = 3;
    public static final int COL_GRADED = 4;
    public static final int COL_PASSED = 5;
    public static final int COL_FAILED = 6;
    public static final int COL_PASS_RATE = 7;
    public static final int COL_AVERAGE = 8;
    /** Cột điểm chữ đầu tiên (A); các cột sau theo thứ tự {@link ReportService#LETTERS}. */
    public static final int COL_FIRST_LETTER = 9;

    private static final String[] FIXED_COLUMNS = {"Mã lớp / HP", "Học phần", "Số lớp", "Sĩ số", "Có điểm",
        "Đạt", "Trượt", "Tỉ lệ đạt (%)", "Điểm TB"};

    public SectionStatsTableModel() {
        super(columnNames(), columnClasses());
    }

    private static String[] columnNames() {
        String[] names = new String[FIXED_COLUMNS.length + ReportService.LETTERS.size()];
        System.arraycopy(FIXED_COLUMNS, 0, names, 0, FIXED_COLUMNS.length);
        for (int i = 0; i < ReportService.LETTERS.size(); i++) {
            names[COL_FIRST_LETTER + i] = ReportService.LETTERS.get(i);
        }
        return names;
    }

    private static Class<?>[] columnClasses() {
        Class<?>[] classes = new Class<?>[FIXED_COLUMNS.length + ReportService.LETTERS.size()];
        for (int i = 0; i < classes.length; i++) {
            classes[i] = Integer.class;
        }
        classes[COL_CODE] = String.class;
        classes[COL_COURSE] = String.class;
        classes[COL_PASS_RATE] = BigDecimal.class;
        classes[COL_AVERAGE] = BigDecimal.class;
        return classes;
    }

    @Override
    protected Object valueAt(SectionStats s, int column) {
        if (column >= COL_FIRST_LETTER) {
            return s.letterCounts().get(ReportService.LETTERS.get(column - COL_FIRST_LETTER));
        }
        return switch (column) {
            case COL_CODE -> s.code();
            case COL_COURSE -> s.course().getName();
            case COL_SECTIONS -> s.sectionCount();
            case COL_ENROLLED -> s.enrolled();
            case COL_GRADED -> s.graded();
            case COL_PASSED -> s.passed();
            case COL_FAILED -> s.failed();
            case COL_PASS_RATE -> s.passRate();
            case COL_AVERAGE -> s.averageTotal();
            default -> throw new IndexOutOfBoundsException("Không có cột " + column);
        };
    }
}
