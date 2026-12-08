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
import com.qlsv.service.ReportService;
import com.qlsv.service.SemesterService;
import com.qlsv.testutil.FakeClassSectionDAO;
import com.qlsv.testutil.FakeEnrollmentDAO;
import com.qlsv.testutil.FakeScheduleDAO;
import com.qlsv.testutil.FakeSemesterDAO;
import com.qlsv.testutil.RecordingDialogHandler;
import com.qlsv.testutil.SeedReportData;
import com.qlsv.view.RankDistributionTableModel;
import com.qlsv.view.ReportPanel;
import com.qlsv.view.SectionStatsTableModel;
import com.qlsv.view.StudentGpaTableModel;
import com.qlsv.view.UiStyles;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JSpinner;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test luồng giao diện tab Báo cáo (#16) với DAO giả, không cần CSDL.
 * HK 2025-2 (đã đóng) là dữ liệu seed.sql ({@link SeedReportData}); HK 2026-1 (đang mở) có
 * IT102-01, IT102-02 với 2 sinh viên chưa có điểm.
 */
class ReportControllerTest {

    private static final Semester HK_2026_1 = new Semester(2, "2026-1", "Học kỳ 1 năm học 2026–2027",
            LocalDate.of(2026, 9, 7), LocalDate.of(2027, 1, 17), true);

    private FakeEnrollmentDAO enrollmentDAO;
    private ReportPanel panel;
    private ReportController controller;
    private RecordingDialogHandler dialog;
    private boolean failSemesters;

    @BeforeEach
    void setUp() {
        FakeSemesterDAO semesterDAO = new FakeSemesterDAO();
        semesterDAO.byId.put(1, SeedReportData.HK_2025_2);
        semesterDAO.byId.put(2, HK_2026_1);

        SeedReportData seed = new SeedReportData();
        enrollmentDAO = new FakeEnrollmentDAO(new FakeScheduleDAO());
        FakeClassSectionDAO sectionDAO = new FakeClassSectionDAO();
        seed.enrollments().forEach(e -> enrollmentDAO.byId.put(e.getId(), e));
        seed.sections().forEach(s -> sectionDAO.byId.put(s.getId(), s));

        Course it102 = new Course(20, "IT102", "Cấu trúc dữ liệu và giải thuật", 3, null);
        ClassSection a = new ClassSection(101, "IT102-01", it102, HK_2026_1, null, 40);
        ClassSection b = new ClassSection(102, "IT102-02", it102, HK_2026_1, null, 40);
        sectionDAO.byId.put(a.getId(), a);
        sectionDAO.byId.put(b.getId(), b);
        enrollmentDAO.byId.put(1001, new Enrollment(1001, student(101, "SV2026001", "CNTT-K26A"), a,
                null, null, null, null, null, null, null));
        enrollmentDAO.byId.put(1002, new Enrollment(1002, student(102, "SV2026002", "CNTT-K26A"), b,
                null, null, null, null, null, null, null));

        panel = new ReportPanel();
        SemesterService semesterService = new SemesterService(semesterDAO) {
            @Override
            public List<Semester> findAll() {
                if (failSemesters) {
                    throw new BusinessException("Lỗi CSDL khi tải danh sách học kỳ: mất kết nối");
                }
                return super.findAll();
            }
        };
        controller = new ReportController(panel, semesterService, new ReportService(enrollmentDAO, sectionDAO));
        dialog = new RecordingDialogHandler();
        controller.setDialogHandler(dialog);
        controller.reloadLookups();
    }

    @Test
    void moTab_chonHocKyGanNhatDaDong_hienDuBonBang() {
        // HK 2026-1 mới hơn nhưng đang mở (chưa có điểm) nên chọn HK 2025-2
        assertEquals("2025-2", panel.getSelectedSemester().getSemesterCode());
        assertEquals(10, controller.getTopModel().getRowCount());
        assertEquals("SV2024001", controller.getTopModel().getValueAt(0, StudentGpaTableModel.COL_STUDENT_CODE));
        assertEquals(6, controller.getRankModel().getRowCount());
        assertEquals(6, controller.getSectionModel().getRowCount());
        assertEquals(1, controller.getWarningModel().getRowCount());
        assertEquals("SV2024009", controller.getWarningModel().getValueAt(0, StudentGpaTableModel.COL_STUDENT_CODE));
        assertEquals("Top 10 theo GPA", panel.getTabTitle(ReportPanel.TAB_TOP));
        assertEquals("Cảnh báo học vụ (1)", panel.getTabTitle(ReportPanel.TAB_WARNINGS));
        assertEquals("10 sinh viên đăng ký · 10 đã có GPA học kỳ", panel.getStatusText());
        // "Tất cả lớp" + 3 lớp sinh hoạt
        assertEquals(4, panel.getCboClass().getItemCount());
        assertTrue(dialog.messages.isEmpty());
    }

    @Test
    void locLopSinhHoat_apDungChoTopXepLoaiCanhBao_khongApDungChoDatTruot() {
        panel.getCboClass().setSelectedItem("CNTT-K24B");

        assertEquals(List.of("SV2024006", "SV2024005", "SV2024007", "SV2024009"), topCodes());
        assertEquals(1, controller.getWarningModel().getRowCount());
        // K24B: Khá 3.00; Yếu 1.29, 1.00, 0.00
        assertEquals(1, controller.getRankModel().getValueAt(2, RankDistributionTableModel.COL_COUNT));
        assertEquals(3, controller.getRankModel().getValueAt(4, RankDistributionTableModel.COL_COUNT));
        assertEquals(6, controller.getSectionModel().getRowCount());
        assertEquals(7, controller.getSectionModel().getValueAt(1, SectionStatsTableModel.COL_ENROLLED));
    }

    @Test
    void doiNVaNguong_bamXem_tinhLai() {
        UiStyles.setSpinnerValue(panel.getSpnTopN(), 3);
        panel.getTxtThreshold().setText("1,5");
        panel.getBtnApply().doClick();

        assertEquals(List.of("SV2024001", "SV2025001", "SV2024006"), topCodes());
        assertEquals("Top 3 theo GPA", panel.getTabTitle(ReportPanel.TAB_TOP));
        // GPA < 1.50: SV2024009 0.00, SV2024007 1.00, SV2024005 1.29
        assertEquals(3, controller.getWarningModel().getRowCount());
        assertEquals("1.50", panel.getTxtThreshold().getText());
        assertTrue(dialog.messages.isEmpty());
    }

    @Test
    void nhapNSai_baoLoi_giuNguyenBang() {
        ((JSpinner.DefaultEditor) panel.getSpnTopN().getEditor()).getTextField().setText("abc");
        panel.getBtnApply().doClick();

        assertTrue(dialog.lastMessage.contains("N"));
        assertEquals(10, controller.getTopModel().getRowCount());
    }

    @Test
    void nhapNguongSai_baoLoi_giuNguyenBang() {
        panel.getTxtThreshold().setText("5");
        panel.getBtnApply().doClick();

        assertTrue(dialog.lastMessage.contains("Ngưỡng cảnh báo"));
        assertEquals(1, controller.getWarningModel().getRowCount());
        assertEquals("Cảnh báo học vụ (1)", panel.getTabTitle(ReportPanel.TAB_WARNINGS));
    }

    @Test
    void hocKyChuaCoDiem_bangTrong_vaGopTheoHocPhan() {
        panel.getCboSemester().setSelectedItem(findSemester(2));

        assertEquals(0, controller.getTopModel().getRowCount());
        assertEquals(0, controller.getWarningModel().getRowCount());
        assertEquals(2, controller.getRankModel().getValueAt(5, RankDistributionTableModel.COL_COUNT));
        assertNull(controller.getRankModel().getValueAt(0, RankDistributionTableModel.COL_PERCENT));
        assertEquals("2 sinh viên đăng ký · 0 đã có GPA học kỳ", panel.getStatusText());
        assertEquals(2, controller.getSectionModel().getRowCount());
        assertNull(controller.getSectionModel().getValueAt(0, SectionStatsTableModel.COL_PASS_RATE));

        panel.getChkByCourse().doClick();

        assertEquals(1, controller.getSectionModel().getRowCount());
        assertEquals("IT102", controller.getSectionModel().getValueAt(0, SectionStatsTableModel.COL_CODE));
        assertEquals(2, controller.getSectionModel().getValueAt(0, SectionStatsTableModel.COL_SECTIONS));
        assertEquals(2, controller.getSectionModel().getValueAt(0, SectionStatsTableModel.COL_ENROLLED));
    }

    @Test
    void doiHocKy_lopSinhHoatKhongConThiVeTatCa() {
        panel.getCboClass().setSelectedItem("CNTT-K24A");
        panel.getCboSemester().setSelectedItem(findSemester(2));

        assertNull(panel.getSelectedClassName());
        assertEquals(2, panel.getCboClass().getItemCount());
    }

    @Test
    void lamMoi_giuHocKyVaLopDangChon_vaLayDiemMoi() {
        panel.getCboClass().setSelectedItem("CNTT-K25A");
        enrollmentDAO.byId.remove(19); // SV2025001 ENG101-01 8.7 → GPA chỉ còn MATH101 7.6 (B, 3.0)

        panel.getBtnRefresh().doClick();

        assertEquals("2025-2", panel.getSelectedSemester().getSemesterCode());
        assertEquals("CNTT-K25A", panel.getSelectedClassName());
        assertEquals("3.00", controller.getTopModel().getValueAt(0, StudentGpaTableModel.COL_GPA).toString());
    }

    @Test
    void loiTaiDuLieu_baoLoiVaXoaTrang() {
        enrollmentDAO.failOnFindBySemester = new SQLException("connection refused");

        controller.reloadLookups();

        assertEquals(0, controller.getTopModel().getRowCount());
        assertEquals(0, controller.getRankModel().getRowCount());
        assertEquals(0, controller.getSectionModel().getRowCount());
        assertEquals(0, controller.getWarningModel().getRowCount());
        assertEquals(1, panel.getCboClass().getItemCount());
        assertEquals("Chưa tải được dữ liệu", panel.getStatusText());
        // tên tab không còn giữ số sinh viên bị cảnh báo của lần tải trước
        assertEquals("Cảnh báo học vụ (0)", panel.getTabTitle(ReportPanel.TAB_WARNINGS));
        assertTrue(dialog.lastMessage.contains("2025-2"));
        dialog.assertNoRuleCodes();
    }

    @Test
    void loiTaiDanhSachHocKy_xoaHocKyLopVaBang() {
        failSemesters = true;

        controller.reloadLookups();

        assertEquals(0, panel.getCboSemester().getItemCount());
        assertNull(panel.getSelectedClassName());
        assertEquals(0, controller.getTopModel().getRowCount());
        assertEquals(0, controller.getSectionModel().getRowCount());
        assertEquals("Cảnh báo học vụ (0)", panel.getTabTitle(ReportPanel.TAB_WARNINGS));
        assertEquals("Chưa tải được dữ liệu", panel.getStatusText());
        assertTrue(dialog.lastMessage.contains("học kỳ"));
    }

    // ------------------------------------------------------------------ ô N, ô ngưỡng đang sai

    @Test
    void nSai_roiDoiHocKy_bangTheoHocKyMoi_oNTroVeGiaTriCu() {
        ((JSpinner.DefaultEditor) panel.getSpnTopN().getEditor()).getTextField().setText("abc");

        panel.getCboSemester().setSelectedItem(findSemester(2));

        // bảng là của HK 2026-1 (chưa ai có điểm), không còn Top 10 của HK 2025-2
        assertEquals(0, controller.getTopModel().getRowCount());
        assertEquals("2 sinh viên đăng ký · 0 đã có GPA học kỳ", panel.getStatusText());
        assertEquals("10", nText());
        assertTrue(dialog.messages.isEmpty());
    }

    @Test
    void nguongSai_roiDoiLop_bangTheoLopMoi_oNguongTroVeGiaTriCu() {
        panel.getTxtThreshold().setText("abc");

        panel.getCboClass().setSelectedItem("CNTT-K24B");

        assertEquals(List.of("SV2024006", "SV2024005", "SV2024007", "SV2024009"), topCodes());
        assertEquals("1.00", panel.getTxtThreshold().getText());
        assertTrue(dialog.messages.isEmpty());
    }

    @Test
    void nguongSai_roiTickGop_bangGopTheoHocPhan() {
        panel.getCboSemester().setSelectedItem(findSemester(2));
        panel.getTxtThreshold().setText("9");

        panel.getChkByCourse().doClick();

        assertEquals(1, controller.getSectionModel().getRowCount());
        assertEquals("IT102", controller.getSectionModel().getValueAt(0, SectionStatsTableModel.COL_CODE));
    }

    @Test
    void nguongHopLeChuaEnter_roiDoiLop_dungNguongMoi() {
        panel.getTxtThreshold().setText("1,5");

        panel.getCboClass().setSelectedItem("CNTT-K24B");

        // K24B có GPA < 1.50: SV2024009 0.00, SV2024007 1.00, SV2024005 1.29
        assertEquals(3, controller.getWarningModel().getRowCount());
        assertEquals("1.50", panel.getTxtThreshold().getText());
    }

    @Test
    void bamXem_nDungNhungNguongSai_vanBaoLoiNguong_khongGhiDeO() {
        // gõ N = 5 chưa Enter: lúc bấm Xem, readInt commit giá trị và spinner phát sự kiện đổi giá trị
        ((JSpinner.DefaultEditor) panel.getSpnTopN().getEditor()).getTextField().setText("5");
        panel.getTxtThreshold().setText("abc");

        panel.getBtnApply().doClick();

        assertTrue(dialog.lastMessage.contains("Ngưỡng cảnh báo"));
        assertEquals("abc", panel.getTxtThreshold().getText());
        assertEquals(10, controller.getTopModel().getRowCount());
        assertEquals(1, dialog.messages.size());
    }

    @Test
    void doiNBangMuiTen_tinhLaiNgayKhongCanBamXem() {
        panel.getSpnTopN().setValue(3);

        assertEquals(List.of("SV2024001", "SV2025001", "SV2024006"), topCodes());
        assertEquals("Top 3 theo GPA", panel.getTabTitle(ReportPanel.TAB_TOP));
        assertTrue(dialog.messages.isEmpty());
    }

    @Test
    void chuaCoHocKyNao_deTrong() {
        ReportPanel emptyPanel = new ReportPanel();
        ReportController c = new ReportController(emptyPanel, new SemesterService(new FakeSemesterDAO()),
                new ReportService(enrollmentDAO, new FakeClassSectionDAO()));
        c.setDialogHandler(dialog);
        c.reloadLookups();

        assertNull(emptyPanel.getSelectedSemester());
        assertEquals(0, c.getTopModel().getRowCount());
        assertEquals("Chưa có học kỳ", emptyPanel.getStatusText());
        assertTrue(dialog.messages.isEmpty());
    }

    @Test
    void hocKyMacDinh_khongCoHocKyDaDongThiLayHocKyDaBatDau() {
        LocalDate today = LocalDate.of(2026, 12, 8);
        assertEquals(2, ReportController.defaultSemesterId(List.of(HK_2026_1), today));
        assertEquals(1, ReportController.defaultSemesterId(List.of(HK_2026_1, SeedReportData.HK_2025_2), today));
        assertNull(ReportController.defaultSemesterId(List.of(), today));
    }

    /** Học kỳ 2027-1 tạo sẵn, chưa mở đăng ký, chưa bắt đầu: không chọn sẵn vì chưa có điểm. */
    @Test
    void hocKyMacDinh_boQuaHocKyChuaBatDau() {
        LocalDate today = LocalDate.of(2026, 12, 8);
        Semester future = new Semester(3, "2027-1", "Học kỳ 1 năm học 2027–2028",
                LocalDate.of(2027, 2, 1), LocalDate.of(2027, 6, 1), false);

        assertEquals(1, ReportController.defaultSemesterId(
                List.of(future, HK_2026_1, SeedReportData.HK_2025_2), today));
        // chỉ có học kỳ chưa bắt đầu và học kỳ đang mở → học kỳ đang mở (đã bắt đầu)
        assertEquals(2, ReportController.defaultSemesterId(List.of(future, HK_2026_1), today));
        // chỉ có học kỳ chưa bắt đầu → học kỳ đầu danh sách
        assertEquals(3, ReportController.defaultSemesterId(List.of(future), today));
    }

    private String nText() {
        return ((JSpinner.DefaultEditor) panel.getSpnTopN().getEditor()).getTextField().getText();
    }

    private List<String> topCodes() {
        List<String> codes = new ArrayList<>();
        for (int row = 0; row < controller.getTopModel().getRowCount(); row++) {
            codes.add((String) controller.getTopModel().getValueAt(row, StudentGpaTableModel.COL_STUDENT_CODE));
        }
        return codes;
    }

    private Semester findSemester(int id) {
        for (int i = 0; i < panel.getCboSemester().getItemCount(); i++) {
            if (panel.getCboSemester().getItemAt(i).getId() == id) {
                return panel.getCboSemester().getItemAt(i);
            }
        }
        throw new AssertionError("Không có học kỳ id " + id);
    }

    private static Student student(int id, String code, String className) {
        return new Student(id, code, "Sinh viên " + code, LocalDate.of(2007, 1, 1), Gender.FEMALE,
                null, null, className, 2026, StudentStatus.STUDYING);
    }
}
