package com.qlsv.controller;

import com.qlsv.service.ExcelExportService;

import java.awt.Component;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Hộp thoại chọn file Excel để lưu hoặc mở bằng {@link JFileChooser}; dùng trong
 * {@link DialogHandler#chooseSaveFile} và {@link DialogHandler#chooseOpenFile}. Nhớ thư mục dùng
 * lần trước trong phiên làm việc.
 */
final class ExcelFileChooser {

    /** Thư mục đã lưu lần gần nhất; null thì dùng thư mục mặc định (Documents). */
    private static File lastDirectory;

    private ExcelFileChooser() {
    }

    static Path chooseSaveFile(Component parent, String title, String suggestedName, DialogHandler dialogs) {
        JFileChooser chooser = new JFileChooser(lastDirectory);
        chooser.setDialogTitle(title);
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter("Bảng tính Excel (*.xlsx)", "xlsx"));
        chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), suggestedName));

        while (chooser.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION) {
            Path file = ExcelExportService.withExtension(chooser.getSelectedFile().toPath());
            if (!Files.exists(file)
                    || dialogs.confirm(parent, "File " + file.getFileName() + " đã có. Ghi đè lên file này?")) {
                lastDirectory = file.toAbsolutePath().getParent().toFile();
                return file;
            }
            // Không ghi đè: mở lại hộp thoại để chọn tên khác
        }
        return null;
    }

    static Path chooseOpenFile(Component parent, String title) {
        JFileChooser chooser = new JFileChooser(lastDirectory);
        chooser.setDialogTitle(title);
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter("Bảng tính Excel (*.xlsx, *.xls)", "xlsx", "xls"));
        if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        Path file = chooser.getSelectedFile().toPath();
        lastDirectory = file.toAbsolutePath().getParent().toFile();
        return file;
    }
}
