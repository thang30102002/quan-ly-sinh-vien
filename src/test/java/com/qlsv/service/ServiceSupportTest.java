package com.qlsv.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.dao.UserDAO;
import com.qlsv.exception.BusinessException;
import com.qlsv.model.User;

import java.sql.DriverManager;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;

/**
 * Thông báo lỗi CSDL, nhất là khi mất kết nối (tắt database lúc app đang chạy, #19).
 */
class ServiceSupportTest {

    /** Cổng không có PostgreSQL nào nghe, nên driver trả lỗi "Connection refused" thật. */
    private static final String CLOSED_PORT_URL = "jdbc:postgresql://127.0.0.1:1/qlsv?connectTimeout=3";

    @Test
    void isConnectionFailure_nhanDungNhomSqlState() {
        assertTrue(ServiceSupport.isConnectionFailure(new SQLException("refused", "08001")));
        assertTrue(ServiceSupport.isConnectionFailure(new SQLException("broken", "08006")));
        assertTrue(ServiceSupport.isConnectionFailure(new SQLException("shutdown", "57P01")));
        assertTrue(ServiceSupport.isConnectionFailure(new SQLException("starting up", "57P03")));

        assertFalse(ServiceSupport.isConnectionFailure(new SQLException("duplicate", "23505")));
        assertFalse(ServiceSupport.isConnectionFailure(new SQLException("sai mật khẩu", "28P01")));
        assertFalse(ServiceSupport.isConnectionFailure(new SQLException("không có SQLState")));
    }

    @Test
    void databaseError_matKetNoi_baoTiengVietThayChoLoiCuaDriver() {
        SQLException cause = new SQLException("Connection to localhost:5435 refused.", "08001");

        BusinessException ex = ServiceSupport.databaseError("tải danh sách sinh viên", cause);

        assertEquals("Lỗi CSDL khi tải danh sách sinh viên: " + ServiceSupport.CONNECTION_LOST, ex.getMessage());
        assertFalse(ex.getMessage().contains("refused"));
        assertSame(cause, ex.getCause(), "giữ lỗi gốc để tra cứu");
    }

    @Test
    void databaseError_loiKhac_giuNguyenThongBaoCuaCsdl() {
        BusinessException ex = ServiceSupport.databaseError("xóa học phần",
                new SQLException("violates check constraint", "23514"));

        assertEquals("Lỗi CSDL khi xóa học phần: violates check constraint", ex.getMessage());
    }

    @Test
    void driverThat_ketNoiCongDong_traSqlStateNhom08() {
        SQLException ex = assertThrows(SQLException.class,
                () -> DriverManager.getConnection(CLOSED_PORT_URL, "qlsv", "qlsv"));

        assertTrue(ServiceSupport.isConnectionFailure(ex), "SQLState thực tế: " + ex.getSQLState());
    }

    @Test
    void dangNhap_khiDatabaseTat_baoKhongKetNoiDuoc() {
        UserDAO offlineDao = new UserDAO() {
            @Override
            public void insert(User user) throws SQLException {
                DriverManager.getConnection(CLOSED_PORT_URL, "qlsv", "qlsv").close();
            }

            @Override
            public User findByUsername(String username) throws SQLException {
                DriverManager.getConnection(CLOSED_PORT_URL, "qlsv", "qlsv").close();
                return null;
            }
        };

        BusinessException ex = assertThrows(BusinessException.class,
                () -> new AuthService(offlineDao).login("admin", "admin123"));

        assertEquals("Lỗi CSDL khi đăng nhập: " + ServiceSupport.CONNECTION_LOST, ex.getMessage());
    }
}
