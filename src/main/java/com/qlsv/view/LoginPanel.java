package com.qlsv.view;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

/**
 * Form đăng nhập (UC01). Chỉ dựng giao diện; xử lý nằm ở {@code LoginController}.
 * Tách khỏi {@link LoginFrame} để test Controller không cần mở cửa sổ.
 */
public class LoginPanel extends JPanel {

    private static final int FIELD_COLUMNS = 18;

    private final JTextField txtUsername = new JTextField(FIELD_COLUMNS);
    private final JPasswordField txtPassword = new JPasswordField(FIELD_COLUMNS);
    private final JButton btnLogin = new JButton("Đăng nhập");
    private final JButton btnExit = new JButton("Thoát");

    public LoginPanel() {
        super(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(16, 20, 12, 20));

        JLabel title = new JLabel("Quản lý Sinh viên & Điểm số", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() + 4f));
        add(title, BorderLayout.NORTH);
        add(buildForm(), BorderLayout.CENTER);
        add(buildButtonBar(), BorderLayout.SOUTH);
    }

    private JPanel buildForm() {
        JPanel form = new JPanel(new GridBagLayout());
        UiStyles.addFormRow(form, 0, "Tên đăng nhập", txtUsername);
        UiStyles.addFormRow(form, 1, "Mật khẩu", txtPassword);
        return form;
    }

    private JPanel buildButtonBar() {
        UiStyles.stylePrimary(btnLogin);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(btnLogin);
        buttons.add(btnExit);
        return buttons;
    }

    /** Xóa mật khẩu và đưa con trỏ về ô mật khẩu, dùng sau khi đăng nhập sai. */
    public void clearPassword() {
        txtPassword.setText("");
        txtPassword.requestFocusInWindow();
    }

    public JTextField getTxtUsername() { return txtUsername; }
    public JPasswordField getTxtPassword() { return txtPassword; }
    public JButton getBtnLogin() { return btnLogin; }
    public JButton getBtnExit() { return btnExit; }
}
