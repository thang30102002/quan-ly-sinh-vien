package com.qlsv.controller;

import com.qlsv.exception.BusinessException;
import com.qlsv.exception.ValidationException;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Semester;
import com.qlsv.service.ClassSectionService;
import com.qlsv.service.GradeService;
import com.qlsv.service.SemesterService;
import com.qlsv.view.GradePanel;
import com.qlsv.view.GradeTableModel;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

import javax.swing.JTable;
import javax.swing.event.TableModelEvent;

/**
 * Xử lý sự kiện cho {@link GradePanel}: chọn học kỳ, lớp học phần, nhập điểm và lưu cả lớp.
 */
public class GradeController {

    private static final BigDecimal PASS_THRESHOLD = new BigDecimal("4.0");

    private final GradePanel view;
    private final SemesterService semesterService;
    private final ClassSectionService sectionService;
    private final GradeService gradeService;
    private final GradeTableModel tableModel = new GradeTableModel();

    private DialogHandler dialogs = DialogHandler.swing();
    private boolean updatingLookups;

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
                onSemesterChanged();
            }
        });
        view.getCboSection().addActionListener(e -> {
            if (!updatingLookups) {
                loadGrades();
            }
        });
        view.getBtnRefresh().addActionListener(e -> reloadLookups());
        view.getBtnReload().addActionListener(e -> loadGrades());
        view.getBtnSave().addActionListener(e -> onSave());

        tableModel.addTableModelListener(e -> {
            if (e.getType() == TableModelEvent.UPDATE) {
                updateSummary();
            }
        });
    }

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
        if (section == null) {
            tableModel.setItems(List.of());
            view.setSummaryText("Chưa có lớp học phần");
            view.setStatus(" ");
            return;
        }
        try {
            List<Enrollment> enrollments = gradeService.findBySection(section.getId());
            tableModel.setItems(enrollments);
            updateSummary();
            view.setStatus("Lớp " + section.getSectionCode());
        } catch (BusinessException ex) {
            showError(ex.getMessage());
        }
    }

    public void onSave() {
        JTable table = view.getTblGrades();
        if (table.isEditing() && table.getCellEditor() != null && !table.getCellEditor().stopCellEditing()) {
            return;
        }
        ClassSection section = (ClassSection) view.getCboSection().getSelectedItem();
        if (section == null) {
            showError("Chưa chọn lớp học phần");
            return;
        }
        List<Enrollment> items = tableModel.getItems();
        if (items.isEmpty()) {
            showError("Lớp học phần chưa có sinh viên để lưu điểm");
            return;
        }
        try {
            gradeService.saveSectionGrades(items);
            dialogs.info(view, "Đã lưu điểm cho cả lớp " + section.getSectionCode() + " thành công!");
            loadGrades();
        } catch (ValidationException | BusinessException ex) {
            showError(ex.getMessage());
        } catch (Exception ex) {
            showError("Đã xảy ra lỗi khi lưu điểm: " + ex.getMessage());
        }
    }

    private void loadSections(Integer preferredSectionId) {
        Semester semester = (Semester) view.getCboSemester().getSelectedItem();
        if (semester == null) {
            updatingLookups = true;
            try {
                view.setSections(List.of(), null);
            } finally {
                updatingLookups = false;
            }
            loadGrades();
            return;
        }
        try {
            List<ClassSection> sections = sectionService.findBySemester(semester.getId());
            updatingLookups = true;
            try {
                view.setSections(sections, preferredSectionId);
            } finally {
                updatingLookups = false;
            }
            loadGrades();
        } catch (BusinessException ex) {
            showError(ex.getMessage());
        }
    }

    private void updateSummary() {
        List<Enrollment> items = tableModel.getItems();
        long gradedCount = items.stream().filter(e -> e.getTotal() != null).count();
        long passedCount = items.stream()
                .filter(e -> e.getTotal() != null && e.getTotal().compareTo(PASS_THRESHOLD) >= 0)
                .count();
        view.setSummaryText("Sĩ số: " + items.size()
                + " · Đã đủ điểm: " + gradedCount
                + " · Đạt: " + passedCount);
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
