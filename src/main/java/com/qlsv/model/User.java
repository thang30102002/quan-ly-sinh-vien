package com.qlsv.model;

/**
 * Tài khoản đăng nhập, ứng với bảng users (UC01).
 * Chỉ giữ chuỗi băm BCrypt của mật khẩu, không bao giờ giữ mật khẩu thô.
 */
public class User {

    private Integer id;
    private String username;      // chữ thường, 3–30 ký tự a-z 0-9 _ .
    private String passwordHash;  // chuỗi băm BCrypt, 60 ký tự
    private Role role;

    public User() {
    }

    /** Dùng khi thêm mới (chưa có id). */
    public User(String username, String passwordHash, Role role) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    /** Dùng khi đọc từ CSDL (đã có id). */
    public User(Integer id, String username, String passwordHash, Role role) {
        this(username, passwordHash, role);
        this.id = id;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    /** Không in chuỗi băm mật khẩu ra log. */
    @Override
    public String toString() {
        return username + " (" + (role != null ? role.getLabel() : "?") + ")";
    }
}
