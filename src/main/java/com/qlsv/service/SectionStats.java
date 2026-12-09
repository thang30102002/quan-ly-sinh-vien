package com.qlsv.service;

import com.qlsv.model.Course;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Thống kê kết quả của một lớp học phần, hoặc của một học phần khi gộp các lớp (mục 3.5).
 *
 * @param code         mã lớp học phần (vd IT101-01), hoặc mã học phần khi gộp (vd IT101)
 * @param course       học phần
 * @param sectionCount số lớp học phần được gộp (1 nếu không gộp)
 * @param enrolled     sĩ số (số lượt đăng ký)
 * @param graded       số sinh viên đã có điểm tổng kết
 * @param passed       số sinh viên đạt, tổng kết từ 4.0 (BR-11)
 * @param failed       số sinh viên trượt (điểm F)
 * @param passRate     tỉ lệ đạt % trên số đã có điểm, 1 chữ số thập phân; null nếu chưa ai có điểm
 * @param averageTotal điểm tổng kết trung bình của người đã có điểm, 2 chữ số thập phân; null nếu chưa ai có điểm
 * @param letterCounts số sinh viên theo từng điểm chữ, đủ A…F theo thứ tự {@link ReportService#LETTERS}
 */
public record SectionStats(String code, Course course, int sectionCount, int enrolled, int graded,
                           int passed, int failed, BigDecimal passRate, BigDecimal averageTotal,
                           Map<String, Integer> letterCounts) {

    public SectionStats {
        letterCounts = Collections.unmodifiableMap(new LinkedHashMap<>(letterCounts));
    }
}
