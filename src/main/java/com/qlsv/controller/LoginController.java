package com.qlsv.controller;

import com.qlsv.exception.BusinessException;
import com.qlsv.exception.ValidationException;
import com.qlsv.model.User;
import com.qlsv.service.AuthService;
import com.qlsv.view.LoginPanel;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Xử lý sự kiện của {@link LoginPanel} (UC01): đăng nhập đúng thì gọi {@code onSuccess}
 * để mở cửa sổ chính, sai thì báo lỗi và ở lại màn hình đăng nhập.
 */
public class LoginController {

    private final LoginPanel view;
    private final AuthService service;
    private final Consumer<User> onSuccess;
    private final Runnable onExit;
    private DialogHandler dialogs = DialogHandler.swing();

    /**
     * @param onSuccess chạy khi đăng nhập đúng, nhận tài khoản vừa đăng nhập
     * @param onExit    chạy khi bấm Thoát
     */
    public LoginController(LoginPanel view, AuthService service, Consumer<User> onSuccess, Runnable onExit) {
        this.view = Objects.requireNonNull(view, "view");
        this.service = Objects.requireNonNull(service, "service");
        this.onSuccess = Objects.requireNonNull(onSuccess, "onSuccess");
        this.onExit = Objects.requireNonNull(onExit, "onExit");
        initEvents();
    }

    public void setDialogHandler(DialogHandler dialogs) {
        this.dialogs = Objects.requireNonNull(dialogs, "dialogs");
    }

    private void initEvents() {
        view.getBtnLogin().addActionListener(e -> onLogin());
        view.getBtnExit().addActionListener(e -> onExit.run());
    }

    public void onLogin() {
        char[] chars = view.getTxtPassword().getPassword();
        User user;
        try {
            user = service.login(view.getTxtUsername().getText(), new String(chars));
        } catch (ValidationException ex) {
            // Bỏ trống ô nào thì người dùng tự nhập thêm, không xóa mật khẩu đã gõ
            dialogs.error(view, ex.getMessage());
            return;
        } catch (BusinessException ex) {
            dialogs.error(view, ex.getMessage());
            view.clearPassword();
            return;
        } finally {
            Arrays.fill(chars, '\0');
        }
        view.clearPassword();
        onSuccess.accept(user);
    }
}
