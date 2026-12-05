package com.qlsv.service;

import com.qlsv.model.AcademicRank;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Semester;

import java.math.BigDecimal;
import java.util.List;

/**
 * Bảng điểm của sinh viên trong một học kỳ.
 *
 * @param semester           học kỳ
 * @param enrollments        các lượt đăng ký trong học kỳ, kể cả chưa có điểm
 * @param gpa                GPA học kỳ (BR-12, BR-13), null nếu chưa có học phần nào có điểm
 * @param registeredCredits  tổng tín chỉ đã đăng ký trong học kỳ
 * @param passedCredits      tổng tín chỉ của các học phần đạt trong học kỳ (BR-11)
 * @param rank               xếp loại theo GPA học kỳ, null nếu chưa có GPA
 */
public record SemesterTranscript(Semester semester, List<Enrollment> enrollments, BigDecimal gpa,
                                 int registeredCredits, int passedCredits, AcademicRank rank) {

    public SemesterTranscript {
        enrollments = List.copyOf(enrollments);
    }
}
