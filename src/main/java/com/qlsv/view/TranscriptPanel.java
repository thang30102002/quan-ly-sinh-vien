package com.qlsv.view;

import com.qlsv.model.Student;
import com.qlsv.service.Transcript;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Giao diện bảng điểm cá nhân (UC09): chọn sinh viên ở trên, giữa là bảng điểm nhóm theo
 * học kỳ, dưới là GPA tích lũy, số tín chỉ tích lũy và xếp loại. Chỉ dựng giao diện; xử lý
 * sự kiện nằm ở {@code TranscriptController}.
 */
public class TranscriptPanel extends JPanel {

    private static final Color HEADER_BG = new Color(0xDC, 0xEB, 0xFA);
    private static final Color SUMMARY_BG = new Color(0xF3, 0xF6, 0xFA);
    private static final Color FAILED_FG = new Color(0xB4, 0x23, 0x18);

    private final JComboBox<Student> cboStudent = new JComboBox<>();
    private final JButton btnRefresh = new JButton("Làm mới");
    private final JButton btnExport = new JButton("Xuất Excel");
    private final JLabel lblStudent = new JLabel(" ");
    private final JTable tblTranscript = new JTable();
    private final JLabel lblCumulativeGpa = new JLabel(" ");
    private final JLabel lblCredits = new JLabel(" ");
    private final JLabel lblRank = new JLabel(" ");

    public TranscriptPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        add(buildTopBar(), BorderLayout.NORTH);
        add(buildTableArea(), BorderLayout.CENTER);
        add(buildSummaryBar(), BorderLayout.SOUTH);
    }

    private JPanel buildTopBar() {
        cboStudent.setPrototypeDisplayValue(new Student("SV0000000", "Nguyễn Thị Phương Thảo Nguyên",
                null, null, null, null, null, 0, null));
        cboStudent.setToolTipText("Chọn sinh viên để xem bảng điểm; gõ ký tự đầu của mã để nhảy nhanh");
        lblStudent.setFont(lblStudent.getFont().deriveFont(Font.BOLD));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row1.add(new JLabel("Sinh viên:"));
        row1.add(cboStudent);
        row1.add(btnRefresh);
        btnExport.setToolTipText("Xuất bảng điểm của sinh viên đang chọn ra file Excel (.xlsx)");
        row1.add(btnExport);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row2.add(lblStudent);

        JPanel bar = new JPanel(new BorderLayout(0, 4));
        bar.add(row1, BorderLayout.NORTH);
        bar.add(row2, BorderLayout.SOUTH);
        return bar;
    }

    private JPanel buildTableArea() {
        tblTranscript.setRowHeight(24);
        tblTranscript.setFillsViewportHeight(true);
        tblTranscript.setAutoCreateRowSorter(false); // sắp xếp sẽ phá nhóm theo học kỳ
        tblTranscript.setGridColor(new Color(0xE2, 0xE6, 0xEB));
        tblTranscript.getTableHeader().setReorderingAllowed(false);
        tblTranscript.getTableHeader().setFont(tblTranscript.getTableHeader().getFont().deriveFont(Font.BOLD));

        JPanel area = new JPanel(new BorderLayout());
        area.setBorder(BorderFactory.createTitledBorder("Bảng điểm theo học kỳ"));
        area.add(new JScrollPane(tblTranscript), BorderLayout.CENTER);
        return area;
    }

    private JPanel buildSummaryBar() {
        Font big = lblCumulativeGpa.getFont().deriveFont(Font.BOLD, lblCumulativeGpa.getFont().getSize2D() + 2f);
        for (JLabel label : new JLabel[] {lblCumulativeGpa, lblCredits, lblRank}) {
            label.setFont(big);
        }
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 24, 4));
        bar.setBorder(BorderFactory.createTitledBorder("Tích lũy (học lại tính lần điểm cao nhất)"));
        bar.add(lblCumulativeGpa);
        bar.add(lblCredits);
        bar.add(lblRank);
        setSummary(null);
        return bar;
    }

    public void setTableModel(TranscriptTableModel model) {
        tblTranscript.setModel(model);
        UiStyles.setColumnWidths(tblTranscript, 230, 260, 60, 80, 70, 70, 75, 75, 60, 100);
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                TranscriptTableModel.Kind kind = model.getItemAt(row).kind();
                setHorizontalAlignment(column <= TranscriptTableModel.COL_COURSE
                        ? SwingConstants.LEFT : SwingConstants.CENTER);
                setFont(getFont().deriveFont(kind == TranscriptTableModel.Kind.COURSE ? Font.PLAIN : Font.BOLD));
                if (!isSelected) {
                    setBackground(switch (kind) {
                        case SEMESTER_HEADER -> HEADER_BG;
                        case SEMESTER_SUMMARY -> SUMMARY_BG;
                        case COURSE -> Color.WHITE;
                    });
                    setForeground(TranscriptTableModel.FAILED.equals(value) ? FAILED_FG : table.getForeground());
                }
                return this;
            }
        };
        for (int i = 0; i < tblTranscript.getColumnCount(); i++) {
            tblTranscript.getColumnModel().getColumn(i).setCellRenderer(renderer);
        }
    }

    /** Nạp lại danh sách sinh viên, giữ sinh viên đang chọn nếu còn (so theo id). */
    public void setStudents(List<Student> students, Integer selectedId) {
        cboStudent.removeAllItems();
        for (Student s : students) {
            cboStudent.addItem(s);
            if (selectedId != null && selectedId.equals(s.getId())) {
                cboStudent.setSelectedItem(s);
            }
        }
    }

    public Student getSelectedStudent() {
        return (Student) cboStudent.getSelectedItem();
    }

    /** Hiện lớp sinh hoạt, khóa và trạng thái của sinh viên đang chọn. */
    public void setStudentInfo(Student student) {
        if (student == null) {
            lblStudent.setText("(chưa có sinh viên)");
            return;
        }
        String status = student.getStatus() != null ? student.getStatus().getLabel() : "";
        lblStudent.setText(student.getStudentCode() + " - " + student.getFullName()
                + " | Lớp " + student.getClassName() + " | Khóa " + student.getIntakeYear() + " | " + status);
    }

    /** Hiện GPA tích lũy, tín chỉ tích lũy, xếp loại; null thì để "–". */
    public void setSummary(Transcript transcript) {
        boolean hasGpa = transcript != null && transcript.cumulativeGpa() != null;
        lblCumulativeGpa.setText("GPA tích lũy: "
                + TranscriptTableModel.formatGpa(transcript != null ? transcript.cumulativeGpa() : null));
        lblCredits.setText("Tín chỉ tích lũy: " + (transcript != null ? transcript.accumulatedCredits() : "–"));
        lblRank.setText("Xếp loại: " + (hasGpa ? transcript.rank().getLabel() : "–"));
    }

    public String getCumulativeGpaText() { return lblCumulativeGpa.getText(); }
    public String getCreditsText() { return lblCredits.getText(); }
    public String getRankText() { return lblRank.getText(); }
    public String getStudentText() { return lblStudent.getText(); }

    public JComboBox<Student> getCboStudent() { return cboStudent; }
    public JButton getBtnRefresh() { return btnRefresh; }
    public JButton getBtnExport() { return btnExport; }
    public JTable getTblTranscript() { return tblTranscript; }
}
