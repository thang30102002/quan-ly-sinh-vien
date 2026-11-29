package com.qlsv.view;

import com.qlsv.model.Schedule;
import com.qlsv.service.ScheduleService;

import java.util.Arrays;
import java.util.List;

import javax.swing.table.AbstractTableModel;

/**
 * Lưới thời khóa biểu tuần của một sinh viên: mỗi dòng là một tiết (1–12), cột đầu là số tiết,
 * các cột sau là Thứ 2 … Chủ nhật. Ô có học ghi mã lớp và phòng, ô trống là chuỗi rỗng.
 */
public class TimetableTableModel extends AbstractTableModel {

    public static final int COL_PERIOD = 0;
    private static final int PERIODS = ScheduleService.MAX_PERIOD - ScheduleService.MIN_PERIOD + 1;
    private static final int DAYS = ScheduleService.MAX_DAY - ScheduleService.MIN_DAY + 1;

    private final String[][] cells = new String[PERIODS][DAYS];

    public TimetableTableModel() {
        clear();
    }

    /** Thay toàn bộ lưới bằng các buổi học này; {@code getSection()} của buổi học nên có mã lớp. */
    public void setSchedules(List<Schedule> schedules) {
        clear();
        if (schedules != null) {
            for (Schedule s : schedules) {
                place(s);
            }
        }
        fireTableDataChanged();
    }

    private void clear() {
        for (String[] row : cells) {
            Arrays.fill(row, "");
        }
    }

    private void place(Schedule s) {
        int day = s.getDayOfWeek() - ScheduleService.MIN_DAY;
        if (day < 0 || day >= DAYS) {
            return;
        }
        String label = label(s);
        int from = Math.max(s.getStartPeriod(), ScheduleService.MIN_PERIOD);
        int to = Math.min(s.getEndPeriod(), ScheduleService.MAX_PERIOD);
        for (int period = from; period <= to; period++) {
            int row = period - ScheduleService.MIN_PERIOD;
            // BR-22 không cho trùng lịch, nhưng nếu dữ liệu cũ có trùng thì vẫn hiện đủ cả hai lớp
            cells[row][day] = cells[row][day].isEmpty() ? label : cells[row][day] + " / " + label;
        }
    }

    private static String label(Schedule s) {
        String code = s.getSection() != null && s.getSection().getSectionCode() != null
                ? s.getSection().getSectionCode() : "?";
        return s.getRoom() != null && !s.getRoom().isBlank() ? code + " (" + s.getRoom() + ")" : code;
    }

    /** @return nội dung ô của tiết {@code period} (1–12), thứ {@code dayOfWeek} (2–8) */
    public String cellAt(int period, int dayOfWeek) {
        return cells[period - ScheduleService.MIN_PERIOD][dayOfWeek - ScheduleService.MIN_DAY];
    }

    @Override
    public int getRowCount() {
        return PERIODS;
    }

    @Override
    public int getColumnCount() {
        return DAYS + 1;
    }

    @Override
    public String getColumnName(int column) {
        return column == COL_PERIOD ? "Tiết" : Schedule.dayLabel(column - 1 + ScheduleService.MIN_DAY);
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return column == COL_PERIOD ? Integer.class : String.class;
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        return false;
    }

    @Override
    public Object getValueAt(int row, int column) {
        return column == COL_PERIOD ? row + ScheduleService.MIN_PERIOD : cells[row][column - 1];
    }
}
