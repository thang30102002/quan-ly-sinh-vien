package com.qlsv.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.exception.BusinessException;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Gender;
import com.qlsv.model.Schedule;
import com.qlsv.model.Semester;
import com.qlsv.model.Student;
import com.qlsv.model.StudentStatus;
import com.qlsv.service.ClassSectionService;
import com.qlsv.service.EnrollmentService;
import com.qlsv.service.ScheduleService;
import com.qlsv.service.SemesterService;
import com.qlsv.service.StudentService;
import com.qlsv.testutil.FakeClassSectionDAO;
import com.qlsv.testutil.FakeEnrollmentDAO;
import com.qlsv.testutil.FakeScheduleDAO;
import com.qlsv.testutil.FakeSemesterDAO;
import com.qlsv.testutil.FakeStudentDAO;
import com.qlsv.testutil.RecordingDialogHandler;
import com.qlsv.view.EnrollmentPanel;
import com.qlsv.view.EnrollmentRow;
import com.qlsv.view.EnrollmentSectionTableModel;
import com.qlsv.view.TimetableTableModel;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import javax.swing.JOptionPane;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test luồng giao diện đăng ký học phần (#12) với DAO giả, không cần CSDL.
 * Các lớp của học kỳ mở 2026-1 (dùng lại các ca ở mục 5.4 của docs/yeu-cau.md):
 * <ul>
 *   <li>IT101-01 (3 TC) Thứ 2 tiết 1–3, phòng A101</li>
 *   <li>IT102-01 (3 TC) Thứ 2 tiết 3–5: trùng lịch với IT101-01</li>
 *   <li>IT103-01 (3 TC) Thứ 2 tiết 4–6: chỉ kề IT101-01, không trùng</li>
 *   <li>IT104-01 (3 TC) Thứ 3 tiết 1–3</li>
 *   <li>ENG101-01 (3 TC) Thứ 5 tiết 1–3</li>
 *   <li>MATH101-01 (4 TC) Thứ 6 tiết 1–3</li>
 *   <li>PE101-01 (1 TC) Thứ 7 tiết 1–2, sĩ số 1, đã có sinh viên khác: lớp đầy</li>
 * </ul>
 * Học kỳ 2025-2 đã đóng, có lớp IT101-02.
 */
class EnrollmentControllerTest {

    private FakeStudentDAO studentDAO;
    private FakeScheduleDAO scheduleDAO;
    private FakeEnrollmentDAO enrollmentDAO;
    private SemesterService semesterService;
    private FailingSectionService sectionService;
    private EnrollmentService enrollmentService;
    private ClassSection closedSection;
    private EnrollmentPanel panel;
    private EnrollmentController controller;
    private RecordingDialogHandler dialog;

    /** Cho phép giả lập mất kết nối CSDL khi tải danh sách lớp. */
    private static final class FailingSectionService extends ClassSectionService {
        boolean fail;

        FailingSectionService(FakeClassSectionDAO dao) {
            super(dao);
        }

        @Override
        public List<ClassSection> findBySemester(int semesterId) {
            if (fail) {
                throw new BusinessException("Lỗi CSDL khi tải danh sách lớp");
            }
            return super.findBySemester(semesterId);
        }
    }

    @BeforeEach
    void setUp() throws SQLException {
        semesterService = new SemesterService(new FakeSemesterDAO());
        Semester closed = new Semester("2025-2", "HK2 2025-2026", LocalDate.of(2026, 2, 1),
                LocalDate.of(2026, 6, 30), false);
        semesterService.add(closed);
        Semester open = new Semester("2026-1", "HK1 2026-2027", LocalDate.of(2026, 9, 7),
                LocalDate.of(2027, 1, 15), true);
        semesterService.add(open);

        studentDAO = new FakeStudentDAO();
        Student an = student("SV2026001", "Nguyễn Văn An", StudentStatus.STUDYING);
        Student binh = student("SV2026002", "Trần Thị Bình", StudentStatus.STUDYING);
        student("SV2026003", "Lê Văn Cường", StudentStatus.RESERVED);

        FakeClassSectionDAO sectionDAO = new FakeClassSectionDAO();
        scheduleDAO = new FakeScheduleDAO();
        section(sectionDAO, "IT101-01", course(1, "IT101", 3), open, 40, 2, 1, 3, "A101");
        section(sectionDAO, "IT102-01", course(2, "IT102", 3), open, 40, 2, 3, 5, "A102");
        section(sectionDAO, "IT103-01", course(3, "IT103", 3), open, 40, 2, 4, 6, "A103");
        section(sectionDAO, "IT104-01", course(4, "IT104", 3), open, 40, 3, 1, 3, "A104");
        section(sectionDAO, "ENG101-01", course(5, "ENG101", 3), open, 40, 5, 1, 3, null);
        section(sectionDAO, "MATH101-01", course(6, "MATH101", 4), open, 40, 6, 1, 3, null);
        ClassSection full = section(sectionDAO, "PE101-01", course(7, "PE101", 1), open, 1, 7, 1, 2, "SAN");
        closedSection = section(sectionDAO, "IT101-02", course(1, "IT101", 3), closed, 40, 2, 1, 3, "B101");

        enrollmentDAO = new FakeEnrollmentDAO(scheduleDAO);
        enrollmentService = new EnrollmentService(studentDAO, sectionDAO, scheduleDAO, enrollmentDAO);
        enrollmentService.register(binh.getId(), full.getId());
        // lượt đăng ký cũ của An ở học kỳ đã đóng (ghi thẳng vào DAO vì Service chặn BR-26)
        enrollmentDAO.register(new Enrollment(an, closedSection));

        sectionService = new FailingSectionService(sectionDAO);
        panel = new EnrollmentPanel();
        controller = newController(semesterService);
        controller.reloadLookups();
    }

    private EnrollmentController newController(SemesterService semesters) {
        EnrollmentController c = new EnrollmentController(panel, semesters, new StudentService(studentDAO),
                sectionService, new ScheduleService(scheduleDAO), enrollmentService);
        dialog = new RecordingDialogHandler();
        c.setDialogHandler(dialog);
        return c;
    }

    @AfterEach
    void khongHienMaBR() {
        dialog.assertNoRuleCodes();
    }

    // ---------------------------------------------------------------- chọn học kỳ, sinh viên (#54)

    @Test
    void reloadLookups_chonSanHocKyDangMo_vaLietKeMoiLopKhiChuaChonSinhVien() {
        assertEquals("2026-1", panel.getSelectedSemester().getSemesterCode());
        assertEquals(7, controller.getAvailableModel().getRowCount());
        assertEquals(0, controller.getRegisteredModel().getRowCount());
        assertEquals("Tín chỉ: – / 12", panel.getCreditsText());
        assertTrue(panel.getStatusText().contains("đang mở đăng ký"));
        assertTrue(panel.getBtnRegister().isEnabled());
    }

    @Test
    void bangLop_hienLichHocVaSiSo() {
        EnrollmentRow it101 = availableRow("IT101-01");
        assertEquals("Thứ 2 (1–3)", it101.scheduleText());
        assertEquals("0/40", it101.seatText());
        assertEquals("1/1", availableRow("PE101-01").seatText());
    }

    @Test
    void refresh_dungTruyVanGopChoCaHocKy_khongTruyVanTungLop() {
        scheduleDAO.findBySectionCalls = 0;
        findStudent("SV2026001");

        controller.refresh();

        assertEquals(0, scheduleDAO.findBySectionCalls);
        assertEquals("Thứ 2 (1–3)", availableRow("IT101-01").scheduleText());
    }

    @Test
    void cotSiSo_sapXepTheoSo_khongTheoChu() {
        EnrollmentSectionTableModel model = controller.getAvailableModel();
        assertEquals(EnrollmentRow.Seats.class, model.getColumnClass(EnrollmentSectionTableModel.COL_SEATS));
        assertTrue(new EnrollmentRow.Seats(10, 40).compareTo(new EnrollmentRow.Seats(2, 40)) > 0);
        assertEquals("10/40", new EnrollmentRow.Seats(10, 40).toString());
    }

    @Test
    void timSinhVien_maChuThuongCoKhoangTrang_vanTimThay() {
        findStudent("  sv2026001 ");

        assertEquals("SV2026001", controller.getCurrentStudent().getStudentCode());
        assertEquals("SV2026001", panel.getTxtStudentCode().getText());
        assertTrue(panel.getStudentText().contains("Nguyễn Văn An"));
        assertEquals("Tín chỉ: 0 / 12 (còn 12)", panel.getCreditsText());
        assertTrue(dialog.messages.isEmpty());
    }

    @Test
    void timSinhVien_khongCo_baoLoi() {
        findStudent("SV2099999");

        assertNull(controller.getCurrentStudent());
        assertEquals(JOptionPane.ERROR_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.contains("Không tìm thấy sinh viên có mã SV2099999"));
    }

    @Test
    void timSinhVien_deTrong_nhacNhapMa() {
        findStudent("   ");

        assertEquals(JOptionPane.WARNING_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.contains("nhập mã sinh viên"));
    }

    @Test
    void doiHocKy_taiLaiLopCuaHocKyDo() {
        selectSemester("2025-2");

        assertEquals(1, controller.getAvailableModel().getRowCount());
        assertEquals("IT101-02", controller.getAvailableModel().getItemAt(0).section().getSectionCode());
        assertTrue(panel.getStatusText().contains("không mở đăng ký"));
    }

    // ---------------------------------------------------------------- không thao tác nhầm sinh viên

    /** Tái hiện comment review PR #97: tìm SV A, tìm mã không tồn tại, rồi bấm Đăng ký. */
    @Test
    void timKhongThaySauKhiDaChonSinhVien_boChonSinhVienCu_khongDangKyNham() {
        findStudent("SV2026001");
        findStudent("SV9999999");

        assertNull(controller.getCurrentStudent());
        assertTrue(panel.getStudentText().contains("chưa chọn"));
        assertEquals("Tín chỉ: – / 12", panel.getCreditsText());

        register("IT101-01");

        assertEquals(JOptionPane.WARNING_MESSAGE, dialog.lastMessageType);
        assertEquals(0, enrollmentsInOpenSemester("SV2026001"));
    }

    @Test
    void timDeTrongSauKhiDaChonSinhVien_boChonSinhVienCu() {
        findStudent("SV2026001");
        findStudent("");

        assertNull(controller.getCurrentStudent());
    }

    @Test
    void goMaKhacMaChuaBamTim_tuChoiDangKy() {
        findStudent("SV2026001");
        panel.getTxtStudentCode().setText("SV2026002");

        register("IT101-01");

        assertEquals(JOptionPane.WARNING_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.contains("khác sinh viên đang chọn"));
        assertEquals(0, enrollmentsInOpenSemester("SV2026001"));
        // SV2026002 có sẵn lớp PE101-01 từ setUp; lớp IT101-01 vẫn chưa ai đăng ký
        assertEquals(0, enrollmentDAO.countBySection(availableRow("IT101-01").section().getId()));
    }

    @Test
    void goMaKhacMaChuaBamTim_tuChoiHuy() {
        findStudent("SV2026001");
        register("IT101-01");
        panel.getTxtStudentCode().setText("");

        cancel("IT101-01");

        assertEquals(JOptionPane.WARNING_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.contains("khác sinh viên đang chọn"));
        assertEquals(1, enrollmentsInOpenSemester("SV2026001"));
    }

    // ---------------------------------------------------------------- đăng ký, hủy (#55)

    @Test
    void dangKy_hopLe_chuyenSangBangDaDangKy_capNhatTinChiVaThoiKhoaBieu() {
        findStudent("SV2026001");

        register("IT101-01");

        assertEquals(JOptionPane.INFORMATION_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.contains("Đã đăng ký lớp IT101-01"));
        assertEquals(6, controller.getAvailableModel().getRowCount());
        assertEquals(1, controller.getRegisteredModel().getRowCount());
        EnrollmentRow registered = controller.getRegisteredModel().getItemAt(0);
        assertEquals("IT101-01", registered.section().getSectionCode());
        assertEquals("1/40", registered.seatText());
        assertEquals("Tín chỉ: 3 / 12 (còn 9)", panel.getCreditsText());

        TimetableTableModel tkb = controller.getTimetableModel();
        for (int period = 1; period <= 3; period++) {
            assertEquals("IT101-01 (A101)", tkb.cellAt(period, 2));
        }
        assertEquals("", tkb.cellAt(4, 2));
        assertEquals("", tkb.cellAt(1, 3));
    }

    @Test
    void dangKy_chuaChonSinhVien_nhacChonSinhVien() {
        register("IT101-01");

        assertEquals(JOptionPane.WARNING_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.contains("chọn sinh viên"));
        assertEquals(0, enrollmentDAO.countBySection(availableRow("IT101-01").section().getId()));
    }

    @Test
    void dangKy_chuaChonLop_nhacChonLop() {
        findStudent("SV2026001");

        controller.onRegister();

        assertEquals(JOptionPane.WARNING_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.contains("Lớp có thể đăng ký"));
    }

    @Test
    void huy_xacNhanCo_traLopVeBangCoTheDangKy() {
        findStudent("SV2026001");
        register("IT101-01");

        cancel("IT101-01");

        assertEquals(JOptionPane.INFORMATION_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.contains("Đã hủy đăng ký lớp IT101-01"));
        assertEquals(0, controller.getRegisteredModel().getRowCount());
        assertEquals(7, controller.getAvailableModel().getRowCount());
        assertEquals("Tín chỉ: 0 / 12 (còn 12)", panel.getCreditsText());
        assertEquals("", controller.getTimetableModel().cellAt(1, 2));
    }

    @Test
    void huy_xacNhanKhong_giuNguyenDangKy() {
        findStudent("SV2026001");
        register("IT101-01");
        dialog.confirmResponse = JOptionPane.NO_OPTION;

        cancel("IT101-01");

        assertEquals(EnrollmentController.TITLE_CONFIRM_CANCEL, dialog.lastTitle);
        assertEquals(1, controller.getRegisteredModel().getRowCount());
        assertEquals(1, enrollmentsInOpenSemester("SV2026001"));
    }

    @Test
    void huy_chuaChonLop_nhacChonLop() {
        findStudent("SV2026001");

        controller.onCancel();

        assertEquals(JOptionPane.WARNING_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.contains("Lớp đã đăng ký"));
    }

    // ---------------------------------------------------------------- vi phạm quy tắc (#56)

    @Test
    void dangKy_trungLich_baoLoiBR22() {
        findStudent("SV2026001");
        register("IT101-01");

        register("IT102-01");

        assertError("Trùng lịch với lớp IT101-01");
        assertEquals(1, controller.getRegisteredModel().getRowCount());
    }

    @Test
    void dangKy_lichKeNhau_hopLeBR22() {
        findStudent("SV2026001");
        register("IT101-01");

        register("IT103-01");

        assertEquals(2, controller.getRegisteredModel().getRowCount());
        assertEquals("IT103-01 (A103)", controller.getTimetableModel().cellAt(4, 2));
    }

    @Test
    void dangKy_dung12TinChi_hopLeBR04() {
        findStudent("SV2026001");
        register("IT101-01");
        register("IT103-01");
        register("IT104-01");

        register("ENG101-01");

        assertEquals(4, controller.getRegisteredModel().getRowCount());
        assertEquals("Tín chỉ: 12 / 12 (còn 0)", panel.getCreditsText());
    }

    @Test
    void dangKy_vuot12TinChi_baoLoiBR04() {
        findStudent("SV2026001");
        register("IT101-01");
        register("IT103-01");
        register("IT104-01");

        register("MATH101-01");

        assertError("Vượt quá 12 tín chỉ");
        assertTrue(dialog.lastMessage.contains("hiện có 9, thêm 4"));
        assertEquals("Tín chỉ: 9 / 12 (còn 3)", panel.getCreditsText());
    }

    @Test
    void dangKy_lopDay_baoLoiBR25() {
        findStudent("SV2026001");

        register("PE101-01");

        assertError("đã đủ sĩ số (1/1)");
        assertEquals(0, controller.getRegisteredModel().getRowCount());
    }

    @Test
    void hocKyDong_tatNutDangKyVaHuyBR26() {
        findStudent("SV2026001");

        selectSemester("2025-2");

        assertFalse(panel.getBtnRegister().isEnabled());
        assertFalse(panel.getBtnCancel().isEnabled());
        selectSemester("2026-1");
        assertTrue(panel.getBtnRegister().isEnabled());
        assertTrue(panel.getBtnCancel().isEnabled());
    }

    @Test
    void dangKy_hocKyDong_baoLoiBR26() {
        findStudent("SV2026002");
        selectSemester("2025-2");

        register("IT101-02");

        assertError("không mở đăng ký");
        assertEquals(0, controller.getRegisteredModel().getRowCount());
    }

    @Test
    void huy_hocKyDong_baoLoiNgayKhongHoiXacNhanBR26() {
        findStudent("SV2026001");
        selectSemester("2025-2");

        cancel("IT101-02");

        assertError("học kỳ đang mở");
        assertNotEquals(EnrollmentController.TITLE_CONFIRM_CANCEL, dialog.lastTitle);
        assertEquals(1, dialog.messages.size());
        assertEquals(1, controller.getRegisteredModel().getRowCount());
    }

    @Test
    void dangKy_sinhVienKhongDangHoc_baoLoiBR07() {
        findStudent("SV2026003");

        register("IT101-01");

        assertError("Chỉ sinh viên đang học");
    }

    @Test
    void huy_daCoDiem_baoLoiNgayKhongHoiXacNhanBR15() {
        findStudent("SV2026001");
        register("IT101-01");
        enrollmentDAO.byId.values().stream()
                .filter(e -> e.getSection().getSectionCode().equals("IT101-01"))
                .forEach(e -> e.setAttendance(new BigDecimal("8.0")));
        controller.refresh();
        dialog.messages.clear();

        cancel("IT101-01");

        assertError("đã có điểm");
        assertEquals(1, dialog.messages.size());
        assertEquals(1, controller.getRegisteredModel().getRowCount());
    }

    // ---------------------------------------------------------------- lỗi tải dữ liệu

    @Test
    void taiLopLoi_xoaBang_tinChiKhongHienSo0_vaTatNut() {
        findStudent("SV2026001");
        register("IT101-01");
        dialog.messages.clear();
        sectionService.fail = true;

        controller.refresh();

        assertEquals(1, dialog.messages.size());
        assertTrue(dialog.lastMessage.contains("Không tải được dữ liệu đăng ký"));
        assertEquals(0, controller.getRegisteredModel().getRowCount());
        assertEquals("Tín chỉ: – / 12", panel.getCreditsText());
        assertTrue(panel.getStatusText().contains("Không tải được"));
        assertFalse(panel.getBtnRegister().isEnabled());
    }

    @Test
    void taiHocKyLoi_chiHienMotHopLoi() {
        SemesterService failing = new SemesterService(new FakeSemesterDAO()) {
            @Override
            public List<Semester> findAll() {
                throw new BusinessException("Lỗi CSDL khi tải học kỳ");
            }
        };
        panel = new EnrollmentPanel();
        controller = newController(failing);

        controller.reloadLookups();

        assertEquals(1, dialog.messages.size());
        assertTrue(dialog.lastMessage.contains("Không tải được danh sách học kỳ"));
    }

    // ---------------------------------------------------------------- tiện ích

    private void assertError(String expected) {
        assertEquals(JOptionPane.ERROR_MESSAGE, dialog.lastMessageType);
        assertTrue(dialog.lastMessage.contains(expected), "Thông báo: " + dialog.lastMessage);
    }

    private long enrollmentsInOpenSemester(String studentCode) {
        return enrollmentDAO.byId.values().stream()
                .filter(e -> e.getStudent().getStudentCode().equals(studentCode)
                        && e.getSection().getSemester().isOpen())
                .count();
    }

    private void findStudent(String code) {
        panel.getTxtStudentCode().setText(code);
        controller.onFindStudent();
    }

    private void register(String sectionCode) {
        assertTrue(controller.getAvailableModel().selectFirst(panel.getTblAvailable(),
                r -> r.section().getSectionCode().equals(sectionCode)), "Không thấy lớp " + sectionCode);
        controller.onRegister();
    }

    private void cancel(String sectionCode) {
        assertTrue(controller.getRegisteredModel().selectFirst(panel.getTblRegistered(),
                r -> r.section().getSectionCode().equals(sectionCode)), "Chưa đăng ký lớp " + sectionCode);
        controller.onCancel();
    }

    private EnrollmentRow availableRow(String sectionCode) {
        List<EnrollmentRow> rows = controller.getAvailableModel().getItems();
        return rows.stream().filter(r -> r.section().getSectionCode().equals(sectionCode))
                .findFirst().orElseThrow();
    }

    private void selectSemester(String code) {
        for (int i = 0; i < panel.getCboSemester().getItemCount(); i++) {
            if (panel.getCboSemester().getItemAt(i).getSemesterCode().equals(code)) {
                panel.getCboSemester().setSelectedIndex(i);
                return;
            }
        }
        throw new AssertionError("Không có học kỳ " + code);
    }

    private Student student(String code, String name, StudentStatus status) throws SQLException {
        Student s = new Student(code, name, LocalDate.of(2006, 1, 1), Gender.MALE,
                null, null, "CNTT-K24A", 2024, status);
        studentDAO.insert(s);
        return s;
    }

    private static Course course(int id, String code, int credits) {
        return new Course(id, code, "Học phần " + code, credits, null);
    }

    private ClassSection section(FakeClassSectionDAO sectionDAO, String code, Course course,
                                 Semester semester, int max, int day, int start, int end,
                                 String room) throws SQLException {
        ClassSection s = new ClassSection(code, course, semester, "GV A", max);
        sectionDAO.insert(s);
        scheduleDAO.insert(new Schedule(s, day, start, end, room));
        return s;
    }
}
