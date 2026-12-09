package com.qlsv.model;

/**
 * Vai trò của tài khoản đăng nhập. Tên hằng khớp với CHECK của cột users.role.
 * <p>
 * Hiện mới dùng để hiển thị; phân quyền theo vai trò (#74) chưa làm nên mọi tài khoản
 * đều thao tác như Giáo vụ.
 */
public enum Role {
    ADMIN("Giáo vụ"),
    LECTURER("Giảng viên");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
