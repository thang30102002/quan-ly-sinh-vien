package com.qlsv.model;

import java.math.BigDecimal;

/**
 * Xếp loại học lực theo GPA hệ 4 (mục 5.3 docs/yeu-cau.md), xếp từ mốc cao xuống thấp.
 */
public enum AcademicRank {
    EXCELLENT("3.60", "Xuất sắc"),
    GOOD("3.20", "Giỏi"),
    FAIR("2.50", "Khá"),
    AVERAGE("2.00", "Trung bình"),
    WEAK("0.00", "Yếu");

    private final BigDecimal minGpa;
    private final String label;

    AcademicRank(String minGpa, String label) {
        this.minGpa = new BigDecimal(minGpa);
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** GPA tối thiểu của mức xếp loại (vd 3.60 với Xuất sắc), dạng 2 chữ số thập phân. */
    public BigDecimal getMinGpa() {
        return minGpa;
    }

    /**
     * @param gpa GPA đã làm tròn 2 chữ số (BR-13); so sánh bằng compareTo nên 3.6 và 3.60 như nhau
     * @return xếp loại, hoặc null nếu chưa có GPA (chưa có học phần nào có điểm)
     */
    public static AcademicRank of(BigDecimal gpa) {
        if (gpa == null) {
            return null;
        }
        for (AcademicRank rank : values()) {
            if (gpa.compareTo(rank.minGpa) >= 0) {
                return rank;
            }
        }
        return WEAK;
    }

    @Override
    public String toString() {
        return label;
    }
}
