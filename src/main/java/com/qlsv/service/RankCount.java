package com.qlsv.service;

import com.qlsv.model.AcademicRank;

import java.math.BigDecimal;

/**
 * Một dòng của bảng phân bố xếp loại học lực.
 *
 * @param rank    mức xếp loại; null là dòng "Chưa có điểm" (sinh viên chưa có GPA học kỳ, BR-13)
 * @param count   số sinh viên
 * @param percent tỉ lệ % trên số sinh viên đã có GPA, 1 chữ số thập phân;
 *                null với dòng "Chưa có điểm" hoặc khi chưa sinh viên nào có GPA
 */
public record RankCount(AcademicRank rank, int count, BigDecimal percent) {
}
