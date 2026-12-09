package com.qlsv.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qlsv.exception.BusinessException;
import com.qlsv.exception.ValidationException;
import com.qlsv.model.Role;
import com.qlsv.model.User;
import com.qlsv.testutil.FakeUserDAO;

import java.sql.SQLException;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Test đăng nhập (UC01, #18) với DAO giả, không cần CSDL. */
class AuthServiceTest {

    /** Băm một lần cho cả class vì mỗi lần băm BCrypt mất khoảng 0,1 giây. */
    private static String adminHash;

    private FakeUserDAO dao;
    private AuthService service;

    @BeforeAll
    static void hashOnce() {
        adminHash = AuthService.hashPassword("admin123");
    }

    @BeforeEach
    void setUp() throws SQLException {
        dao = new FakeUserDAO();
        dao.insert(new User("admin", adminHash, Role.ADMIN));
        service = new AuthService(dao);
    }

    @Test
    void hashPassword_khongLuuMatKhauTho_vaMoiLanMotMuoiKhac() {
        String again = AuthService.hashPassword("admin123");

        assertFalse(adminHash.contains("admin123"));
        assertTrue(adminHash.matches("^\\$2a\\$10\\$.{53}$"), adminHash);
        assertNotEquals(adminHash, again);
        assertTrue(AuthService.matches("admin123", again));
    }

    @Test
    void hashPassword_matKhauRong_nemValidationException() {
        assertThrows(ValidationException.class, () -> AuthService.hashPassword(""));
        assertThrows(ValidationException.class, () -> AuthService.hashPassword(null));
    }

    @Test
    void login_dungMatKhau_traVeTaiKhoan() {
        User user = service.login("admin", "admin123");

        assertEquals("admin", user.getUsername());
        assertEquals(Role.ADMIN, user.getRole());
    }

    @Test
    void login_tenCoKhoangTrangVaChuHoa_vanDangNhapDuoc() {
        User user = service.login("  Admin ", "admin123");

        assertEquals("admin", user.getUsername());
        assertEquals("admin", dao.lastLookup);
    }

    @Test
    void login_saiMatKhau_nemBusinessException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.login("admin", "admin12"));
        assertEquals(AuthService.LOGIN_FAILED, ex.getMessage());
    }

    @Test
    void login_matKhauPhanBietHoaThuongVaKhongTuBoKhoangTrang() {
        assertThrows(BusinessException.class, () -> service.login("admin", "ADMIN123"));
        assertThrows(BusinessException.class, () -> service.login("admin", " admin123"));
    }

    @Test
    void login_tenKhongTonTai_baoLoiGiongSaiMatKhau() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.login("khongco", "admin123"));
        assertEquals(AuthService.LOGIN_FAILED, ex.getMessage());
    }

    @Test
    void login_boTrongTenDangNhap_nemValidationException() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.login("   ", "admin123"));
        assertEquals(AuthService.USERNAME_REQUIRED, ex.getMessage());
        assertThrows(ValidationException.class, () -> service.login(null, "admin123"));
        assertNull(dao.lastLookup);
    }

    @Test
    void login_boTrongMatKhau_nemValidationException() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.login("admin", ""));
        assertEquals(AuthService.PASSWORD_REQUIRED, ex.getMessage());
        assertThrows(ValidationException.class, () -> service.login("admin", null));
    }

    @Test
    void login_chuoiBamHong_coiNhuSaiMatKhau() throws SQLException {
        dao.insert(new User("hong", "khong-phai-bcrypt", Role.LECTURER));
        dao.insert(new User("rong", "", Role.LECTURER));

        assertThrows(BusinessException.class, () -> service.login("hong", "khong-phai-bcrypt"));
        assertThrows(BusinessException.class, () -> service.login("rong", "x"));
    }

    @Test
    void login_loiCsdl_nemBusinessExceptionTiengViet() {
        dao.failNext = true;

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.login("admin", "admin123"));
        assertTrue(ex.getMessage().startsWith("Lỗi CSDL khi đăng nhập"), ex.getMessage());
    }
}
