package com.qlsv.dao;

import com.qlsv.model.User;

import java.sql.SQLException;

/**
 * Truy cập bảng users. Không băm hay kiểm tra mật khẩu, việc đó thuộc AuthService.
 */
public interface UserDAO {

    /**
     * Thêm tài khoản mới và gán id vừa sinh vào {@code user}.
     * {@code user.getPasswordHash()} phải là chuỗi băm BCrypt; CSDL chặn mật khẩu thô.
     */
    void insert(User user) throws SQLException;

    /** @return tài khoản có tên đăng nhập này (so khớp đúng, đã chuyển chữ thường), hoặc null nếu không có */
    User findByUsername(String username) throws SQLException;
}
