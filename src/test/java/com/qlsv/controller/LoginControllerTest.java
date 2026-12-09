package com.qlsv.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.model.Role;
import com.qlsv.model.User;
import com.qlsv.service.AuthService;
import com.qlsv.testutil.FakeUserDAO;
import com.qlsv.testutil.RecordingDialogHandler;
import com.qlsv.view.LoginPanel;

import java.sql.SQLException;

import javax.swing.JOptionPane;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Test luồng màn hình đăng nhập (UC01, #18): sai thì ở lại, đúng thì mở cửa sổ chính. */
class LoginControllerTest {

    private static String gvHash;

    private LoginPanel panel;
    private RecordingDialogHandler dialog;
    private User loggedIn;
    private boolean exited;

    @BeforeAll
    static void hashOnce() {
        gvHash = AuthService.hashPassword("gv123");
    }

    @BeforeEach
    void setUp() throws SQLException {
        FakeUserDAO dao = new FakeUserDAO();
        dao.insert(new User("giangvien", gvHash, Role.LECTURER));

        panel = new LoginPanel();
        LoginController controller = new LoginController(panel, new AuthService(dao),
                user -> loggedIn = user, () -> exited = true);
        dialog = new RecordingDialogHandler();
        controller.setDialogHandler(dialog);
    }

    private void typeAndLogin(String username, String password) {
        panel.getTxtUsername().setText(username);
        panel.getTxtPassword().setText(password);
        panel.getBtnLogin().doClick();
    }

    @Test
    void dangNhapDung_moCuaSoChinhVoiTaiKhoanVuaDangNhap() {
        typeAndLogin("giangvien", "gv123");

        assertNotNull(loggedIn);
        assertEquals("giangvien", loggedIn.getUsername());
        assertEquals(Role.LECTURER, loggedIn.getRole());
        assertTrue(dialog.messages.isEmpty());
        assertEquals("", new String(panel.getTxtPassword().getPassword()));
    }

    @Test
    void dangNhapSai_baoLoiVaKhongVaoDuoc() {
        typeAndLogin("giangvien", "sai-mat-khau");

        assertNull(loggedIn);
        assertEquals("Tên đăng nhập hoặc mật khẩu không đúng", dialog.lastMessage);
        assertEquals(JOptionPane.ERROR_MESSAGE, dialog.lastMessageType);
        assertEquals("", new String(panel.getTxtPassword().getPassword()));
        assertEquals("giangvien", panel.getTxtUsername().getText());
    }

    @Test
    void sauKhiSaiVanDangNhapLaiDuoc() {
        typeAndLogin("giangvien", "sai");
        typeAndLogin("giangvien", "gv123");

        assertNotNull(loggedIn);
    }

    @Test
    void boTrongTenDangNhap_baoLoiVaGiuMatKhauDaGo() {
        typeAndLogin("", "gv123");

        assertNull(loggedIn);
        assertEquals("Vui lòng nhập tên đăng nhập", dialog.lastMessage);
        assertEquals("gv123", new String(panel.getTxtPassword().getPassword()));
    }

    @Test
    void bamThoat_goiOnExit() {
        panel.getBtnExit().doClick();

        assertTrue(exited);
        assertNull(loggedIn);
    }
}
