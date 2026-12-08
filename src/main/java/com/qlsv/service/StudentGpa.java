package com.qlsv.service;

import com.qlsv.model.AcademicRank;
import com.qlsv.model.Student;

import java.math.BigDecimal;

/**
 * GPA học kỳ của một sinh viên, dùng cho Top N và danh sách cảnh báo học vụ.
 *
 * @param student           sinh viên
 * @param gpa               GPA học kỳ (BR-12, BR-13), null nếu trong học kỳ chưa có học phần nào có điểm
 * @param registeredCredits tổng tín chỉ đã đăng ký trong học kỳ
 * @param passedCredits     tổng tín chỉ các học phần đạt trong học kỳ (BR-11)
 * @param rank              xếp loại theo GPA học kỳ (mục 5.3), null nếu chưa có GPA
 */
public record StudentGpa(Student student, BigDecimal gpa, int registeredCredits, int passedCredits,
                         AcademicRank rank) {
}
