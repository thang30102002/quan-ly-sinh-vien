package com.qlsv.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Gender;
import com.qlsv.model.Semester;
import com.qlsv.model.Student;
import com.qlsv.model.StudentStatus;
import com.qlsv.service.ClassSectionService;
import com.qlsv.service.GradeService;
import com.qlsv.service.SemesterService;
import com.qlsv.testutil.FakeClassSectionDAO;
import com.qlsv.testutil.FakeCourseDAO;
import com.qlsv.testutil.FakeEnrollmentDAO;
import com.qlsv.testutil.FakeScheduleDAO;
import com.qlsv.testutil.FakeSemesterDAO;
import com.qlsv.testutil.FakeStudentDAO;
import com.qlsv.testutil.RecordingDialogHandler;
import com.qlsv.view.GradePanel;
import com.qlsv.view.GradeTableModel;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;

import javax.swing.JOptionPane;
import javax.swing.JTextField;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GradeControllerTest {

    private FakeSemesterDAO semesterDAO;
    private FakeCourseDAO courseDAO;
    private FakeClassSectionDAO sectionDAO;
    private FakeStudentDAO studentDAO;
    private FakeEnrollmentDAO enrollmentDAO;

    private GradePanel view;
    private RecordingDialogHandler dialogs;
    private GradeController controller;

    private Semester semester;
    private ClassSection section;
    private Enrollment e1;
    private Enrollment e2;

    @BeforeEach
    void setUp() throws SQLException {
        semesterDAO = new FakeSemesterDAO();
        courseDAO = new FakeCourseDAO();
        sectionDAO = new FakeClassSectionDAO();
        studentDAO = new FakeStudentDAO();
        enrollmentDAO = new FakeEnrollmentDAO(new FakeScheduleDAO());

        semester = new Semester("2026-1", "Học kỳ 1",
                LocalDate.of(2026, 9, 1), LocalDate.of(2027, 1, 15), true);
        semesterDAO.insert(semester);

        Course course = new Course("IT101", "Nhập môn lập trình", 3, null);
        courseDAO.insert(course);

        section = new ClassSection("IT101-01", course, semester, "GV A", 40);
        sectionDAO.insert(section);

        Student sv1 = new Student("SV2026001", "Nguyễn Văn An", LocalDate.of(2006, 1, 1),
                Gender.MALE, null, null, "CNTT-K24A", 2024, StudentStatus.STUDYING);
        Student sv2 = new Student("SV2026002", "Trần Thị Bình", LocalDate.of(2006, 2, 2),
                Gender.FEMALE, null, null, "CNTT-K24A", 2024, StudentStatus.STUDYING);
        studentDAO.insert(sv1);
        studentDAO.insert(sv2);

        e1 = new Enrollment(sv1, section);
        e2 = new Enrollment(sv2, section);
        enrollmentDAO.register(e1);
        enrollmentDAO.register(e2);

        view = new GradePanel();
        dialogs = new RecordingDialogHandler();
        controller = new GradeController(
                view,
                new SemesterService(semesterDAO),
                new ClassSectionService(sectionDAO),
                new GradeService(enrollmentDAO));
        controller.setDialogHandler(dialogs);
        controller.reloadLookups();
    }

    @Test
    void reloadLookups_taiDungDanhSachSinhVienCuaLop() {
        assertEquals(1, view.getCboSemester().getItemCount());
        assertEquals(1, view.getCboSection().getItemCount());
        assertEquals(2, view.getTblGrades().getRowCount());
        assertEquals("SV2026001", view.getTblGrades().getValueAt(0, GradeTableModel.COL_STUDENT_CODE));
        assertEquals("SV2026002", view.getTblGrades().getValueAt(1, GradeTableModel.COL_STUDENT_CODE));
    }

    @Test
    void onSave_diemHopLe_luuCaLopVaHienThongBaoThanhCong() {
        view.getTblGrades().setValueAt("9.0", 0, GradeTableModel.COL_ATTENDANCE);
        view.getTblGrades().setValueAt("7.0", 0, GradeTableModel.COL_MIDTERM);
        view.getTblGrades().setValueAt("6.5", 0, GradeTableModel.COL_FINAL);

        view.getTblGrades().setValueAt("8.0", 1, GradeTableModel.COL_ATTENDANCE);
        view.getTblGrades().setValueAt("8.0", 1, GradeTableModel.COL_MIDTERM);
        view.getTblGrades().setValueAt("9.0", 1, GradeTableModel.COL_FINAL);

        controller.onSave();

        assertEquals(1, dialogs.messages.size());
        assertEquals(JOptionPane.INFORMATION_MESSAGE, dialogs.lastMessageType);
        dialogs.assertNoRuleCodes();
        assertEquals(new BigDecimal("6.9"), enrollmentDAO.findById(e1.getId()).getTotal());
        assertEquals(new BigDecimal("8.6"), enrollmentDAO.findById(e2.getId()).getTotal());
    }

    @Test
    void onSave_oDangSuaKhongHopLe_baoLoiNgayVaKhongLuu() {
        view.getTblGrades().setValueAt("9.0", 0, GradeTableModel.COL_ATTENDANCE);
        view.getTblGrades().setValueAt("9.0", 0, GradeTableModel.COL_MIDTERM);
        view.getTblGrades().setValueAt("9.0", 0, GradeTableModel.COL_FINAL);

        view.getTblGrades().editCellAt(1, GradeTableModel.COL_ATTENDANCE);
        JTextField editor = (JTextField) view.getTblGrades().getEditorComponent();
        editor.setText("11");

        controller.onSave();

        assertEquals(1, dialogs.messages.size());
        assertEquals(JOptionPane.ERROR_MESSAGE, dialogs.lastMessageType);
        assertTrue(dialogs.lastMessage.contains("0 đến 10"));
        dialogs.assertNoRuleCodes();
        assertNull(enrollmentDAO.findById(e1.getId()).getTotal());
        assertNull(enrollmentDAO.findById(e2.getId()).getAttendance());
    }

    @Test
    void onSave_duLieuTrongBangSai_khongLuuDongNao() {
        GradeTableModel model = (GradeTableModel) view.getTblGrades().getModel();
        Enrollment first = model.getItemAt(0);
        first.setAttendance(new BigDecimal("9.0"));
        first.setMidterm(new BigDecimal("9.0"));
        first.setFinalExam(new BigDecimal("9.0"));

        Enrollment second = model.getItemAt(1);
        second.setAttendance(new BigDecimal("10.5"));

        controller.onSave();

        assertEquals(1, dialogs.messages.size());
        assertEquals(JOptionPane.ERROR_MESSAGE, dialogs.lastMessageType);
        assertTrue(dialogs.lastMessage.contains("0 đến 10"));
        dialogs.assertNoRuleCodes();
        assertNull(enrollmentDAO.findById(e1.getId()).getTotal());
    }
}
