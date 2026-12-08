package com.qlsv.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.exception.BusinessException;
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

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import javax.swing.JOptionPane;
import javax.swing.JTextField;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
    private boolean failFindSections;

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
                new ClassSectionService(sectionDAO) {
                    @Override
                    public List<ClassSection> findBySemester(int semesterId) {
                        if (failFindSections) {
                            throw new BusinessException("Lỗi CSDL khi tải danh sách lớp học phần");
                        }
                        return super.findBySemester(semesterId);
                    }
                },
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

    @Test
    void onSave_chiLuuDongDaSua_khongGhiDeDiemNguoiKhacVuaNhap() {
        // Người khác vừa nhập điểm cho e2 sau khi bảng đã được tải
        Enrollment other = enrollmentDAO.findById(e2.getId());
        other.setAttendance(new BigDecimal("7.0"));
        enrollmentDAO.byId.put(e2.getId(), other);

        view.getTblGrades().setValueAt("9.0", 0, GradeTableModel.COL_ATTENDANCE);
        controller.onSave();

        assertEquals(JOptionPane.INFORMATION_MESSAGE, dialogs.lastMessageType);
        assertTrue(dialogs.lastMessage.contains("1 sinh viên"), dialogs.lastMessage);
        assertEquals(new BigDecimal("9.0"), enrollmentDAO.findById(e1.getId()).getAttendance());
        assertEquals(new BigDecimal("7.0"), enrollmentDAO.findById(e2.getId()).getAttendance());
    }

    @Test
    void onSave_khongCoThayDoi_khongGoiLuu() {
        enrollmentDAO.failOnUpdateGrades = new SQLException("không được gọi", "08006");

        controller.onSave();

        assertEquals(JOptionPane.INFORMATION_MESSAGE, dialogs.lastMessageType);
        assertTrue(dialogs.lastMessage.contains("Không có thay đổi"));
    }

    @Test
    void onSave_luotDangKyDaBiHuy_baoLoiKhongBaoThanhCong() {
        view.getTblGrades().setValueAt("9.0", 1, GradeTableModel.COL_ATTENDANCE);
        enrollmentDAO.byId.remove(e2.getId());

        controller.onSave();

        assertEquals(1, dialogs.messages.size());
        assertEquals(JOptionPane.ERROR_MESSAGE, dialogs.lastMessageType);
        assertTrue(dialogs.lastMessage.contains("SV2026002"), dialogs.lastMessage);
    }

    @Test
    void onTabSelected_conDiemChuaLuu_khongTaiLaiBang() {
        view.getTblGrades().setValueAt("9.0", 0, GradeTableModel.COL_ATTENDANCE);

        controller.onTabSelected();

        assertEquals("9.0", view.getTblGrades().getValueAt(0, GradeTableModel.COL_ATTENDANCE));
        assertTrue(dialogs.messages.isEmpty());
    }

    @Test
    void onTabSelected_dangSuaO_khongBoGiaTriDangGo() {
        view.getTblGrades().editCellAt(0, GradeTableModel.COL_ATTENDANCE);
        ((JTextField) view.getTblGrades().getEditorComponent()).setText("9.5");

        controller.onTabSelected();

        assertTrue(view.getTblGrades().isEditing());
        assertEquals("9.5", ((JTextField) view.getTblGrades().getEditorComponent()).getText());
    }

    @Test
    void taiLai_conDiemChuaLuu_chonKhongThiGiuNguyen() {
        view.getTblGrades().setValueAt("9.0", 0, GradeTableModel.COL_ATTENDANCE);
        dialogs.confirmResponse = JOptionPane.NO_OPTION;

        view.getBtnReload().doClick();

        assertEquals(DialogHandler.TITLE_CONFIRM, dialogs.lastTitle);
        assertTrue(dialogs.lastMessage.contains("chưa lưu"));
        assertEquals("9.0", view.getTblGrades().getValueAt(0, GradeTableModel.COL_ATTENDANCE));
    }

    @Test
    void lamMoi_conDiemChuaLuu_chonCoThiTaiLaiTuCSDL() {
        view.getTblGrades().setValueAt("9.0", 0, GradeTableModel.COL_ATTENDANCE);
        dialogs.confirmResponse = JOptionPane.YES_OPTION;

        view.getBtnRefresh().doClick();

        assertEquals(DialogHandler.TITLE_CONFIRM, dialogs.lastTitle);
        assertEquals("", view.getTblGrades().getValueAt(0, GradeTableModel.COL_ATTENDANCE));
    }

    @Test
    void doiLop_conDiemChuaLuu_chonKhongThiChonLaiLopCu() throws SQLException {
        ClassSection section2 = new ClassSection("IT101-02", section.getCourse(), semester, "GV B", 40);
        sectionDAO.insert(section2);
        controller.reloadLookups();
        assertEquals(2, view.getCboSection().getItemCount());
        ClassSection shown = (ClassSection) view.getCboSection().getSelectedItem();

        view.getTblGrades().setValueAt("9.0", 0, GradeTableModel.COL_ATTENDANCE);
        dialogs.confirmResponse = JOptionPane.NO_OPTION;
        view.getCboSection().setSelectedIndex(1);

        assertEquals(shown, view.getCboSection().getSelectedItem());
        assertEquals("9.0", view.getTblGrades().getValueAt(0, GradeTableModel.COL_ATTENDANCE));
    }

    @Test
    void oDangSuaSai_khongBiHuyVaKhongTaiLai() {
        assertNull(view.getTblGrades().getClientProperty("terminateEditOnFocusLost"));

        view.getTblGrades().editCellAt(0, GradeTableModel.COL_ATTENDANCE);
        ((JTextField) view.getTblGrades().getEditorComponent()).setText("11");

        view.getBtnReload().doClick();

        assertTrue(view.getTblGrades().isEditing());
        assertEquals("11", ((JTextField) view.getTblGrades().getEditorComponent()).getText());
        assertEquals(JOptionPane.ERROR_MESSAGE, dialogs.lastMessageType);
    }

    @Test
    void doiHocKy_taiDanhSachLopLoi_xoaLopVaBangDiemCu() {
        Semester semester2 = new Semester("2026-2", "Học kỳ 2",
                LocalDate.of(2027, 2, 1), LocalDate.of(2027, 6, 15), false);
        try {
            semesterDAO.insert(semester2);
        } catch (SQLException e) {
            throw new AssertionError(e);
        }
        controller.reloadLookups();
        assertEquals(2, view.getTblGrades().getRowCount());

        failFindSections = true;
        view.getCboSemester().setSelectedItem(findSemester("2026-2"));

        assertEquals(0, view.getCboSection().getItemCount());
        assertEquals(0, view.getTblGrades().getRowCount());
        assertEquals(JOptionPane.ERROR_MESSAGE, dialogs.lastMessageType);
    }

    // ---------- Xuất Excel (#17) ----------

    @Test
    void onExport_ghiFileExcelBangDiemLop(@TempDir Path dir) throws IOException {
        view.getTblGrades().setValueAt("9.0", 0, GradeTableModel.COL_ATTENDANCE);
        view.getTblGrades().setValueAt("7.0", 0, GradeTableModel.COL_MIDTERM);
        view.getTblGrades().setValueAt("6.5", 0, GradeTableModel.COL_FINAL);
        controller.onSave();
        dialogs.messages.clear();
        dialogs.saveFile = dir.resolve("lop.xlsx");

        controller.onExport();

        assertEquals("BangDiem_IT101-01_2026-1.xlsx", dialogs.lastSuggestedFileName);
        assertEquals(JOptionPane.INFORMATION_MESSAGE, dialogs.lastMessageType);
        assertTrue(dialogs.lastMessage.contains("IT101-01 (2 sinh viên)"));
        try (InputStream in = Files.newInputStream(dialogs.saveFile);
             Workbook wb = new XSSFWorkbook(in)) {
            Sheet sheet = wb.getSheetAt(0);
            // dòng 0–3 là tiêu đề, 4 trống, 5 tên cột, dữ liệu từ dòng 6
            assertEquals("Nguyễn Văn An", sheet.getRow(6).getCell(2).getStringCellValue());
            assertEquals(6.9, sheet.getRow(6).getCell(7).getNumericCellValue(), 1e-9);
            assertEquals("Trần Thị Bình", sheet.getRow(7).getCell(2).getStringCellValue());
        }
    }

    @Test
    void onExport_conDiemChuaLuu_nhacLuuTruocVaKhongHoiNoiLuu(@TempDir Path dir) {
        view.getTblGrades().setValueAt("9.0", 0, GradeTableModel.COL_ATTENDANCE);
        dialogs.saveFile = dir.resolve("lop.xlsx");

        controller.onExport();

        assertEquals(JOptionPane.WARNING_MESSAGE, dialogs.lastMessageType);
        assertTrue(dialogs.lastMessage.contains("chưa lưu"));
        assertNull(dialogs.lastSuggestedFileName);
        assertFalse(Files.exists(dialogs.saveFile));
    }

    @Test
    void onExport_bamHuy_khongLamGi() {
        dialogs.saveFile = null;

        controller.onExport();

        assertEquals("BangDiem_IT101-01_2026-1.xlsx", dialogs.lastSuggestedFileName);
        assertTrue(dialogs.messages.isEmpty());
    }

    @Test
    void onExport_khongGhiDuocFile_baoLoi(@TempDir Path dir) {
        dialogs.saveFile = dir.resolve("khong-co-thu-muc").resolve("lop.xlsx");

        controller.onExport();

        assertEquals(JOptionPane.ERROR_MESSAGE, dialogs.lastMessageType);
        assertTrue(dialogs.lastMessage.startsWith("Không ghi được file lop.xlsx"));
        dialogs.assertNoRuleCodes();
    }

    @Test
    void onExport_chuaCoLop_nhacChonLop() {
        failFindSections = true;
        controller.reloadLookups();
        dialogs.messages.clear();

        controller.onExport();

        assertEquals(JOptionPane.WARNING_MESSAGE, dialogs.lastMessageType);
        assertEquals("Chưa chọn lớp học phần để xuất bảng điểm", dialogs.lastMessage);
        assertNull(dialogs.lastSuggestedFileName);
    }

    // ---------- Nhập điểm từ Excel (#17) ----------

    @Test
    void onImport_dienDiemVaoBangChuaLuu_bamLuuMoiGhiCSDL(@TempDir Path dir) throws IOException {
        dialogs.openFile = writeGrades(dir,
                new Object[] {"Mã SV", "Chuyên cần", "Giữa kỳ", "Cuối kỳ"},
                new Object[] {"SV2026001", 9, 7, 6.5},
                new Object[] {"SV2026002", null, 8, null});

        controller.onImport();

        assertEquals(JOptionPane.INFORMATION_MESSAGE, dialogs.lastMessageType);
        assertTrue(dialogs.lastMessage.startsWith("Đã đọc điểm của 2 sinh viên từ file diem.xlsx."));
        assertTrue(dialogs.lastMessage.contains("Có 2 sinh viên có điểm khác điểm đã lưu"));
        // 9×0.1 + 7×0.3 + 6.5×0.6 = 6.9, tính lại như khi gõ tay (BR-09)
        assertEquals("6.9", view.getTblGrades().getValueAt(0, GradeTableModel.COL_TOTAL));
        assertEquals("8.0", view.getTblGrades().getValueAt(1, GradeTableModel.COL_MIDTERM));
        assertEquals("", view.getTblGrades().getValueAt(1, GradeTableModel.COL_TOTAL));
        // chưa ghi CSDL cho tới khi bấm Lưu điểm
        assertNull(enrollmentDAO.findById(e1.getId()).getTotal());

        controller.onSave();

        assertEquals(new BigDecimal("6.9"), enrollmentDAO.findById(e1.getId()).getTotal());
        assertEquals(new BigDecimal("8.0"), enrollmentDAO.findById(e2.getId()).getMidterm());
    }

    @Test
    void onImport_oTrong_giuNguyenDiemDangCo(@TempDir Path dir) throws IOException {
        view.getTblGrades().setValueAt("5.0", 1, GradeTableModel.COL_ATTENDANCE);
        dialogs.openFile = writeGrades(dir,
                new Object[] {"Mã SV", "Chuyên cần", "Giữa kỳ", "Cuối kỳ"},
                new Object[] {"SV2026002", null, 8, null});

        controller.onImport();

        assertEquals("5.0", view.getTblGrades().getValueAt(1, GradeTableModel.COL_ATTENDANCE));
        assertEquals("8.0", view.getTblGrades().getValueAt(1, GradeTableModel.COL_MIDTERM));
        assertTrue(dialogs.lastMessage.contains("kể cả các điểm đã sửa trước đó"));
    }

    @Test
    void onImport_coDongLoi_canhBaoKemSoDong_dongDungVanDien(@TempDir Path dir) throws IOException {
        dialogs.openFile = writeGrades(dir,
                new Object[] {"Mã SV", "Chuyên cần", "Giữa kỳ", "Cuối kỳ"},
                new Object[] {"SV2026001", 9, 7, 6.5},
                new Object[] {"SV2026999", 9, 7, 6.5},
                new Object[] {"SV2026002", 12, 7, 6.5});

        controller.onImport();

        assertEquals(JOptionPane.WARNING_MESSAGE, dialogs.lastMessageType);
        assertTrue(dialogs.lastMessage.contains("2 dòng bị bỏ qua:"));
        assertTrue(dialogs.lastMessage.contains("- Dòng 3: Sinh viên SV2026999 không thuộc lớp IT101-01"));
        assertTrue(dialogs.lastMessage.contains("- Dòng 4: Điểm chuyên cần"));
        dialogs.assertNoRuleCodes();
        assertEquals("6.9", view.getTblGrades().getValueAt(0, GradeTableModel.COL_TOTAL));
        assertEquals("", view.getTblGrades().getValueAt(1, GradeTableModel.COL_ATTENDANCE));
    }

    @Test
    void onImport_fileCuaLopKhac_baoLoiVaKhongDoiBang(@TempDir Path dir) throws IOException {
        dialogs.openFile = writeGrades(dir,
                new Object[] {"Lớp học phần: IT101-02 - Nhập môn lập trình (3 tín chỉ)"},
                new Object[] {"Mã SV", "Chuyên cần", "Giữa kỳ", "Cuối kỳ"},
                new Object[] {"SV2026001", 9, 7, 6.5});

        controller.onImport();

        assertEquals(JOptionPane.ERROR_MESSAGE, dialogs.lastMessageType);
        assertTrue(dialogs.lastMessage.startsWith("File là bảng điểm của lớp IT101-02"));
        assertEquals("", view.getTblGrades().getValueAt(0, GradeTableModel.COL_ATTENDANCE));
    }

    @Test
    void onImport_bamHuy_khongLamGi() {
        dialogs.openFile = null;

        controller.onImport();

        assertEquals(1, dialogs.openFileRequests);
        assertTrue(dialogs.messages.isEmpty());
    }

    /** Ghi file diem.xlsx; mỗi mảng là một dòng, null là ô trống, Number ghi dạng số. */
    private static Path writeGrades(Path dir, Object[]... rows) throws IOException {
        Path file = dir.resolve("diem.xlsx");
        try (Workbook wb = new XSSFWorkbook(); OutputStream out = Files.newOutputStream(file)) {
            Sheet sheet = wb.createSheet();
            for (int r = 0; r < rows.length; r++) {
                org.apache.poi.ss.usermodel.Row row = sheet.createRow(r);
                for (int c = 0; c < rows[r].length; c++) {
                    Object v = rows[r][c];
                    if (v instanceof Number n) {
                        row.createCell(c).setCellValue(n.doubleValue());
                    } else if (v != null) {
                        row.createCell(c).setCellValue(v.toString());
                    }
                }
            }
            wb.write(out);
        }
        return file;
    }

    private Semester findSemester(String code) {
        for (int i = 0; i < view.getCboSemester().getItemCount(); i++) {
            Semester s = view.getCboSemester().getItemAt(i);
            if (code.equals(s.getSemesterCode())) {
                return s;
            }
        }
        throw new AssertionError("Không thấy học kỳ " + code);
    }
}
