package com.qlsv.service;

import com.qlsv.exception.ValidationException;
import com.qlsv.model.Enrollment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Tính điểm tổng kết, quy đổi điểm chữ / hệ 4 và tính GPA (BR-08, BR-09, BR-10, BR-13).
 * Không dùng CSDL. Mọi phép tính dùng {@link BigDecimal} và làm tròn nửa lên, để khớp với
 * ROUND của PostgreSQL trong các CHECK của bảng enrollments.
 *
 * <p>{@code null} nghĩa là "chưa có điểm", không được thay bằng 0.
 */
public final class GpaCalculator {

    private static final BigDecimal MIN_SCORE = BigDecimal.ZERO;
    private static final BigDecimal MAX_SCORE = BigDecimal.TEN;

    private static final BigDecimal ATTENDANCE_WEIGHT = new BigDecimal("0.1");
    private static final BigDecimal MIDTERM_WEIGHT = new BigDecimal("0.3");
    private static final BigDecimal FINAL_WEIGHT = new BigDecimal("0.6");

    private static final int SCORE_SCALE = 1;
    private static final int GPA_SCALE = 2;

    /** Bảng quy đổi BR-10 (mục 5.2 docs/yeu-cau.md), xếp từ mốc cao xuống thấp. */
    private enum Grade {
        A("8.5", "A", "4.0"),
        B_PLUS("8.0", "B+", "3.5"),
        B("7.0", "B", "3.0"),
        C_PLUS("6.5", "C+", "2.5"),
        C("5.5", "C", "2.0"),
        D_PLUS("5.0", "D+", "1.5"),
        D("4.0", "D", "1.0"),
        F("0.0", "F", "0.0");

        private final BigDecimal minTotal;
        private final String letter;
        private final BigDecimal gpa4;

        Grade(String minTotal, String letter, String gpa4) {
            this.minTotal = new BigDecimal(minTotal);
            this.letter = letter;
            this.gpa4 = new BigDecimal(gpa4);
        }
    }

    private GpaCalculator() {
    }

    /**
     * BR-09: điểm tổng kết = chuyên cần × 10% + giữa kỳ × 30% + cuối kỳ × 60%,
     * làm tròn 1 chữ số thập phân.
     *
     * @return điểm tổng kết, hoặc null nếu chưa đủ 3 điểm thành phần
     * @throws ValidationException nếu một điểm đã nhập nằm ngoài 0–10 hoặc có hơn 1 chữ số
     *                             thập phân (BR-08), kể cả khi các điểm khác còn thiếu
     */
    public static BigDecimal calcTotal(BigDecimal attendance, BigDecimal midterm, BigDecimal finalExam) {
        requireComponentScore("Điểm chuyên cần", attendance);
        requireComponentScore("Điểm giữa kỳ", midterm);
        requireComponentScore("Điểm cuối kỳ", finalExam);
        if (attendance == null || midterm == null || finalExam == null) {
            return null;
        }
        // Chỉ làm tròn một lần ở cuối; làm tròn từng phần sẽ sai (vd 3.5/4/4 → 3.95 → 4.0)
        return attendance.multiply(ATTENDANCE_WEIGHT)
                .add(midterm.multiply(MIDTERM_WEIGHT))
                .add(finalExam.multiply(FINAL_WEIGHT))
                .setScale(SCORE_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * BR-10: điểm chữ (A, B+, B, C+, C, D+, D, F) của điểm tổng kết sau khi làm tròn 1 chữ số.
     *
     * @return điểm chữ, hoặc null nếu chưa có điểm tổng kết
     * @throws ValidationException nếu điểm tổng kết nằm ngoài 0–10
     */
    public static String toLetter(BigDecimal total) {
        return total == null ? null : gradeOf(total).letter;
    }

    /**
     * BR-10: điểm hệ 4 (4.0 … 0.0) của điểm tổng kết sau khi làm tròn 1 chữ số.
     *
     * @return điểm hệ 4, hoặc null nếu chưa có điểm tổng kết
     * @throws ValidationException nếu điểm tổng kết nằm ngoài 0–10
     */
    public static BigDecimal toGpa4(BigDecimal total) {
        return total == null ? null : gradeOf(total).gpa4;
    }

    /**
     * BR-13: GPA = Σ(điểm hệ 4 × số tín chỉ) / Σ số tín chỉ, làm tròn 2 chữ số thập phân.
     * Điểm F vẫn được tính với hệ 4 bằng 0; lượt đăng ký chưa có điểm tổng kết thì bỏ qua.
     * Điểm hệ 4 luôn quy đổi từ {@code total}, không đọc {@code gpa4} đã lưu.
     *
     * <p>Hàm tính mọi lượt trong danh sách. Với GPA tích lũy, nơi gọi phải tự lọc để mỗi
     * học phần chỉ còn lần học có điểm cao nhất (BR-12) trước khi gọi.
     *
     * @param enrollments các lượt đăng ký; lượt có điểm tổng kết phải kèm lớp và học phần
     *                    để lấy số tín chỉ
     * @return GPA, hoặc null nếu chưa có học phần nào có điểm (không trả về 0)
     */
    public static BigDecimal calcGpa(List<Enrollment> enrollments) {
        if (enrollments == null) {
            return null;
        }
        BigDecimal weightedSum = BigDecimal.ZERO;
        int totalCredits = 0;
        for (Enrollment enrollment : enrollments) {
            BigDecimal gpa4 = toGpa4(enrollment.getTotal());
            if (gpa4 == null) {
                continue;
            }
            int credits = enrollment.getSection().getCourse().getCredits();
            weightedSum = weightedSum.add(gpa4.multiply(BigDecimal.valueOf(credits)));
            totalCredits += credits;
        }
        if (totalCredits == 0) {
            return null;
        }
        return weightedSum.divide(BigDecimal.valueOf(totalCredits), GPA_SCALE, RoundingMode.HALF_UP);
    }

    private static Grade gradeOf(BigDecimal total) {
        // Kiểm tra trước khi làm tròn, nếu không 10.04 và -0.04 sẽ lọt
        requireInRange("Điểm tổng kết", total, "BR-10");
        BigDecimal rounded = total.setScale(SCORE_SCALE, RoundingMode.HALF_UP);
        for (Grade grade : Grade.values()) {
            // compareTo chứ không equals: 8.5 và 8.50 là cùng một điểm
            if (rounded.compareTo(grade.minTotal) >= 0) {
                return grade;
            }
        }
        return Grade.F;
    }

    private static void requireComponentScore(String label, BigDecimal score) {
        if (score == null) {
            return;
        }
        requireInRange(label, score, "BR-08");
        // 8.50 vẫn hợp lệ vì chỉ thừa số 0 ở cuối
        if (score.stripTrailingZeros().scale() > SCORE_SCALE) {
            throw new ValidationException(label + " chỉ được có tối đa 1 chữ số thập phân (BR-08)");
        }
    }

    private static void requireInRange(String label, BigDecimal score, String rule) {
        if (score.compareTo(MIN_SCORE) < 0 || score.compareTo(MAX_SCORE) > 0) {
            throw new ValidationException(label + " phải từ 0 đến 10 (" + rule + ")");
        }
    }
}
