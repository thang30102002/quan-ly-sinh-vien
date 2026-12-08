package com.qlsv.testutil;

import com.qlsv.model.ClassSection;
import com.qlsv.model.Course;
import com.qlsv.model.Enrollment;
import com.qlsv.model.Semester;
import com.qlsv.model.Student;
import com.qlsv.model.StudentStatus;
import com.qlsv.service.GpaCalculator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dữ liệu học kỳ 2025-2 trong database/seed.sql để đối chiếu báo cáo (#16) mà không cần CSDL
 * (qlsv_test chỉ có bảng). Mỗi dòng của {@link #ROWS} là một lượt đăng ký: mã SV, lớp sinh hoạt,
 * trạng thái, mã lớp học phần, số tín chỉ, điểm tổng kết ("-" nếu chưa có), lấy đúng từ seed.sql.
 */
public final class SeedReportData {

    public static final Semester HK_2025_2 = new Semester(1, "2025-2", "Học kỳ 2 năm học 2025–2026",
            LocalDate.of(2026, 1, 12), LocalDate.of(2026, 5, 31), false);

    private static final String ROWS = """
            SV2024001 CNTT-K24A STUDYING ENG101-01 2 8.5
            SV2024001 CNTT-K24A STUDYING IT101-01 3 6.9
            SV2024001 CNTT-K24A STUDYING MATH101-01 4 8.6
            SV2024002 CNTT-K24A STUDYING IT101-01 3 4.0
            SV2024002 CNTT-K24A STUDYING MATH101-01 4 8.5
            SV2024003 CNTT-K24A STUDYING IT101-01 3 2.6
            SV2024003 CNTT-K24A STUDYING MATH102-01 3 6.7
            SV2024003 CNTT-K24A STUDYING PE101-01 1 9.1
            SV2024004 CNTT-K24A STUDYING ENG101-01 2 7.0
            SV2024004 CNTT-K24A STUDYING IT101-01 3 8.1
            SV2024004 CNTT-K24A STUDYING PHY101-01 3 5.4
            SV2024005 CNTT-K24B STUDYING IT101-01 3 7.3
            SV2024005 CNTT-K24B STUDYING MATH101-01 4 3.4
            SV2024006 CNTT-K24B STUDYING IT101-01 3 9.4
            SV2024006 CNTT-K24B STUDYING MATH102-01 3 6.0
            SV2024007 CNTT-K24B STUDYING PE101-01 1 -
            SV2024007 CNTT-K24B STUDYING PHY101-01 3 4.6
            SV2024009 CNTT-K24B DROPPED IT101-01 3 1.7
            SV2025001 CNTT-K25A STUDYING ENG101-01 2 8.7
            SV2025001 CNTT-K25A STUDYING MATH101-01 4 7.6
            SV2025002 CNTT-K25A STUDYING MATH101-01 4 5.0
            SV2025002 CNTT-K25A STUDYING PE101-01 1 8.0
            """;

    private final Map<String, Student> students = new LinkedHashMap<>();
    private final Map<String, ClassSection> sections = new LinkedHashMap<>();
    private final List<Enrollment> enrollments = new ArrayList<>();

    public SeedReportData() {
        int enrollmentId = 1;
        for (String line : ROWS.strip().split("\n")) {
            String[] f = line.trim().split("\\s+");
            Student student = students.computeIfAbsent(f[0], code -> new Student(students.size() + 1, code,
                    "Sinh viên " + code, LocalDate.of(2006, 1, 1), null, null, null, f[1],
                    2000 + Integer.parseInt(code.substring(4, 6)), StudentStatus.valueOf(f[2])));
            ClassSection section = sections.computeIfAbsent(f[3], code -> {
                String courseCode = code.substring(0, code.indexOf('-'));
                Course course = new Course(sections.size() + 1, courseCode, "Học phần " + courseCode,
                        Integer.parseInt(f[4]), null);
                return new ClassSection(sections.size() + 1, code, course, HK_2025_2, null, 40);
            });
            BigDecimal total = "-".equals(f[5]) ? null : new BigDecimal(f[5]);
            enrollments.add(new Enrollment(enrollmentId++, student, section, null, null, null, null, total,
                    total != null ? GpaCalculator.toLetter(total) : null,
                    total != null ? GpaCalculator.toGpa4(total) : null));
        }
    }

    public List<Enrollment> enrollments() {
        return List.copyOf(enrollments);
    }

    public List<ClassSection> sections() {
        return new ArrayList<>(sections.values());
    }
}
