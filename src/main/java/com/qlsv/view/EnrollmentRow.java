package com.qlsv.view;

import com.qlsv.model.ClassSection;
import com.qlsv.model.Schedule;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Một dòng của bảng lớp học phần ở tab Đăng ký: lớp, các buổi học, sĩ số hiện tại và
 * (với bảng "Lớp đã đăng ký") id lượt đăng ký để hủy.
 *
 * @param section       lớp học phần (đã nạp học phần để lấy tên, tín chỉ)
 * @param schedules     các buổi học của lớp
 * @param enrolledCount số sinh viên đã đăng ký lớp
 * @param enrollmentId  id lượt đăng ký của sinh viên đang chọn, null nếu chưa đăng ký lớp này
 * @param graded        lượt đăng ký đã có ít nhất một điểm thành phần (không được hủy, BR-15)
 */
public record EnrollmentRow(ClassSection section, List<Schedule> schedules, int enrolledCount,
                            Integer enrollmentId, boolean graded) {

    /**
     * Sĩ số hiển thị dạng "35/40" nhưng so sánh theo số đã đăng ký (rồi sĩ số tối đa), để sắp xếp
     * cột không theo chữ ("10/40" phải đứng sau "2/40").
     */
    public record Seats(int enrolled, int max) implements Comparable<Seats> {
        @Override
        public int compareTo(Seats other) {
            int byEnrolled = Integer.compare(enrolled, other.enrolled);
            return byEnrolled != 0 ? byEnrolled : Integer.compare(max, other.max);
        }

        @Override
        public String toString() {
            return enrolled + "/" + max;
        }
    }

    public EnrollmentRow {
        schedules = schedules == null ? List.of() : List.copyOf(schedules);
    }

    /** Dòng của lớp chưa đăng ký. */
    public EnrollmentRow(ClassSection section, List<Schedule> schedules, int enrolledCount) {
        this(section, schedules, enrolledCount, null, false);
    }

    public int credits() {
        return section.getCourse() != null ? section.getCourse().getCredits() : 0;
    }

    /** Dạng "Thứ 2 (1–3); Thứ 4 (4–6)", hoặc "Chưa xếp lịch" nếu lớp chưa có buổi học. */
    public String scheduleText() {
        if (schedules.isEmpty()) {
            return "Chưa xếp lịch";
        }
        return schedules.stream()
                .map(s -> Schedule.dayLabel(s.getDayOfWeek()) + " ("
                        + (s.getStartPeriod() == s.getEndPeriod()
                                ? String.valueOf(s.getStartPeriod())
                                : s.getStartPeriod() + "–" + s.getEndPeriod())
                        + ")")
                .collect(Collectors.joining("; "));
    }

    public Seats seats() {
        return new Seats(enrolledCount, section.getMaxStudents());
    }

    /** Dạng "35/40". */
    public String seatText() {
        return seats().toString();
    }

    public boolean isFull() {
        return enrolledCount >= section.getMaxStudents();
    }
}
