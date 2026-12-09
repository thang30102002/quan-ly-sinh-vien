package com.qlsv.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.exception.BusinessException;
import com.qlsv.model.Role;
import com.qlsv.model.User;
import com.qlsv.service.AuthService;
import com.qlsv.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Test UserDAOImpl trên database qlsv_test (#18). */
class UserDAOImplTest {

    private static String hash;

    private final UserDAOImpl dao = new UserDAOImpl();

    @BeforeAll
    static void hashOnce() {
        hash = AuthService.hashPassword("mat-khau-test");
    }

    @BeforeEach
    @AfterEach
    void cleanUp() throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM users")) {
            ps.executeUpdate();
        }
    }

    @Test
    void insert_ganIdMoi_vaFindByUsernameDocLaiDuCacCot() throws SQLException {
        User user = new User("zz_giaovu", hash, Role.ADMIN);
        dao.insert(user);

        assertNotNull(user.getId());
        User saved = dao.findByUsername("zz_giaovu");
        assertNotNull(saved);
        assertEquals(user.getId(), saved.getId());
        assertEquals("zz_giaovu", saved.getUsername());
        assertEquals(hash, saved.getPasswordHash());
        assertEquals(Role.ADMIN, saved.getRole());
    }

    @Test
    void findByUsername_khongCo_traVeNull() throws SQLException {
        assertNull(dao.findByUsername("zz_khongco"));
    }

    @Test
    void dangNhap_chuoiSqlInjection_khongVaoDuoc() throws SQLException {
        // #19: nhập chuỗi SQL vào ô tên đăng nhập không được bỏ qua bước kiểm tra mật khẩu
        dao.insert(new User("zz_giaovu", hash, Role.ADMIN));

        assertNull(dao.findByUsername("zz_giaovu' OR '1'='1"));
        assertNull(dao.findByUsername("zz_giaovu' --"));
        AuthService service = new AuthService(dao);
        assertThrows(BusinessException.class, () -> service.login("zz_giaovu' --", "x"));
        assertThrows(BusinessException.class, () -> service.login("zz_giaovu", "' OR '1'='1"));
        assertEquals("zz_giaovu", service.login("zz_giaovu", "mat-khau-test").getUsername());
    }

    @Test
    void insert_trungTenDangNhap_nemSQLExceptionUnique() throws SQLException {
        dao.insert(new User("zz_trung", hash, Role.ADMIN));

        SQLException ex = assertThrows(SQLException.class,
                () -> dao.insert(new User("zz_trung", hash, Role.LECTURER)));
        assertEquals("23505", ex.getSQLState());
    }

    @Test
    void insert_matKhauTho_biCsdlChan() {
        SQLException ex = assertThrows(SQLException.class,
                () -> dao.insert(new User("zz_tho", "mat-khau-tho", Role.ADMIN)));
        assertTrue(ex.getMessage().contains("chk_users_password_hash"), ex.getMessage());
    }

    @Test
    void insert_tenChuHoa_biCsdlChan() {
        SQLException ex = assertThrows(SQLException.class,
                () -> dao.insert(new User("ZZ_Hoa", hash, Role.ADMIN)));
        assertTrue(ex.getMessage().contains("chk_users_username"), ex.getMessage());
    }
}
