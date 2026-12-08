package com.qlsv.service;

import com.qlsv.model.AcademicRank;

import java.math.BigDecimal;
import java.util.List;

/**
 * Bảng điểm cá nhân của một sinh viên qua mọi học kỳ.
 *
 * @param semesters          bảng điểm từng học kỳ, xếp theo thời gian
 * @param cumulativeGpa      GPA tích lũy, mỗi học phần chỉ tính lần điểm cao nhất (BR-12, BR-13);
 *                           null nếu chưa có học phần nào có điểm
 * @param accumulatedCredits số tín chỉ tích lũy: tín chỉ các học phần có lần cao nhất đạt (BR-11, BR-12)
 * @param rank               xếp loại theo GPA tích lũy, null nếu chưa có GPA
 */
public record Transcript(List<SemesterTranscript> semesters, BigDecimal cumulativeGpa,
                         int accumulatedCredits, AcademicRank rank) {

    public Transcript {
        semesters = List.copyOf(semesters);
    }
}
