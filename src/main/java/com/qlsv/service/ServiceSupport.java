package com.qlsv.service;

import com.qlsv.exception.BusinessException;
import com.qlsv.exception.ValidationException;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Function;

/**
 * Hàm dùng chung cho các Service học phần, học kỳ, lớp học phần, buổi học, đăng ký và điểm.
 */
final class ServiceSupport {

    /** Mã lỗi PostgreSQL khi vi phạm ràng buộc UNIQUE. */
    static final String SQLSTATE_UNIQUE_VIOLATION = "23505";

    /** Mã lỗi PostgreSQL khi vi phạm khóa ngoại (vd xóa dòng đang được tham chiếu). */
    static final String SQLSTATE_FOREIGN_KEY_VIOLATION = "23503";

    @FunctionalInterface
    interface ConnectionSupplier {
        Connection get() throws SQLException;
    }

    @FunctionalInterface
    interface SqlTransaction<T> {
        T execute(Connection conn) throws SQLException;
    }

    private ServiceSupport() {
    }

    static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    static boolean isUniqueViolation(SQLException e) {
        return SQLSTATE_UNIQUE_VIOLATION.equals(e.getSQLState());
    }

    static boolean isForeignKeyViolation(SQLException e) {
        return SQLSTATE_FOREIGN_KEY_VIOLATION.equals(e.getSQLState());
    }

    /** Thông báo lỗi của PostgreSQL có tên ràng buộc, dùng để biết UNIQUE nào bị vi phạm. */
    static boolean mentions(SQLException e, String constraintName) {
        return e.getMessage() != null && e.getMessage().contains(constraintName);
    }

    /** Thông báo khi không kết nối được tới CSDL (database tắt, sai cổng, đang khởi động...). */
    static final String CONNECTION_LOST = "không kết nối được tới CSDL. Hãy kiểm tra database đã bật chưa"
            + " (docker compose up -d) và địa chỉ, cổng trong db.properties rồi thử lại";

    static BusinessException databaseError(String action, SQLException e) {
        String detail = isConnectionFailure(e) ? CONNECTION_LOST : e.getMessage();
        return new BusinessException("Lỗi CSDL khi " + action + ": " + detail, e);
    }

    /**
     * Lỗi do mất kết nối chứ không do câu lệnh: SQLState nhóm 08 (connection exception, vd
     * "Connection refused" khi đã {@code docker compose stop db}), hoặc 57P01–57P03 (server đang
     * tắt hay đang khởi động). Driver báo các lỗi này bằng tiếng Anh nên thay bằng câu tiếng Việt.
     */
    static boolean isConnectionFailure(SQLException e) {
        String state = e.getSQLState();
        return state != null && (state.startsWith("08")
                || state.equals("57P01") || state.equals("57P02") || state.equals("57P03"));
    }

    static <T> T runInTransaction(ConnectionSupplier connectionSupplier, String action,
                                  SqlTransaction<T> work,
                                  Function<SQLException, BusinessException> sqlTranslator) {
        try (Connection conn = connectionSupplier.get()) {
            conn.setAutoCommit(false);
            try {
                T result = work.execute(conn);
                conn.commit();
                return result;
            } catch (BusinessException | ValidationException e) {
                rollbackQuietly(conn, e);
                throw e;
            } catch (SQLException e) {
                rollbackQuietly(conn, e);
                throw sqlTranslator != null ? sqlTranslator.apply(e) : databaseError(action, e);
            } catch (RuntimeException e) {
                rollbackQuietly(conn, e);
                throw e;
            } finally {
                restoreAutoCommitQuietly(conn);
            }
        } catch (SQLException e) {
            throw databaseError(action, e);
        }
    }

    static Connection createNoOpConnection() {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAutoCommit" -> true;
                    case "isClosed" -> false;
                    case "equals" -> args != null && args.length == 1 && proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "NoOpConnection";
                    default -> null;
                });
    }

    private static void rollbackQuietly(Connection conn, Throwable primary) {
        try {
            conn.rollback();
        } catch (SQLException e) {
            primary.addSuppressed(e);
        }
    }

    private static void restoreAutoCommitQuietly(Connection conn) {
        try {
            conn.setAutoCommit(true);
        } catch (SQLException ignored) {
        }
    }
}
