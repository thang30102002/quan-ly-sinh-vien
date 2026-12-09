package com.qlsv.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Mở kết nối JDBC tới CSDL qlsv.
 *
 * <p>Mỗi thông số lấy theo thứ tự ưu tiên:
 * <ol>
 *   <li>biến môi trường DB_URL, DB_USER, DB_PASSWORD (service {@code maven} trong Docker truyền sẵn);</li>
 *   <li>file {@code db.properties} đặt cùng thư mục với {@code qlsv.jar} (#75), để đổi cổng hay máy chủ
 *       CSDL mà không phải build lại. Chỉ đọc khi chạy từ file jar; chạy test hoặc
 *       {@code mvn exec:java} thì bỏ qua, tránh test trỏ nhầm sang CSDL thật;</li>
 *   <li>{@code db.properties} trên classpath (đóng gói sẵn trong jar).</li>
 * </ol>
 * Người gọi phải tự đóng {@link Connection}, nên dùng try-with-resources.
 */
public final class DBConnection {

    static final String PROPERTIES_FILE = "db.properties";

    private static Properties properties;

    private DBConnection() {
    }

    public static Connection getConnection() throws SQLException {
        String url = get("DB_URL", "db.url");
        String user = get("DB_USER", "db.user");
        String password = get("DB_PASSWORD", "db.password");
        return DriverManager.getConnection(url, user, password);
    }

    private static String get(String envName, String propertyKey) {
        String value = System.getenv(envName);
        if (value != null && !value.isBlank()) {
            return value.trim();
        }
        value = loadProperties().getProperty(propertyKey);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Thiếu cấu hình kết nối CSDL: đặt biến môi trường "
                    + envName + " hoặc khóa " + propertyKey + " trong " + PROPERTIES_FILE);
        }
        return value.trim();
    }

    private static synchronized Properties loadProperties() {
        if (properties == null) {
            properties = loadProperties(externalPropertiesFile());
        }
        return properties;
    }

    /**
     * Đọc {@code db.properties} trên classpath, rồi đè các khóa có trong {@code externalFile}
     * (nếu file tồn tại). Khóa nào file ngoài không có thì vẫn dùng giá trị trên classpath.
     *
     * @param externalFile file cấu hình cạnh jar, null nếu không có
     */
    static Properties loadProperties(Path externalFile) {
        Properties loaded = new Properties();
        try (InputStream in = DBConnection.class.getClassLoader().getResourceAsStream(PROPERTIES_FILE)) {
            if (in != null) {
                // File lưu UTF-8; load(InputStream) mặc định đọc ISO-8859-1
                loaded.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được file " + PROPERTIES_FILE + " trong classpath", e);
        }
        if (externalFile != null && Files.isRegularFile(externalFile)) {
            try (Reader reader = Files.newBufferedReader(externalFile, StandardCharsets.UTF_8)) {
                loaded.load(reader);
            } catch (IOException e) {
                throw new IllegalStateException("Không đọc được file " + externalFile, e);
            }
        }
        return loaded;
    }

    /**
     * File {@code db.properties} cùng thư mục với file jar đang chạy, hoặc null nếu chương trình
     * không chạy từ file jar (vd chạy test từ {@code target/classes}).
     */
    static Path externalPropertiesFile() {
        try {
            CodeSource source = DBConnection.class.getProtectionDomain().getCodeSource();
            URL location = source == null ? null : source.getLocation();
            if (location == null) {
                return null;
            }
            Path codePath = Path.of(location.toURI());
            if (!Files.isRegularFile(codePath) || !codePath.toString().toLowerCase().endsWith(".jar")) {
                return null;
            }
            Path dir = codePath.toAbsolutePath().getParent();
            return dir == null ? null : dir.resolve(PROPERTIES_FILE);
        } catch (URISyntaxException | IllegalArgumentException | FileSystemNotFoundException
                 | SecurityException e) {
            return null;
        }
    }
}
