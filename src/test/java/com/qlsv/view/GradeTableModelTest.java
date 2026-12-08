package com.qlsv.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.exception.ValidationException;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Gender;
import com.qlsv.model.Semester;
import com.qlsv.model.Student;
import com.qlsv.model.StudentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GradeTableModelTest {

    private GradeTableModel model;
    private Enrollment enrollment;

    @BeforeEach
    void setUp() {
        model = new GradeTableModel();
        Student student = new Student(1, "SV2026001", "Nguyễn Văn An",
                LocalDate.of(2006, 1, 1), Gender.MALE, null, null, "CNTT-K24A", 2024, StudentStatus.STUDYING);
        Semester semester = new Semester(1, "2026-1", "HK1",
                LocalDate.of(2026, 9, 1), LocalDate.of(2027, 1, 15), true);
        Course course = new Course(1, "IT101", "Nhập môn", 3, null);
        ClassSection section = new ClassSection(1, "IT101-01", course, semester, "GV A", 40);
        enrollment = new Enrollment(student, section);
        enrollment.setId(1);
        model.setItems(List.of(enrollment));
    }

    @Test
    void chiChoSuaBaCotDiemThanhPhan() {
        assertFalse(model.isCellEditable(0, GradeTableModel.COL_STT));
        assertFalse(model.isCellEditable(0, GradeTableModel.COL_STUDENT_CODE));
        assertFalse(model.isCellEditable(0, GradeTableModel.COL_FULL_NAME));
        assertTrue(model.isCellEditable(0, GradeTableModel.COL_ATTENDANCE));
        assertTrue(model.isCellEditable(0, GradeTableModel.COL_MIDTERM));
        assertTrue(model.isCellEditable(0, GradeTableModel.COL_FINAL));
        assertFalse(model.isCellEditable(0, GradeTableModel.COL_TOTAL));
        assertFalse(model.isCellEditable(0, GradeTableModel.COL_LETTER));
        assertFalse(model.isCellEditable(0, GradeTableModel.COL_GPA4));
        assertFalse(model.isCellEditable(0, GradeTableModel.COL_RESULT));
    }

    @Test
    void nhapDuBaDiem_tuDongTinhTongChuHe4VaKetQua() {
        model.setValueAt("9", 0, GradeTableModel.COL_ATTENDANCE);
        model.setValueAt("7", 0, GradeTableModel.COL_MIDTERM);
        model.setValueAt("6.5", 0, GradeTableModel.COL_FINAL);

        assertEquals("6.9", model.getValueAt(0, GradeTableModel.COL_TOTAL));
        assertEquals("C+", model.getValueAt(0, GradeTableModel.COL_LETTER));
        assertEquals("2.5", model.getValueAt(0, GradeTableModel.COL_GPA4));
        assertEquals("Đạt", model.getValueAt(0, GradeTableModel.COL_RESULT));

        model.setValueAt("1.0", 0, GradeTableModel.COL_FINAL);
        assertEquals("3.6", model.getValueAt(0, GradeTableModel.COL_TOTAL));
        assertEquals("F", model.getValueAt(0, GradeTableModel.COL_LETTER));
        assertEquals("Trượt", model.getValueAt(0, GradeTableModel.COL_RESULT));
    }

    @Test
    void xoaMotDiemThanhPhan_xoaTongKetChuVaHe4() {
        model.setValueAt("8", 0, GradeTableModel.COL_ATTENDANCE);
        model.setValueAt("8", 0, GradeTableModel.COL_MIDTERM);
        model.setValueAt("8", 0, GradeTableModel.COL_FINAL);
        model.setValueAt("", 0, GradeTableModel.COL_FINAL);

        assertNull(enrollment.getFinalExam());
        assertNull(enrollment.getTotal());
        assertEquals("", model.getValueAt(0, GradeTableModel.COL_TOTAL));
        assertEquals("", model.getValueAt(0, GradeTableModel.COL_LETTER));
        assertEquals("", model.getValueAt(0, GradeTableModel.COL_GPA4));
    }

    @Test
    void nhapSaiGiaTri_nemValidationExceptionVaKhongGhiDe() {
        model.setValueAt("8.0", 0, GradeTableModel.COL_ATTENDANCE);

        assertThrows(ValidationException.class, () -> model.setValueAt("abc", 0, GradeTableModel.COL_ATTENDANCE));
        assertThrows(ValidationException.class, () -> model.setValueAt("-1", 0, GradeTableModel.COL_MIDTERM));
        assertThrows(ValidationException.class, () -> model.setValueAt("10.5", 0, GradeTableModel.COL_FINAL));
        assertThrows(ValidationException.class, () -> model.setValueAt("7.25", 0, GradeTableModel.COL_FINAL));

        assertEquals(new BigDecimal("8.0"), enrollment.getAttendance());
        assertNull(enrollment.getMidterm());
        assertNull(enrollment.getFinalExam());
    }

    @Test
    void theoDoiThayDoiChuaLuu_soVoiLucTai() {
        assertFalse(model.hasUnsavedChanges());
        assertTrue(model.getChangedItems().isEmpty());

        model.setValueAt("8.0", 0, GradeTableModel.COL_ATTENDANCE);
        assertTrue(model.hasUnsavedChanges());
        assertEquals(List.of(enrollment), model.getChangedItems());

        // Sửa về đúng giá trị lúc tải thì không còn là thay đổi
        model.setValueAt("", 0, GradeTableModel.COL_ATTENDANCE);
        assertFalse(model.hasUnsavedChanges());
    }

    @Test
    void theoDoiThayDoi_8Phay5Va8Phay50LaCungMotDiem() {
        enrollment.setAttendance(new BigDecimal("8.5"));
        model.setItems(List.of(enrollment));

        model.setValueAt("8.50", 0, GradeTableModel.COL_ATTENDANCE);
        assertFalse(model.hasUnsavedChanges());

        model.setItems(List.of());
        assertFalse(model.hasUnsavedChanges());
    }
}
