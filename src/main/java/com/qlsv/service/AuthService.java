package com.qlsv.service;

import static com.qlsv.service.ServiceSupport.databaseError;

import com.qlsv.dao.UserDAO;
import com.qlsv.dao.UserDAOImpl;
import com.qlsv.exception.BusinessException;
import com.qlsv.exception.ValidationException;
import com.qlsv.model.User;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Objects;

import org.mindrot.jbcrypt.BCrypt;

/**
 * Đăng nhập (UC01, #18). Mật khẩu chỉ được lưu và so sánh dưới dạng chuỗi băm BCrypt.
 * <p>
 * Chưa phân quyền theo vai trò: tài khoản nào đăng nhập đúng cũng dùng được mọi chức năng.
 */
public class AuthService {

    /** Độ khó BCrypt (2^10 vòng), khoảng 0,1 giây mỗi lần băm trên máy thường. */
    static final int BCRYPT_LOG_ROUNDS = 10;

    static final String USERNAME_REQUIRED = "Vui lòng nhập tên đăng nhập";
    static final String PASSWORD_REQUIRED = "Vui lòng nhập mật khẩu";

    /** Không nói rõ sai tên hay sai mật khẩu, để người ngoài không dò được tên đăng nhập có thật. */
    static final String LOGIN_FAILED = "Tên đăng nhập hoặc mật khẩu không đúng";

    private final UserDAO userDAO;

    public AuthService() {
        this(new UserDAOImpl());
    }

    /** Cho phép truyền DAO khác, ví dụ DAO giả trong test. */
    public AuthService(UserDAO userDAO) {
        this.userDAO = Objects.requireNonNull(userDAO, "userDAO");
    }

    /**
     * Kiểm tra tên đăng nhập và mật khẩu.
     * Tên đăng nhập được bỏ khoảng trắng hai đầu và chuyển chữ thường; mật khẩu giữ nguyên.
     *
     * @return tài khoản vừa đăng nhập
     * @throws ValidationException bỏ trống tên đăng nhập hoặc mật khẩu
     * @throws BusinessException   sai tên đăng nhập hoặc mật khẩu, hoặc lỗi CSDL
     */
    public User login(String username, String password) {
        String normalized = normalizeUsername(username);
        if (normalized.isEmpty()) {
            throw new ValidationException(USERNAME_REQUIRED);
        }
        if (password == null || password.isEmpty()) {
            throw new ValidationException(PASSWORD_REQUIRED);
        }

        User user;
        try {
            user = userDAO.findByUsername(normalized);
        } catch (SQLException e) {
            throw databaseError("đăng nhập", e);
        }

        if (user == null) {
            // Vẫn băm một lần để thời gian trả lời giống khi sai mật khẩu,
            // tránh đoán được tên đăng nhập có tồn tại hay không qua thời gian chờ.
            matches(password, DummyHash.VALUE);
            throw new BusinessException(LOGIN_FAILED);
        }
        if (!matches(password, user.getPasswordHash())) {
            throw new BusinessException(LOGIN_FAILED);
        }
        return user;
    }

    /**
     * Băm mật khẩu để lưu vào users.password_hash (muối ngẫu nhiên, tiền tố {@code $2a$}).
     *
     * @throws ValidationException mật khẩu rỗng
     */
    public static String hashPassword(String password) {
        if (password == null || password.isEmpty()) {
            throw new ValidationException(PASSWORD_REQUIRED);
        }
        return BCrypt.hashpw(password, BCrypt.gensalt(BCRYPT_LOG_ROUNDS));
    }

    /** Chuẩn hóa tên đăng nhập giống lúc lưu: bỏ khoảng trắng hai đầu, chữ thường. */
    static String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    /** So mật khẩu với chuỗi băm; chuỗi băm hỏng hoặc rỗng thì coi như sai mật khẩu. */
    static boolean matches(String password, String passwordHash) {
        if (passwordHash == null || passwordHash.isEmpty()) {
            return false;
        }
        try {
            return BCrypt.checkpw(password, passwordHash);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Chuỗi băm giả, chỉ tạo khi lần đầu có người nhập tên đăng nhập không tồn tại. */
    private static final class DummyHash {
        static final String VALUE = hashPassword("tai-khoan-khong-ton-tai");
    }
}
