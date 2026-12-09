package com.qlsv.testutil;

import com.qlsv.dao.UserDAO;
import com.qlsv.model.User;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/** DAO giả: lưu trong LinkedHashMap theo username, giả lập UNIQUE trên username. */
public class FakeUserDAO implements UserDAO {
    public final Map<String, User> byUsername = new LinkedHashMap<>();
    public boolean failNext;
    /** Tên đăng nhập ở lần tìm gần nhất, để kiểm tra Service đã chuẩn hóa trước khi tìm. */
    public String lastLookup;
    private int nextId = 1;

    private void maybeFail() throws SQLException {
        if (failNext) {
            failNext = false;
            throw new SQLException("mất kết nối");
        }
    }

    @Override
    public void insert(User user) throws SQLException {
        maybeFail();
        if (byUsername.containsKey(user.getUsername())) {
            throw new SQLException("duplicate key", "23505");
        }
        user.setId(nextId++);
        byUsername.put(user.getUsername(),
                new User(user.getId(), user.getUsername(), user.getPasswordHash(), user.getRole()));
    }

    @Override
    public User findByUsername(String username) throws SQLException {
        maybeFail();
        lastLookup = username;
        return byUsername.get(username);
    }
}
