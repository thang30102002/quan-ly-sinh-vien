package com.qlsv.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

/** Xếp loại học lực theo GPA hệ 4 (mục 5.3 docs/yeu-cau.md), thử các mốc biên. */
class AcademicRankTest {

    @ParameterizedTest(name = "GPA {0} → {1}")
    @CsvSource({
            "4.00, EXCELLENT",
            "3.60, EXCELLENT",
            "3.6, EXCELLENT",
            "3.59, GOOD",
            "3.20, GOOD",
            "3.19, FAIR",
            "2.50, FAIR",
            "2.49, AVERAGE",
            "2.00, AVERAGE",
            "1.99, WEAK",
            "0.00, WEAK"
    })
    void of_dungMocBien(String gpa, AcademicRank expected) {
        assertEquals(expected, AcademicRank.of(new BigDecimal(gpa)));
    }

    @Test
    void of_chuaCoGpa_traVeNull() {
        assertNull(AcademicRank.of(null));
    }

    @Test
    void nhanTiengViet() {
        assertEquals("Xuất sắc", AcademicRank.EXCELLENT.getLabel());
        assertEquals("Giỏi", AcademicRank.GOOD.getLabel());
        assertEquals("Khá", AcademicRank.FAIR.getLabel());
        assertEquals("Trung bình", AcademicRank.AVERAGE.getLabel());
        assertEquals("Yếu", AcademicRank.WEAK.toString());
    }
}
