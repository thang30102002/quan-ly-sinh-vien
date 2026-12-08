package com.qlsv.view;

import com.qlsv.model.Semester;
import com.qlsv.service.ReportService;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Giao diện tab Báo cáo (UC10, #16): bộ lọc học kỳ, lớp sinh hoạt, số N, ngưỡng cảnh báo ở trên;
 * giữa là 4 tab con Top N theo GPA, Phân bố xếp loại, Đạt/trượt, Cảnh báo học vụ.
 * Chỉ dựng giao diện; xử lý sự kiện nằm ở {@code ReportController}.
 */
public class ReportPanel extends JPanel {

    /** Mục đầu của combo lớp sinh hoạt, nghĩa là không lọc theo lớp. */
    public static final String ALL_CLASSES = "Tất cả lớp";

    public static final int TAB_TOP = 0;
    public static final int TAB_RANKS = 1;
    public static final int TAB_SECTIONS = 2;
    public static final int TAB_WARNINGS = 3;

    private final JComboBox<Semester> cboSemester = new JComboBox<>();
    private final JComboBox<String> cboClass = new JComboBox<>();
    private final JSpinner spnTopN = new JSpinner(
            new SpinnerNumberModel(ReportService.DEFAULT_TOP_N, 1, ReportService.MAX_TOP_N, 1));
    private final JTextField txtThreshold = new JTextField(
            ReportService.DEFAULT_WARNING_THRESHOLD.toPlainString(), 5);
    private final JButton btnApply = new JButton("Xem");
    private final JButton btnRefresh = new JButton("Làm mới");
    private final JLabel lblStatus = new JLabel(" ");

    private final JTabbedPane tabs = new JTabbedPane();
    private final JTable tblTop = UiStyles.createTable();
    private final JTable tblRanks = UiStyles.createTable();
    private final JTable tblSections = UiStyles.createTable();
    private final JTable tblWarnings = UiStyles.createTable();
    private final JCheckBox chkByCourse = new JCheckBox("Gộp các lớp theo học phần");
    private final JLabel lblWarningNote = new JLabel(" ");

    public ReportPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        add(buildTopBar(), BorderLayout.NORTH);
        add(buildTabs(), BorderLayout.CENTER);
    }

    private JPanel buildTopBar() {
        cboSemester.setPrototypeDisplayValue(
                new Semester("0000-0", "Học kỳ 1 năm học 2026–2027", null, null, false));
        cboClass.setPrototypeDisplayValue("CNTT-K24A-XXXX");
        cboClass.setToolTipText("Lọc Top N, phân bố xếp loại và cảnh báo theo lớp sinh hoạt");
        UiStyles.setupNumberSpinner(spnTopN);
        spnTopN.setToolTipText("Số sinh viên có GPA học kỳ cao nhất cần xem");
        txtThreshold.setHorizontalAlignment(SwingConstants.CENTER);
        txtThreshold.setToolTipText("Cảnh báo sinh viên có GPA học kỳ nhỏ hơn ngưỡng này (0–4), mặc định 1.00");
        UiStyles.stylePrimary(btnApply);
        btnApply.setToolTipText("Tính lại với số N và ngưỡng cảnh báo vừa nhập");
        btnRefresh.setToolTipText("Tải lại dữ liệu từ CSDL");

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row1.add(new JLabel("Học kỳ:"));
        row1.add(cboSemester);
        row1.add(new JLabel("Lớp sinh hoạt:"));
        row1.add(cboClass);
        row1.add(btnRefresh);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row2.add(new JLabel("Top N:"));
        row2.add(spnTopN);
        row2.add(new JLabel("Cảnh báo khi GPA học kỳ <"));
        row2.add(txtThreshold);
        row2.add(btnApply);

        JPanel left = new JPanel(new BorderLayout(0, 4));
        left.add(row1, BorderLayout.NORTH);
        left.add(row2, BorderLayout.SOUTH);

        JPanel bar = new JPanel(new BorderLayout(8, 0));
        bar.add(left, BorderLayout.WEST);
        lblStatus.setHorizontalAlignment(SwingConstants.RIGHT);
        bar.add(lblStatus, BorderLayout.EAST);
        return bar;
    }

    private JTabbedPane buildTabs() {
        tabs.addTab("Top N theo GPA", tablePanel(tblTop,
                note("GPA học kỳ (BR-12, BR-13); bằng GPA thì xếp theo mã sinh viên. Sinh viên chưa có điểm không xếp hạng.")));
        tblRanks.setAutoCreateRowSorter(false); // giữ thứ tự Xuất sắc → Yếu
        tabs.addTab("Phân bố xếp loại", tablePanel(tblRanks,
                note("Số sinh viên theo xếp loại GPA học kỳ (mục 5.3). Tỉ lệ tính trên số sinh viên đã có GPA.")));

        JPanel sectionTop = new JPanel(new BorderLayout(8, 0));
        sectionTop.add(chkByCourse, BorderLayout.WEST);
        sectionTop.add(note("Theo lớp học phần của học kỳ (không áp dụng lọc lớp sinh hoạt). "
                + "Tỉ lệ đạt và điểm TB tính trên số sinh viên đã có điểm tổng kết (BR-11)."), BorderLayout.CENTER);
        tabs.addTab("Đạt / trượt", tablePanel(tblSections, sectionTop));

        lblWarningNote.setBorder(BorderFactory.createEmptyBorder(2, 4, 4, 4));
        tabs.addTab("Cảnh báo học vụ", tablePanel(tblWarnings, lblWarningNote));
        return tabs;
    }

    private static JLabel note(String text) {
        JLabel label = new JLabel(text);
        label.setBorder(BorderFactory.createEmptyBorder(2, 4, 4, 4));
        return label;
    }

    private static JPanel tablePanel(JTable table, JComponent top) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    /** Gắn model cho 4 bảng; gọi một lần từ Controller. */
    public void setTableModels(StudentGpaTableModel topModel, RankDistributionTableModel rankModel,
                               SectionStatsTableModel sectionModel, StudentGpaTableModel warningModel) {
        setupStudentTable(tblTop, topModel);
        setupStudentTable(tblWarnings, warningModel);

        tblRanks.setModel(rankModel);
        tblRanks.setRowSorter(null); // createTable đã gắn sorter; bỏ để giữ thứ tự Xuất sắc → Yếu
        UiStyles.setColumnWidths(tblRanks, 160, 160, 120, 120);
        UiStyles.centerColumns(tblRanks, RankDistributionTableModel.COL_RANGE, RankDistributionTableModel.COL_COUNT);
        decimalColumns(tblRanks, RankDistributionTableModel.COL_PERCENT);

        tblSections.setModel(sectionModel);
        UiStyles.setColumnWidths(tblSections, 100, 210, 60, 60, 70, 55, 55, 95, 75);
        int[] centered = new int[sectionModel.getColumnCount() - 4];
        int k = 0;
        for (int c = SectionStatsTableModel.COL_SECTIONS; c < sectionModel.getColumnCount(); c++) {
            if (c != SectionStatsTableModel.COL_PASS_RATE && c != SectionStatsTableModel.COL_AVERAGE) {
                centered[k++] = c;
            }
        }
        UiStyles.centerColumns(tblSections, centered);
        decimalColumns(tblSections, SectionStatsTableModel.COL_PASS_RATE, SectionStatsTableModel.COL_AVERAGE);
    }

    private static void setupStudentTable(JTable table, StudentGpaTableModel model) {
        table.setModel(model);
        UiStyles.setColumnWidths(table, 45, 100, 190, 100, 90, 85, 70, 90, 100);
        UiStyles.centerColumns(table, StudentGpaTableModel.COL_STT, StudentGpaTableModel.COL_STUDENT_CODE,
                StudentGpaTableModel.COL_CLASS, StudentGpaTableModel.COL_STATUS,
                StudentGpaTableModel.COL_REGISTERED, StudentGpaTableModel.COL_PASSED,
                StudentGpaTableModel.COL_RANK);
        decimalColumns(table, StudentGpaTableModel.COL_GPA);
    }

    /**
     * Hiện cột {@link BigDecimal} dạng "3.50", căn giữa; null thành "–" (BR-13: không hiện 0).
     * Không dùng renderer số mặc định của Swing vì nó định dạng theo ngôn ngữ máy ("3,5").
     */
    private static void decimalColumns(JTable table, int... columnIndexes) {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                setText(formatDecimal(value));
            }
        };
        renderer.setHorizontalAlignment(SwingConstants.CENTER);
        for (int i : columnIndexes) {
            table.getColumnModel().getColumn(i).setCellRenderer(renderer);
        }
    }

    /** "3.50" cho BigDecimal, "–" cho null. */
    public static String formatDecimal(Object value) {
        return value instanceof BigDecimal d ? d.toPlainString() : "–";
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

    /** Nạp lại combo lớp sinh hoạt ("Tất cả lớp" đứng đầu), giữ lớp đang chọn nếu còn. */
    public void setClassNames(List<String> classNames, String selected) {
        cboClass.removeAllItems();
        cboClass.addItem(ALL_CLASSES);
        for (String name : classNames) {
            cboClass.addItem(name);
        }
        cboClass.setSelectedItem(selected != null && classNames.contains(selected) ? selected : ALL_CLASSES);
    }

    public Semester getSelectedSemester() {
        return (Semester) cboSemester.getSelectedItem();
    }

    /** @return lớp sinh hoạt đang chọn, null nếu chọn "Tất cả lớp" */
    public String getSelectedClassName() {
        Object selected = cboClass.getSelectedItem();
        return selected == null || ALL_CLASSES.equals(selected) ? null : selected.toString();
    }

    public void setStatus(String text) {
        lblStatus.setText(text == null || text.isEmpty() ? " " : text);
    }

    public String getStatusText() {
        return lblStatus.getText();
    }

    /** Ghi số N lên tên tab, vd "Top 10 theo GPA". */
    public void setTopTitle(int n) {
        tabs.setTitleAt(TAB_TOP, "Top " + n + " theo GPA");
    }

    /** Ghi số sinh viên bị cảnh báo lên tên tab và dòng mô tả ngưỡng. */
    public void setWarningInfo(BigDecimal threshold, int count) {
        tabs.setTitleAt(TAB_WARNINGS, "Cảnh báo học vụ (" + count + ")");
        lblWarningNote.setText("Sinh viên có GPA học kỳ nhỏ hơn " + threshold.toPlainString()
                + " (mục 3.5; GPA đúng bằng ngưỡng không bị cảnh báo). Sinh viên chưa có điểm không xét.");
    }

    public String getTabTitle(int index) {
        return tabs.getTitleAt(index);
    }

    public JComboBox<Semester> getCboSemester() { return cboSemester; }
    public JComboBox<String> getCboClass() { return cboClass; }
    public JSpinner getSpnTopN() { return spnTopN; }
    public JTextField getTxtThreshold() { return txtThreshold; }
    public JButton getBtnApply() { return btnApply; }
    public JButton getBtnRefresh() { return btnRefresh; }
    public JCheckBox getChkByCourse() { return chkByCourse; }
    public JTabbedPane getTabs() { return tabs; }
    public JTable getTblTop() { return tblTop; }
    public JTable getTblRanks() { return tblRanks; }
    public JTable getTblSections() { return tblSections; }
    public JTable getTblWarnings() { return tblWarnings; }
}
