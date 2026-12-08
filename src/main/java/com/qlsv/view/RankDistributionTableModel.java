package com.qlsv.view;

import com.qlsv.model.AcademicRank;
import com.qlsv.service.RankCount;

import java.math.BigDecimal;

/**
 * Phân bố xếp loại học lực theo GPA học kỳ (mục 5.3): mỗi mức một dòng, cuối là "Chưa có điểm".
 */
public class RankDistributionTableModel extends ListTableModel<RankCount> {

    public static final int COL_RANK = 0;
    public static final int COL_RANGE = 1;
    public static final int COL_COUNT = 2;
    public static final int COL_PERCENT = 3;

    static final String NO_GRADE = "Chưa có điểm";

    private static final BigDecimal CENT = new BigDecimal("0.01");
    private static final String MAX_GPA = "4.00";

    public RankDistributionTableModel() {
        super(new String[] {"Xếp loại", "Khoảng GPA", "Số sinh viên", "Tỉ lệ (%)"},
              new Class<?>[] {String.class, String.class, Integer.class, BigDecimal.class});
    }

    @Override
    protected Object valueAt(RankCount r, int column) {
        return switch (column) {
            case COL_RANK -> r.rank() != null ? r.rank().getLabel() : NO_GRADE;
            case COL_RANGE -> rangeOf(r.rank());
            case COL_COUNT -> r.count();
            case COL_PERCENT -> r.percent();
            default -> throw new IndexOutOfBoundsException("Không có cột " + column);
        };
    }

    /** Khoảng GPA của mức, vd "3.20 – 3.59"; mức thấp nhất là "< 2.00". */
    static String rangeOf(AcademicRank rank) {
        if (rank == null) {
            return "–";
        }
        AcademicRank[] ranks = AcademicRank.values();
        int i = rank.ordinal();
        if (i == ranks.length - 1) {
            return "< " + ranks[i - 1].getMinGpa().toPlainString();
        }
        String upper = i == 0 ? MAX_GPA : ranks[i - 1].getMinGpa().subtract(CENT).toPlainString();
        return rank.getMinGpa().toPlainString() + " – " + upper;
    }

}
