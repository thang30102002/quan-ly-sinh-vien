package com.qlsv;

import com.qlsv.controller.LoginController;
import com.qlsv.service.AuthService;
import com.qlsv.view.LoginFrame;
import com.qlsv.view.MainFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Điểm khởi động phần mềm: mở cửa sổ đăng nhập (UC01, #18), đăng nhập đúng thì mở cửa sổ chính.
 * Mọi việc chạy trên luồng giao diện của Swing.
 */
public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            useSystemLookAndFeel();
            showLogin();
        });
    }

    private static void showLogin() {
        LoginFrame loginFrame = new LoginFrame();
        new LoginController(loginFrame.getLoginPanel(), new AuthService(),
                user -> {
                    // Mở cửa sổ chính trước rồi mới đóng cửa sổ đăng nhập, để lúc nào cũng còn
                    // một cửa sổ và Swing không tự tắt phần mềm
                    new MainFrame(user).setVisible(true);
                    loginFrame.dispose();
                },
                loginFrame::dispose);
        loginFrame.setVisible(true);
    }

    /** Dùng giao diện của hệ điều hành; nếu không được thì giữ giao diện mặc định của Swing. */
    private static void useSystemLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            System.err.println("Không đặt được giao diện hệ thống: " + e.getMessage());
        }
    }
}
