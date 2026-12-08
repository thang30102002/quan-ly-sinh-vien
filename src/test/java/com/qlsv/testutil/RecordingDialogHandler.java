package com.qlsv.testutil;

import com.qlsv.controller.DialogHandler;

import java.awt.Component;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JOptionPane;

/**
 * Hộp thoại giả cho test Controller: ghi lại thông báo thay vì bật cửa sổ,
 * và trả lời xác nhận theo {@link #confirmResponse}.
 */
public class RecordingDialogHandler implements DialogHandler {

    public String lastMessage;
    public String lastTitle;
    public int lastMessageType;
    public int confirmResponse = JOptionPane.YES_OPTION;
    public final List<String> messages = new ArrayList<>();
    /** File trả về khi Controller hỏi nơi lưu; null nghĩa là người dùng bấm Hủy. */
    public Path saveFile;
    /** Tên file Controller gợi ý ở lần hỏi nơi lưu gần nhất; null nếu chưa hỏi. */
    public String lastSuggestedFileName;

    /** File trả về khi Controller hỏi file cần mở; null nghĩa là người dùng bấm Hủy. */
    public Path openFile;
    /** Số lần Controller hỏi file cần mở. */
    public int openFileRequests;

    @Override
    public Path chooseOpenFile(Component parent, String title) {
        openFileRequests++;
        return openFile;
    }

    @Override
    public Path chooseSaveFile(Component parent, String title, String suggestedName) {
        lastSuggestedFileName = suggestedName;
        return saveFile;
    }

    @Override
    public void showMessage(Component parent, Object message, String title, int messageType) {
        lastMessage = String.valueOf(message);
        lastTitle = title;
        lastMessageType = messageType;
        messages.add(lastMessage);
    }

    @Override
    public int showConfirm(Component parent, Object message, String title, int optionType) {
        lastMessage = String.valueOf(message);
        lastTitle = title;
        messages.add(lastMessage);
        return confirmResponse;
    }

    /** Người dùng không được thấy mã quy tắc (BR-xx) trong bất kỳ hộp thoại nào. */
    public void assertNoRuleCodes() {
        for (String m : messages) {
            if (m.contains("BR-")) {
                throw new AssertionError("Hộp thoại còn mã quy tắc: " + m);
            }
        }
    }
}
