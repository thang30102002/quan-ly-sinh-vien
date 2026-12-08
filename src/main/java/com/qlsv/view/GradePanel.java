package com.qlsv.view;

import com.qlsv.exception.ValidationException;
import com.qlsv.model.ClassSection;
import com.qlsv.model.Semester;
import com.qlsv.service.GradeService;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.border.Border;

/**
 * Giao diện nhập điểm theo lớp học phần.
 */
public class GradePanel extends JPanel {

    private final JComboBox<Semester> cboSemester = new JComboBox<>();
    private final JComboBox<ClassSection> cboSection = new JComboBox<>();
    private final JButton btnRefresh = new JButton("Làm mới");
    private final JLabel lblStatus = new JLabel(" ");

    private final JTable tblGrades = UiStyles.createTable();
    private final JLabel lblSummary = new JLabel(" ");
    private final JButton btnReload = new JButton("Tải lại");
    private final JButton btnSave = new JButton("Lưu điểm");
    private final JButton btnExport = new JButton("Xuất Excel");
    private final JButton btnImport = new JButton("Nhập từ Excel");

    private Consumer<String> validationErrorHandler = msg -> {
    };

    public GradePanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        // Không bật "terminateEditOnFocusLost": khi ô đang sai mà focus rời bảng, Swing gọi
        // cancelCellEditing và giá trị vừa gõ bị bỏ đi không báo. Controller tự gọi
        // stopCellEditing trước khi lưu hoặc tải lại, ô sai thì giữ nguyên trạng thái đang sửa.
        add(buildTopBar(), BorderLayout.NORTH);
        add(buildTableArea(), BorderLayout.CENTER);
        add(buildBottomBar(), BorderLayout.SOUTH);
    }

    private JPanel buildTopBar() {
        cboSemester.setPrototypeDisplayValue(
                new Semester("0000-0", "Học kỳ 1 năm học 2026–2027", null, null, false));
        ClassSection prototypeSection = new ClassSection();
        prototypeSection.setSectionCode("IT101-01");
        prototypeSection.setCourse(new com.qlsv.model.Course("IT101", "Cấu trúc dữ liệu và giải thuật", 3, null));
        cboSection.setPrototypeDisplayValue(prototypeSection);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.add(new JLabel("Học kỳ:"));
        left.add(cboSemester);
        left.add(new JLabel("Lớp học phần:"));
        left.add(cboSection);
        left.add(btnRefresh);

        JPanel bar = new JPanel(new BorderLayout(8, 0));
        bar.add(left, BorderLayout.WEST);
        lblStatus.setHorizontalAlignment(SwingConstants.RIGHT);
        bar.add(lblStatus, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildTableArea() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder(
                "Bảng điểm lớp học phần (nhập trực tiếp cột Chuyên cần, Giữa kỳ, Cuối kỳ; thang 0–10)"));
        panel.add(new JScrollPane(tblGrades), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildBottomBar() {
        UiStyles.stylePrimary(btnSave);
        btnSave.setToolTipText("Lưu điểm cho cả lớp học phần trong một giao dịch");
        btnExport.setToolTipText("Xuất bảng điểm lớp học phần đang chọn ra file Excel (.xlsx)");

        btnImport.setToolTipText("Đọc điểm từ file Excel có cột Mã SV, Chuyên cần, Giữa kỳ, Cuối kỳ;"
                + " điểm được điền vào bảng, chưa lưu");

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(btnImport);
        buttons.add(btnExport);
        buttons.add(btnReload);
        buttons.add(btnSave);

        JPanel bar = new JPanel(new BorderLayout(8, 0));
        bar.add(lblSummary, BorderLayout.WEST);
        bar.add(buttons, BorderLayout.EAST);
        return bar;
    }

    public void setTableModel(GradeTableModel model) {
        tblGrades.setModel(model);
        UiStyles.setColumnWidths(tblGrades, 45, 100, 190, 90, 90, 90, 85, 80, 70, 80);
        UiStyles.centerColumns(tblGrades,
                GradeTableModel.COL_STT,
                GradeTableModel.COL_STUDENT_CODE,
                GradeTableModel.COL_ATTENDANCE,
                GradeTableModel.COL_MIDTERM,
                GradeTableModel.COL_FINAL,
                GradeTableModel.COL_TOTAL,
                GradeTableModel.COL_LETTER,
                GradeTableModel.COL_GPA4,
                GradeTableModel.COL_RESULT);

        ScoreCellEditor editor = new ScoreCellEditor();
        tblGrades.getColumnModel().getColumn(GradeTableModel.COL_ATTENDANCE).setCellEditor(editor);
        tblGrades.getColumnModel().getColumn(GradeTableModel.COL_MIDTERM).setCellEditor(editor);
        tblGrades.getColumnModel().getColumn(GradeTableModel.COL_FINAL).setCellEditor(editor);
    }

    public void setValidationErrorHandler(Consumer<String> validationErrorHandler) {
        this.validationErrorHandler = validationErrorHandler != null ? validationErrorHandler : msg -> {
        };
    }

    public void setSemesters(List<Semester> semesters, Integer selectedId) {
        cboSemester.removeAllItems();
        if (semesters != null) {
            for (Semester semester : semesters) {
                cboSemester.addItem(semester);
                if (selectedId != null && selectedId.equals(semester.getId())) {
                    cboSemester.setSelectedItem(semester);
                }
            }
        }
    }

    public void setSections(List<ClassSection> sections, Integer selectedId) {
        cboSection.removeAllItems();
        if (sections != null) {
            for (ClassSection section : sections) {
                cboSection.addItem(section);
                if (selectedId != null && selectedId.equals(section.getId())) {
                    cboSection.setSelectedItem(section);
                }
            }
        }
    }

    public void setSummaryText(String text) {
        lblSummary.setText(text == null || text.isBlank() ? " " : text);
    }

    public void setStatus(String text) {
        lblStatus.setText(text == null || text.isBlank() ? " " : text);
    }

    public JComboBox<Semester> getCboSemester() {
        return cboSemester;
    }

    public JComboBox<ClassSection> getCboSection() {
        return cboSection;
    }

    public JButton getBtnRefresh() {
        return btnRefresh;
    }

    public JTable getTblGrades() {
        return tblGrades;
    }

    public JButton getBtnReload() {
        return btnReload;
    }

    public JButton getBtnSave() {
        return btnSave;
    }

    public JButton getBtnExport() {
        return btnExport;
    }

    public JButton getBtnImport() {
        return btnImport;
    }

    private final class ScoreCellEditor extends DefaultCellEditor {

        private final Border defaultBorder = BorderFactory.createLineBorder(new Color(0x88, 0x99, 0xAA));
        private final Border errorBorder = BorderFactory.createLineBorder(new Color(0xB4, 0x23, 0x18), 2);
        private int editingModelColumn = -1;

        ScoreCellEditor() {
            super(new JTextField());
            setClickCountToStart(1);
            JTextField field = (JTextField) getComponent();
            field.setHorizontalAlignment(SwingConstants.CENTER);
        }

        @Override
        public Component getTableCellEditorComponent(JTable table, Object value,
                                                     boolean isSelected, int row, int column) {
            editingModelColumn = table.convertColumnIndexToModel(column);
            JTextField field = (JTextField) super.getTableCellEditorComponent(
                    table, value, isSelected, row, column);
            field.setBorder(defaultBorder);
            field.selectAll();
            return field;
        }

        @Override
        public boolean stopCellEditing() {
            JTextField field = (JTextField) getComponent();
            try {
                GradeService.parseScore(field.getText(), GradeTableModel.columnScoreLabel(editingModelColumn));
                field.setBorder(defaultBorder);
                return super.stopCellEditing();
            } catch (ValidationException ex) {
                field.setBorder(errorBorder);
                validationErrorHandler.accept(ex.getMessage());
                return false;
            }
        }
    }
}
