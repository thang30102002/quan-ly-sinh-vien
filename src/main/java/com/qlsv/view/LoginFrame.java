package com.qlsv.view;

import javax.swing.JFrame;

/**
 * Cửa sổ đăng nhập, hiện trước {@link MainFrame} (UC01, #18).
 * Bấm Enter ở ô nào cũng là bấm nút Đăng nhập.
 */
public class LoginFrame extends JFrame {

    private final LoginPanel loginPanel = new LoginPanel();

    public LoginFrame() {
        super("Đăng nhập");
        // Đóng cửa sổ đăng nhập khi chưa mở MainFrame thì không còn cửa sổ nào, phần mềm tự thoát
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setContentPane(loginPanel);
        getRootPane().setDefaultButton(loginPanel.getBtnLogin());
        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }

    public LoginPanel getLoginPanel() {
        return loginPanel;
    }
}
