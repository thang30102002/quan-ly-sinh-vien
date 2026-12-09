package com.qlsv.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import com.qlsv.service.GpaCalculator;
import com.qlsv.service.StudentService;
import com.qlsv.service.Transcript;
import com.qlsv.service.TranscriptService;
import com.qlsv.testutil.FakeEnrollmentDAO;
import com.qlsv.testutil.FakeScheduleDAO;
import com.qlsv.testutil.FakeStudentDAO;
import com.qlsv.testutil.RecordingDialogHandler;
import com.qlsv.view.TranscriptPanel;
import com.qlsv.view.TranscriptTableModel;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;

import javax.swing.JOptionPane;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Test luồng giao diện bảng điểm cá nhân với DAO giả, không cần CSDL.
 * An học IT101 hai lần (3.0 F ở HK 2025-2, 6.0 C ở HK 2026-1) và ENG101 8.5 (A, 2 TC) ở HK 2025-2;
 * Bình chưa đăng ký lớp nào.
 */
class TranscriptControllerTest {

    private FakeEnrollmentDAO enrollmentDAO;
    private TranscriptPanel panel;
    private TranscriptController controller;
    private RecordingDialogHandler dialog;
    private Student an;
    private Student binh;
    private boolean failTranscript;

    @BeforeEach
    void setUp() throws SQLException {
        FakeStudentDAO studentDAO = new FakeStudentDAO();
        an = new Student("SV2026001", "Nguyễn Văn An", LocalDate.of(2006, 1, 1), Gender.MALE,
                null, null, "CNTT-K26A", 2026, StudentStatus.STUDYING);
        binh = new Student("SV2026002", "Trần Thị Bình", LocalDate.of(2006, 2, 2), Gender.FEMALE,
                null, null, "CNTT-K26A", 2026, StudentStatus.STUDYING);
        studentDAO.insert(an);
        studentDAO.insert(binh);

        Semester hk1 = new Semester(1, "2025-2", "HK2 2025-2026", LocalDate.of(2026, 1, 12),
                LocalDate.of(2026, 5, 31), false);
        Semester hk2 = new Semester(2, "2026-1", "HK1 2026-2027", LocalDate.of(2026, 9, 7),
                LocalDate.of(2027, 1, 17), true);
        Course it101 = new Course(1, "IT101", "Nhập môn lập trình", 3, null);
        Course eng101 = new Course(2, "ENG101", "Tiếng Anh 1", 2, null);

        enrollmentDAO = new FakeEnrollmentDAO(new FakeScheduleDAO());
        put(1, an, new ClassSection(1, "IT101-01", it101, hk1, null, 40), "3.0");
        put(2, an, new ClassSection(2, "ENG101-01", eng101, hk1, null, 40), "8.5");
        put(3, an, new ClassSection(3, "IT101-01", it101, hk2, null, 40), "6.0");

        TranscriptService transcriptService = new TranscriptService(enrollmentDAO) {
            @Override
            public Transcript getTranscript(int studentId) {
                if (failTranscript) {
                    throw new BusinessException("Lỗi CSDL khi tải bảng điểm: mất kết nối");
                }
                return super.getTranscript(studentId);
            }
        };
        panel = new TranscriptPanel();
        controller = new TranscriptController(panel, new StudentService(studentDAO), transcriptService);
        dialog = new RecordingDialogHandler();
        controller.setDialogHandler(dialog);
        controller.reloadLookups();
    }

    @Test
    void moTab_chonSanSinhVienDauTien_hienGpaTichLuy_BR12() {
        assertEquals(an.getId(), panel.getSelectedStudent().getId());
        assertTrue(panel.getStudentText().contains("SV2026001"));
        // GPA tích lũy = (2.0×3 + 4.0×2) / 5 = 2.80 → Khá; tích lũy 5 tín chỉ
        assertEquals("GPA tích lũy: 2.80", panel.getCumulativeGpaText());
        assertEquals("Tín chỉ tích lũy: 5", panel.getCreditsText());
        assertEquals("Xếp loại: Khá", panel.getRankText());
        assertTrue(dialog.messages.isEmpty());
    }

    @Test
    void bangDiem_nhomTheoHocKy_coDongTieuDeVaTongKet() {
        TranscriptTableModel model = controller.getModel();
        // HK 2025-2: tiêu đề + 2 học phần + tổng kết; HK 2026-1: tiêu đề + 1 học phần + tổng kết
        assertEquals(7, model.getRowCount());
        assertEquals(TranscriptTableModel.Kind.SEMESTER_HEADER, model.getItemAt(0).kind());
        assertTrue(((String) model.getValueAt(0, TranscriptTableModel.COL_SECTION)).contains("2025-2"));
        // trong học kỳ xếp theo mã lớp
        assertEquals("ENG101-01", model.getValueAt(1, TranscriptTableModel.COL_SECTION));
        assertEquals("Đạt", model.getValueAt(1, TranscriptTableModel.COL_RESULT));
        assertEquals("Trượt", model.getValueAt(2, TranscriptTableModel.COL_RESULT));
        // GPA HK 2025-2 = (0×3 + 4×2) / 5 = 1.60 → Yếu
        assertEquals(TranscriptTableModel.Kind.SEMESTER_SUMMARY, model.getItemAt(3).kind());
        assertEquals("1.60", model.getValueAt(3, TranscriptTableModel.COL_GPA4));
        assertEquals("Yếu", model.getValueAt(3, TranscriptTableModel.COL_RESULT));
        assertEquals(5, model.getValueAt(3, TranscriptTableModel.COL_CREDITS));
        assertEquals("2.00", model.getValueAt(6, TranscriptTableModel.COL_GPA4));
    }

    @Test
    void chonSinhVienChuaCoDiem_gpaDeTrong_BR13() {
        panel.getCboStudent().setSelectedItem(findItem(binh.getId()));

        assertEquals(0, controller.getModel().getRowCount());
        assertEquals("GPA tích lũy: –", panel.getCumulativeGpaText());
        assertEquals("Tín chỉ tích lũy: 0", panel.getCreditsText());
        assertEquals("Xếp loại: –", panel.getRankText());
    }

    @Test
    void lamMoi_giuSinhVienDangChon_vaThayDiemMoi() {
        panel.getCboStudent().setSelectedItem(findItem(binh.getId()));
        Semester hk2 = enrollmentDAO.byId.get(3).getSection().getSemester();
        put(4, binh, new ClassSection(4, "ENG101-02", new Course(2, "ENG101", "Tiếng Anh 1", 2, null),
                hk2, null, 40), "8.0");

        controller.reloadLookups();

        assertEquals(binh.getId(), panel.getSelectedStudent().getId());
        assertEquals("GPA tích lũy: 3.50", panel.getCumulativeGpaText());
    }

    @Test
    void loiTaiBangDiem_baoLoiVaXoaTrang() {
        failTranscript = true;
        controller.refresh();

        assertEquals(0, controller.getModel().getRowCount());
        assertEquals("GPA tích lũy: –", panel.getCumulativeGpaText());
        assertTrue(dialog.lastMessage.contains("SV2026001"));
        dialog.assertNoRuleCodes();
    }

    @Test
    void chuaCoSinhVienNao_deTrong() throws SQLException {
        TranscriptPanel emptyPanel = new TranscriptPanel();
        TranscriptController c = new TranscriptController(emptyPanel, new StudentService(new FakeStudentDAO()),
                new TranscriptService(enrollmentDAO));
        c.setDialogHandler(dialog);
        c.reloadLookups();

        assertNull(emptyPanel.getSelectedStudent());
        assertEquals(0, c.getModel().getRowCount());
        assertTrue(dialog.messages.isEmpty());
    }

    // ---------- Xuất Excel (#17) ----------

    @Test
    void xuatExcel_ghiBangDiemDangHienThi(@TempDir Path dir) throws IOException {
        dialog.saveFile = dir.resolve("an.xlsx");

        controller.onExport();

        assertEquals("BangDiem_SV2026001.xlsx", dialog.lastSuggestedFileName);
        assertEquals(JOptionPane.INFORMATION_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.contains("SV2026001 - Nguyễn Văn An"));
        try (InputStream in = Files.newInputStream(dialog.saveFile);
             Workbook wb = new XSSFWorkbook(in)) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals("Sinh viên: SV2026001 - Nguyễn Văn An", sheet.getRow(1).getCell(0).getStringCellValue());
            boolean foundGpa = false;
            for (Row row : sheet) {
                if (row.getCell(0) != null && "GPA tích lũy".equals(row.getCell(0).getStringCellValue())) {
                    assertEquals("2.80", row.getCell(1).getStringCellValue());
                    foundGpa = true;
                }
            }
            assertTrue(foundGpa);
        }
    }

    @Test
    void xuatExcel_sinhVienChuaDangKy_nhacKhongCoGiDeXuat() {
        panel.getCboStudent().setSelectedItem(findItem(binh.getId()));

        controller.onExport();

        assertEquals(JOptionPane.WARNING_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.contains("chưa đăng ký học phần nào"));
        assertNull(dialog.lastSuggestedFileName);
    }

    @Test
    void xuatExcel_taiBangDiemLoi_khongXuatBangDiemCu() {
        failTranscript = true;
        controller.refresh();
        dialog.messages.clear();

        controller.onExport();

        assertEquals(JOptionPane.WARNING_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.startsWith("Chưa tải được bảng điểm của SV2026001"));
        assertNull(dialog.lastSuggestedFileName);
    }

    private Student findItem(int id) {
        for (int i = 0; i < panel.getCboStudent().getItemCount(); i++) {
            if (panel.getCboStudent().getItemAt(i).getId() == id) {
                return panel.getCboStudent().getItemAt(i);
            }
        }
        throw new AssertionError("Không có sinh viên id " + id);
    }

    /** Lượt đăng ký có điểm tổng kết {@code score} (cả 3 thành phần bằng score). */
    private void put(int id, Student student, ClassSection section, String score) {
        BigDecimal s = new BigDecimal(score);
        BigDecimal total = GpaCalculator.calcTotal(s, s, s);
        enrollmentDAO.byId.put(id, new Enrollment(id, student, section, null, s, s, s,
                total, GpaCalculator.toLetter(total), GpaCalculator.toGpa4(total)));
    }
}
