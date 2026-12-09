package com.qlsv.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DBConnectionTest {

    @Test
    void getConnection_ketNoiDuocToiDatabaseQlsv() throws Exception {
        try (Connection conn = DBConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT current_database(), 1")) {
            assertTrue(conn.isValid(5));
            assertTrue(rs.next());
            assertTrue(rs.getString(1).startsWith("qlsv"));
            assertEquals(1, rs.getInt(2));
        }
    }

    @Test
    void loadProperties_khongCoFileNgoai_dungFileTrongClasspath() {
        Properties props = DBConnection.loadProperties(null);

        assertEquals("jdbc:postgresql://localhost:5435/qlsv_test", props.getProperty("db.url"));
        assertEquals("qlsv", props.getProperty("db.user"));
    }

    @Test
    void loadProperties_fileNgoaiKhongTonTai_dungFileTrongClasspath(@TempDir Path dir) {
        Properties props = DBConnection.loadProperties(dir.resolve("db.properties"));

        assertEquals("jdbc:postgresql://localhost:5435/qlsv_test", props.getProperty("db.url"));
    }

    @Test
    void loadProperties_fileCanhJar_deLenKhoaCungTen_khoaThieuVanLayTuClasspath(@TempDir Path dir)
            throws Exception {
        Path external = dir.resolve("db.properties");
        Files.writeString(external, "# Cấu hình riêng của máy chạy jar\n"
                + "db.url=jdbc:postgresql://192.168.1.10:5432/qlsv\n"
                + "db.password=mật-khẩu-khác\n", StandardCharsets.UTF_8);

        Properties props = DBConnection.loadProperties(external);

        assertEquals("jdbc:postgresql://192.168.1.10:5432/qlsv", props.getProperty("db.url"));
        assertEquals("mật-khẩu-khác", props.getProperty("db.password"), "đọc file ngoài bằng UTF-8");
        assertEquals("qlsv", props.getProperty("db.user"), "khóa không có trong file ngoài");
    }

    @Test
    void externalPropertiesFile_chayTuThuMucClasses_khongDocFileNgoai() {
        // Test chạy từ target/classes chứ không phải file jar, nên không được đọc db.properties
        // bên ngoài (tránh test trỏ nhầm sang CSDL qlsv thật)
        assertNull(DBConnection.externalPropertiesFile());
    }
}
