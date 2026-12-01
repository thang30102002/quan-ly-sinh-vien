package com.qlsv.view;

import com.qlsv.model.Semester;
import com.qlsv.model.Student;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Giao diện đăng ký học phần: chọn học kỳ và sinh viên ở trên; giữa là hai bảng
 * "Lớp có thể đăng ký" / "Lớp đã đăng ký" với nút Đăng ký → và ← Hủy; dưới là thời khóa
 * biểu tuần của sinh viên. Chỉ dựng giao diện; xử lý sự kiện nằm ở {@code EnrollmentController}.
 */
public class EnrollmentPanel extends JPanel {

    private static final Color CREDITS_OK = new Color(0x1E, 0x6B, 0x34);
    private static final Color CREDITS_FULL = new Color(0xB4, 0x23, 0x18);
    private static final Color TIMETABLE_BUSY = new Color(0xDC, 0xEB, 0xFA);

    private final JComboBox<Semester> cboSemester = new JComboBox<>();
    private final JButton btnRefresh = new JButton("Làm mới");
    private final JTextField txtStudentCode = new JTextField(12);
    private final JButton btnFindStudent = new JButton("Tìm");
    private final JLabel lblStudent = new JLabel(" ");
    private final JLabel lblCredits = new JLabel(" ");
    private final JLabel lblStatus = new JLabel(" ");

    private final JTable tblAvailable = UiStyles.createTable();
    private final JTable tblRegistered = UiStyles.createTable();
    private final JButton btnRegister = new JButton("Đăng ký →");
    private final JButton btnCancel = new JButton("← Hủy");

    private final JTable tblTimetable = new JTable();

    public EnrollmentPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, buildSectionArea(), buildTimetableArea());
        split.setResizeWeight(0.5);
        split.setBorder(null);

        add(buildTopBar(), BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
    }

    private JPanel buildTopBar() {
        cboSemester.setToolTipText("Chỉ đăng ký, hủy được trong học kỳ đang mở đăng ký");
        cboSemester.setPrototypeDisplayValue(
                new Semester("0000-0", "Học kỳ 1 năm học 2026–2027 (dự phòng)", null, null, false));
        txtStudentCode.setToolTipText("Nhập mã sinh viên (vd SV2026001) rồi nhấn Enter hoặc Tìm");
        lblStudent.setFont(lblStudent.getFont().deriveFont(Font.BOLD));
        lblCredits.setFont(lblCredits.getFont().deriveFont(Font.BOLD, lblCredits.getFont().getSize2D() + 2f));
        UiStyles.stylePrimary(btnFindStudent);

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row1.add(new JLabel("Học kỳ:"));
        row1.add(cboSemester);
        row1.add(btnRefresh);
        row1.add(new JLabel("   Mã sinh viên:"));
        row1.add(txtStudentCode);
        row1.add(btnFindStudent);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row2.add(new JLabel("Sinh viên:"));
        row2.add(lblStudent);

        JPanel left = new JPanel(new BorderLayout(0, 4));
        left.add(row1, BorderLayout.NORTH);
        left.add(row2, BorderLayout.SOUTH);

        JPanel right = new JPanel(new BorderLayout(0, 4));
        lblCredits.setHorizontalAlignment(SwingConstants.RIGHT);
        lblStatus.setHorizontalAlignment(SwingConstants.RIGHT);
        right.add(lblCredits, BorderLayout.NORTH);
        right.add(lblStatus, BorderLayout.SOUTH);

        JPanel bar = new JPanel(new BorderLayout(8, 0));
        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildSectionArea() {
        JPanel available = new JPanel(new BorderLayout());
        available.setBorder(BorderFactory.createTitledBorder("Lớp có thể đăng ký"));
        available.add(new JScrollPane(tblAvailable), BorderLayout.CENTER);

        JPanel registered = new JPanel(new BorderLayout());
        registered.setBorder(BorderFactory.createTitledBorder("Lớp đã đăng ký"));
        registered.add(new JScrollPane(tblRegistered), BorderLayout.CENTER);

        UiStyles.stylePrimary(btnRegister);
        UiStyles.styleDanger(btnCancel);
        btnRegister.setToolTipText("Đăng ký lớp đang chọn ở bảng bên trái");
        btnCancel.setToolTipText("Hủy đăng ký lớp đang chọn ở bảng bên phải");
        Dimension buttonSize = new Dimension(120, 32);
        btnRegister.setPreferredSize(buttonSize);
        btnCancel.setPreferredSize(buttonSize);

        JPanel buttons = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(6, 4, 6, 4);
        buttons.add(btnRegister, c);
        buttons.add(btnCancel, c);

        JPanel area = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.BOTH;
        g.weighty = 1;
        g.weightx = 1;
        area.add(available, g);
        g.weightx = 0;
        area.add(buttons, g);
        g.weightx = 1;
        area.add(registered, g);
        return area;
    }

    private JPanel buildTimetableArea() {
        tblTimetable.setRowSelectionAllowed(false);
        tblTimetable.setCellSelectionEnabled(false);
        tblTimetable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tblTimetable.setFocusable(false);
        tblTimetable.setRowHeight(22);
        tblTimetable.setGridColor(new Color(0xD0, 0xD5, 0xDB));
        tblTimetable.getTableHeader().setReorderingAllowed(false);
        tblTimetable.getTableHeader().setFont(tblTimetable.getTableHeader().getFont().deriveFont(Font.BOLD));
        tblTimetable.setFillsViewportHeight(true);

        JPanel area = new JPanel(new BorderLayout());
        area.setBorder(BorderFactory.createTitledBorder("Thời khóa biểu tuần (tiết 1–6 sáng, 7–12 chiều)"));
        area.add(new JScrollPane(tblTimetable), BorderLayout.CENTER);
        return area;
    }

    public void setTableModels(EnrollmentSectionTableModel availableModel,
                               EnrollmentSectionTableModel registeredModel,
                               TimetableTableModel timetableModel) {
        for (JTable table : new JTable[] {tblAvailable, tblRegistered}) {
            table.setModel(table == tblAvailable ? availableModel : registeredModel);
            UiStyles.setColumnWidths(table, 80, 170, 55, 170, 60);
            UiStyles.centerColumns(table, EnrollmentSectionTableModel.COL_CREDITS,
                    EnrollmentSectionTableModel.COL_SEATS);
        }

        tblTimetable.setModel(timetableModel);
        DefaultTableCellRenderer cell = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, false, false, row, column);
                boolean busy = value instanceof String s && !s.isEmpty();
                setBackground(busy ? TIMETABLE_BUSY : Color.WHITE);
                setFont(getFont().deriveFont(busy ? Font.BOLD : Font.PLAIN));
                return this;
            }
        };
        cell.setHorizontalAlignment(SwingConstants.CENTER);
        DefaultTableCellRenderer period = new DefaultTableCellRenderer();
        period.setHorizontalAlignment(SwingConstants.CENTER);
        period.setBackground(new Color(0xF3, 0xF6, 0xFA));
        for (int i = 0; i < tblTimetable.getColumnCount(); i++) {
            tblTimetable.getColumnModel().getColumn(i)
                    .setCellRenderer(i == TimetableTableModel.COL_PERIOD ? period : cell);
        }
        tblTimetable.getColumnModel().getColumn(TimetableTableModel.COL_PERIOD).setMaxWidth(50);
    }

    /** Nạp lại danh sách học kỳ, giữ học kỳ đang chọn nếu còn (so theo id). */
    public void setSemesters(List<Semester> semesters, Integer selectedId) {
        cboSemester.removeAllItems();
        for (Semester s : semesters) {
            cboSemester.addItem(s);
            if (selectedId != null && selectedId.equals(s.getId())) {
                cboSemester.setSelectedItem(s);
            }
        }
    }

    public Semester getSelectedSemester() {
        return (Semester) cboSemester.getSelectedItem();
    }

    /** Hiện mã, họ tên, lớp sinh hoạt và trạng thái của sinh viên đang chọn. */
    public void setStudentInfo(Student student) {
        if (student == null) {
            lblStudent.setText("(chưa chọn — nhập mã sinh viên rồi nhấn Tìm)");
            return;
        }
        String status = student.getStatus() != null ? student.getStatus().getLabel() : "";
        lblStudent.setText(student.getStudentCode() + " - " + student.getFullName()
                + " | Lớp " + student.getClassName() + " | " + status);
    }

    /** Hiện tổng tín chỉ dạng "Tín chỉ: 9 / 12 (còn 3)"; null nếu chưa chọn sinh viên. */
    public void setCredits(Integer credits, int max) {
        if (credits == null) {
            lblCredits.setText("Tín chỉ: – / " + max);
            lblCredits.setForeground(getForeground());
            return;
        }
        lblCredits.setText("Tín chỉ: " + credits + " / " + max + " (còn " + Math.max(0, max - credits) + ")");
        lblCredits.setForeground(credits >= max ? CREDITS_FULL : CREDITS_OK);
    }

    public void setStatusText(String text) {
        lblStatus.setText(text == null || text.isEmpty() ? " " : text);
    }

    /** Bật/tắt nút Đăng ký và Hủy (tắt khi học kỳ không mở đăng ký, BR-26). */
    public void setActionsEnabled(boolean enabled) {
        btnRegister.setEnabled(enabled);
        btnCancel.setEnabled(enabled);
        String reason = enabled ? null : "Học kỳ này không mở đăng ký";
        btnRegister.setToolTipText(enabled ? "Đăng ký lớp đang chọn ở bảng bên trái" : reason);
        btnCancel.setToolTipText(enabled ? "Hủy đăng ký lớp đang chọn ở bảng bên phải" : reason);
    }

    public String getCreditsText() {
        return lblCredits.getText();
    }

    public String getStudentText() {
        return lblStudent.getText();
    }

    public String getStatusText() {
        return lblStatus.getText();
    }

    public JComboBox<Semester> getCboSemester() { return cboSemester; }
    public JButton getBtnRefresh() { return btnRefresh; }
    public JTextField getTxtStudentCode() { return txtStudentCode; }
    public JButton getBtnFindStudent() { return btnFindStudent; }
    public JTable getTblAvailable() { return tblAvailable; }
    public JTable getTblRegistered() { return tblRegistered; }
    public JButton getBtnRegister() { return btnRegister; }
    public JButton getBtnCancel() { return btnCancel; }
    public JTable getTblTimetable() { return tblTimetable; }
}
