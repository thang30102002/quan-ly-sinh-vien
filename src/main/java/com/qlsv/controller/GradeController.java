package com.qlsv.controller;

import com.qlsv.exception.BusinessException;
import com.qlsv.exception.ValidationException;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Semester;
import com.qlsv.service.ClassSectionService;
import com.qlsv.service.ExcelExportService;
import com.qlsv.service.ExcelGradeImportService;
import com.qlsv.service.GradeService;
import com.qlsv.service.SemesterService;
import com.qlsv.view.GradePanel;
import com.qlsv.view.GradeTableModel;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.event.TableModelEvent;

/**
 * Xử lý sự kiện cho {@link GradePanel}: chọn học kỳ, lớp học phần, nhập điểm và lưu các dòng đã sửa.
 * <p>
 * Điểm đã nhập nhưng chưa lưu không bị tải đè mà không báo: đổi học kỳ, đổi lớp, "Làm mới",
 * "Tải lại" đều hỏi xác nhận trước; quay lại tab thì giữ nguyên bảng.
 */
public class GradeController {

    private static final BigDecimal PASS_THRESHOLD = new BigDecimal("4.0");
    /** Số dòng lỗi tối đa liệt kê trong hộp thoại sau khi nhập điểm từ Excel. */
    private static final int MAX_IMPORT_ERRORS_SHOWN = 15;

    private final GradePanel view;
    private final SemesterService semesterService;
    private final ClassSectionService sectionService;
    private final GradeService gradeService;
    private final GradeTableModel tableModel = new GradeTableModel();
    private final ExcelExportService exportService = new ExcelExportService();
    private final ExcelGradeImportService importService = new ExcelGradeImportService();

    private DialogHandler dialogs = DialogHandler.swing();
    private boolean updatingLookups;

    /** Học kỳ và lớp đang hiển thị, để chọn lại khi người dùng không muốn bỏ thay đổi chưa lưu. */
    private Semester shownSemester;
    private ClassSection shownSection;

    public GradeController(GradePanel view, SemesterService semesterService,
                           ClassSectionService sectionService, GradeService gradeService) {
        this.view = Objects.requireNonNull(view, "view");
        this.semesterService = Objects.requireNonNull(semesterService, "semesterService");
        this.sectionService = Objects.requireNonNull(sectionService, "sectionService");
        this.gradeService = Objects.requireNonNull(gradeService, "gradeService");

        this.view.setTableModel(tableModel);
        this.view.setValidationErrorHandler(this::showError);
        initEvents();
    }

    public void setDialogHandler(DialogHandler dialogs) {
        this.dialogs = Objects.requireNonNull(dialogs, "dialogs");
    }

    private void initEvents() {
        view.getCboSemester().addActionListener(e -> {
            if (!updatingLookups) {
                onSemesterSelected();
            }
        });
        view.getCboSection().addActionListener(e -> {
            if (!updatingLookups) {
                onSectionSelected();
            }
        });
        view.getBtnRefresh().addActionListener(e -> {
            if (confirmDiscardChanges()) {
                reloadLookups();
            }
        });
        view.getBtnReload().addActionListener(e -> {
            if (confirmDiscardChanges()) {
                loadGrades();
            }
        });
        view.getBtnSave().addActionListener(e -> onSave());
        view.getBtnExport().addActionListener(e -> onExport());
        view.getBtnImport().addActionListener(e -> onImport());

        tableModel.addTableModelListener(e -> {
            if (e.getType() == TableModelEvent.UPDATE) {
                updateSummary();
            }
        });
    }

    /**
     * Gọi khi người dùng chuyển sang tab "Nhập điểm". Còn ô đang sửa hoặc điểm chưa lưu thì giữ
     * nguyên bảng, không tải lại từ CSDL.
     */
    public void onTabSelected() {
        if (view.getTblGrades().isEditing() || tableModel.hasUnsavedChanges()) {
            return;
        }
        reloadLookups();
    }

    /** Tải lại danh sách học kỳ, lớp và bảng điểm; không hỏi xác nhận (nơi gọi tự kiểm tra). */
    public void reloadLookups() {
        Semester currentSem = (Semester) view.getCboSemester().getSelectedItem();
        ClassSection currentSec = (ClassSection) view.getCboSection().getSelectedItem();
        Integer preferredSemesterId = currentSem != null ? currentSem.getId() : null;
        Integer preferredSectionId = currentSec != null ? currentSec.getId() : null;

        try {
            List<Semester> semesters = semesterService.findAll();
            if (preferredSemesterId == null) {
                preferredSemesterId = findOpenSemesterId(semesters);
            }
            updatingLookups = true;
            try {
                view.setSemesters(semesters, preferredSemesterId);
            } finally {
                updatingLookups = false;
            }
            loadSections(preferredSectionId);
        } catch (BusinessException ex) {
            showError(ex.getMessage());
        }
    }

    public void onSemesterChanged() {
        loadSections(null);
    }

    public void loadGrades() {
        cancelActiveEdit();
        ClassSection section = (ClassSection) view.getCboSection().getSelectedItem();
        shownSection = section;
        if (section == null) {
            clearGrades("Chưa có lớp học phần");
            return;
        }
        try {
            List<Enrollment> enrollments = gradeService.findBySection(section.getId());
            tableModel.setItems(enrollments);
            updateSummary();
            view.setStatus("Lớp " + section.getSectionCode());
        } catch (BusinessException ex) {
            // Không giữ điểm của lớp cũ dưới tên lớp mới
            clearGrades("Chưa tải được bảng điểm");
            showError(ex.getMessage());
        }
    }

    public void onSave() {
        if (!commitActiveEdit()) {
            return;
        }
        ClassSection section = (ClassSection) view.getCboSection().getSelectedItem();
        if (section == null) {
            showError("Chưa chọn lớp học phần");
            return;
        }
        if (tableModel.getItems().isEmpty()) {
            showError("Lớp học phần chưa có sinh viên để lưu điểm");
            return;
        }
        // Chỉ lưu dòng đã sửa để không ghi đè điểm người khác vừa nhập cho các dòng còn lại
        List<Enrollment> changed = tableModel.getChangedItems();
        if (changed.isEmpty()) {
            dialogs.info(view, "Không có thay đổi nào để lưu");
            return;
        }
        try {
            gradeService.saveSectionGrades(changed);
            dialogs.info(view, "Đã lưu điểm cho " + changed.size() + " sinh viên lớp "
                    + section.getSectionCode() + " thành công!");
            loadGrades();
        } catch (ValidationException | BusinessException ex) {
            showError(ex.getMessage());
        } catch (Exception ex) {
            showError("Đã xảy ra lỗi khi lưu điểm: " + ex.getMessage());
        }
    }

    /**
     * Xuất bảng điểm lớp đang hiển thị ra Excel (#17). Còn điểm chưa lưu thì không xuất, để file
     * luôn khớp với điểm đã lưu trong CSDL.
     */
    public void onExport() {
        if (!commitActiveEdit()) {
            return;
        }
        ClassSection section = shownSection;
        if (section == null) {
            dialogs.warning(view, "Chưa chọn lớp học phần để xuất bảng điểm");
            return;
        }
        int changedCount = tableModel.getChangedItems().size();
        if (changedCount > 0) {
            dialogs.warning(view, "Bảng điểm lớp " + section.getSectionCode() + " có " + changedCount
                    + " sinh viên đã sửa điểm nhưng chưa lưu. Hãy bấm \"Lưu điểm\" (hoặc \"Tải lại\" để bỏ"
                    + " thay đổi) trước khi xuất file.");
            return;
        }
        List<Enrollment> items = tableModel.getItems();
        if (items.isEmpty()) {
            dialogs.warning(view, "Lớp " + section.getSectionCode() + " chưa có sinh viên nào để xuất bảng điểm");
            return;
        }
        Path file = dialogs.chooseSaveFile(view, "Xuất bảng điểm lớp " + section.getSectionCode(),
                ExcelExportService.sectionFileName(section));
        if (file == null) {
            return;
        }
        try {
            exportService.exportSectionGrades(section, items, file);
            dialogs.info(view, "Đã xuất bảng điểm lớp " + section.getSectionCode() + " (" + items.size()
                    + " sinh viên) ra file:\n" + file.toAbsolutePath());
        } catch (BusinessException ex) {
            showError(ex.getMessage());
        }
    }

    /**
     * Đọc điểm từ file Excel vào bảng của lớp đang hiển thị (docs/yeu-cau.md mục 3.5). Điểm chỉ được
     * điền vào bảng ở trạng thái chưa lưu; ô trống trong file giữ nguyên điểm đang có. Dòng lỗi bị
     * bỏ qua và liệt kê lại cho người dùng.
     */
    public void onImport() {
        if (!commitActiveEdit()) {
            return;
        }
        ClassSection section = shownSection;
        if (section == null) {
            dialogs.warning(view, "Chưa chọn lớp học phần để nhập điểm");
            return;
        }
        List<Enrollment> items = tableModel.getItems();
        if (items.isEmpty()) {
            dialogs.warning(view, "Lớp " + section.getSectionCode() + " chưa có sinh viên nào để nhập điểm");
            return;
        }
        Path file = dialogs.chooseOpenFile(view, "Nhập điểm lớp " + section.getSectionCode() + " từ Excel");
        if (file == null) {
            return;
        }

        ExcelGradeImportService.Result result;
        try {
            result = importService.readSectionGrades(file, section, items);
        } catch (ValidationException | BusinessException ex) {
            showError(ex.getMessage());
            return;
        }

        int changedBefore = tableModel.getChangedItems().size();
        for (ExcelGradeImportService.GradeRow row : result.rows()) {
            int index = items.indexOf(row.enrollment());
            setScore(index, GradeTableModel.COL_ATTENDANCE, row.attendance());
            setScore(index, GradeTableModel.COL_MIDTERM, row.midterm());
            setScore(index, GradeTableModel.COL_FINAL, row.finalExam());
        }
        int changedAfter = tableModel.getChangedItems().size();

        StringBuilder msg = new StringBuilder("Đã đọc điểm của " + result.rows().size()
                + " sinh viên từ file " + file.getFileName() + ".");
        if (changedAfter > 0) {
            msg.append("\nCó ").append(changedAfter).append(" sinh viên có điểm khác điểm đã lưu")
                    .append(changedBefore > 0 ? " (kể cả các điểm đã sửa trước đó)" : "")
                    .append(". Hãy kiểm tra lại rồi bấm \"Lưu điểm\" để lưu.");
        } else {
            msg.append("\nĐiểm trong file giống điểm đã lưu, không có gì thay đổi.");
        }
        if (result.errors().isEmpty()) {
            dialogs.info(view, msg.toString());
            return;
        }
        msg.append("\n\n").append(result.errors().size()).append(" dòng bị bỏ qua:");
        int shown = Math.min(result.errors().size(), MAX_IMPORT_ERRORS_SHOWN);
        for (int i = 0; i < shown; i++) {
            msg.append("\n- ").append(result.errors().get(i));
        }
        if (result.errors().size() > shown) {
            msg.append("\n... và ").append(result.errors().size() - shown).append(" dòng khác");
        }
        dialogs.warning(view, msg.toString());
    }

    /** Điền một điểm qua bảng để tính lại tổng kết như khi gõ tay; null (ô trống) thì giữ nguyên. */
    private void setScore(int row, int column, BigDecimal score) {
        if (row >= 0 && score != null) {
            tableModel.setValueAt(score.toPlainString(), row, column);
        }
    }

    private void onSemesterSelected() {
        Semester selected = (Semester) view.getCboSemester().getSelectedItem();
        if (selected == shownSemester) {
            return;
        }
        if (!confirmDiscardChanges()) {
            reselect(view.getCboSemester(), shownSemester);
            return;
        }
        onSemesterChanged();
    }

    private void onSectionSelected() {
        ClassSection selected = (ClassSection) view.getCboSection().getSelectedItem();
        if (selected == shownSection) {
            return;
        }
        if (!confirmDiscardChanges()) {
            reselect(view.getCboSection(), shownSection);
            return;
        }
        loadGrades();
    }

    /**
     * Trước khi bỏ dữ liệu đang hiển thị: chốt ô đang sửa, rồi hỏi nếu còn điểm chưa lưu.
     *
     * @return true nếu được phép tải dữ liệu khác; false nếu ô đang sửa sai hoặc người dùng chọn Không
     */
    private boolean confirmDiscardChanges() {
        if (!commitActiveEdit()) {
            return false;
        }
        List<Enrollment> changed = tableModel.getChangedItems();
        if (changed.isEmpty()) {
            return true;
        }
        String sectionCode = shownSection != null ? " lớp " + shownSection.getSectionCode() : "";
        return dialogs.confirm(view, "Bảng điểm" + sectionCode + " có " + changed.size()
                + " sinh viên đã sửa điểm nhưng chưa lưu. Bỏ các thay đổi này?");
    }

    private <T> void reselect(JComboBox<T> combo, T item) {
        updatingLookups = true;
        try {
            combo.setSelectedItem(item);
        } finally {
            updatingLookups = false;
        }
    }

    private void loadSections(Integer preferredSectionId) {
        Semester semester = (Semester) view.getCboSemester().getSelectedItem();
        shownSemester = semester;
        if (semester == null) {
            setSections(List.of(), null);
            loadGrades();
            return;
        }
        try {
            List<ClassSection> sections = sectionService.findBySemester(semester.getId());
            setSections(sections, preferredSectionId);
            loadGrades();
        } catch (BusinessException ex) {
            // Không giữ danh sách lớp và bảng điểm của học kỳ cũ dưới học kỳ mới
            setSections(List.of(), null);
            shownSection = null;
            cancelActiveEdit();
            clearGrades("Chưa tải được danh sách lớp học phần");
            showError(ex.getMessage());
        }
    }

    private void setSections(List<ClassSection> sections, Integer preferredSectionId) {
        updatingLookups = true;
        try {
            view.setSections(sections, preferredSectionId);
        } finally {
            updatingLookups = false;
        }
    }

    private void clearGrades(String summary) {
        tableModel.setItems(List.of());
        view.setSummaryText(summary);
        view.setStatus(" ");
    }

    private void updateSummary() {
        List<Enrollment> items = tableModel.getItems();
        long gradedCount = items.stream().filter(e -> e.getTotal() != null).count();
        long passedCount = items.stream()
                .filter(e -> e.getTotal() != null && e.getTotal().compareTo(PASS_THRESHOLD) >= 0)
                .count();
        long changedCount = tableModel.getChangedItems().size();
        view.setSummaryText("Sĩ số: " + items.size()
                + " · Đã đủ điểm: " + gradedCount
                + " · Đạt: " + passedCount
                + (changedCount > 0 ? " · Chưa lưu: " + changedCount : ""));
    }

    /**
     * Chốt giá trị ô đang sửa vào bảng. Giá trị sai thì ô được giữ ở trạng thái đang sửa
     * (editor đã báo lỗi) để người dùng sửa tiếp, không bị bỏ đi.
     *
     * @return false nếu ô đang sửa có giá trị sai
     */
    private boolean commitActiveEdit() {
        JTable table = view.getTblGrades();
        return !table.isEditing() || table.getCellEditor() == null || table.getCellEditor().stopCellEditing();
    }

    private void cancelActiveEdit() {
        JTable table = view.getTblGrades();
        if (table.isEditing() && table.getCellEditor() != null) {
            table.getCellEditor().cancelCellEditing();
        }
    }

    private static Integer findOpenSemesterId(List<Semester> semesters) {
        for (Semester s : semesters) {
            if (s.isOpen()) {
                return s.getId();
            }
        }
        return null;
    }

    private void showError(String message) {
        dialogs.error(view, message);
    }
}
