package com.qlsv.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.qlsv.model.AcademicRank;
import com.qlsv.service.RankCount;
import com.qlsv.service.ReportService;
import com.qlsv.service.SectionStats;
import com.qlsv.service.StudentGpa;
import com.qlsv.testutil.SeedReportData;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Các bảng của tab Báo cáo (#16): giá trị từng cột, ô trống khi chưa có điểm (BR-13), khoảng GPA
 * từng mức xếp loại (mục 5.3).
 */
class ReportTableModelsTest {

    private final SeedReportData seed = new SeedReportData();

    @Test
    void studentGpa_cotSttLaThuHang_vaCotGpaLaBigDecimal() {
        StudentGpaTableModel model = new StudentGpaTableModel();
        List<StudentGpa> top = ReportService.topByGpa(ReportService.semesterGpas(seed.enrollments(), null), 3);
        model.setItems(top);

        assertEquals(3, model.getRowCount());
        assertEquals(1, model.getValueAt(0, StudentGpaTableModel.COL_STT));
        assertEquals(3, model.getValueAt(2, StudentGpaTableModel.COL_STT));
        assertEquals("SV2024001", model.getValueAt(0, StudentGpaTableModel.COL_STUDENT_CODE));
        assertEquals("CNTT-K24A", model.getValueAt(0, StudentGpaTableModel.COL_CLASS));
        assertEquals("Đang học", model.getValueAt(0, StudentGpaTableModel.COL_STATUS));
        assertEquals(9, model.getValueAt(0, StudentGpaTableModel.COL_REGISTERED));
        assertEquals(9, model.getValueAt(0, StudentGpaTableModel.COL_PASSED));
        assertEquals(new BigDecimal("3.50"), model.getValueAt(0, StudentGpaTableModel.COL_GPA));
        assertEquals("Giỏi", model.getValueAt(0, StudentGpaTableModel.COL_RANK));
        assertEquals(BigDecimal.class, model.getColumnClass(StudentGpaTableModel.COL_GPA));
    }

    @Test
    void studentGpa_chuaCoDiem_gpaNullXepLoaiGachNgang_BR13() {
        StudentGpaTableModel model = new StudentGpaTableModel();
        model.setItems(List.of(new StudentGpa(seed.enrollments().get(0).getStudent(), null, 3, 0, null)));

        assertNull(model.getValueAt(0, StudentGpaTableModel.COL_GPA));
        assertEquals("–", model.getValueAt(0, StudentGpaTableModel.COL_RANK));
        assertEquals("–", ReportPanel.formatDecimal(null));
        assertEquals("3.50", ReportPanel.formatDecimal(new BigDecimal("3.50")));
    }

    @Test
    void phanBoXepLoai_khoangGpaTheoMuc53() {
        assertEquals("3.60 – 4.00", RankDistributionTableModel.rangeOf(AcademicRank.EXCELLENT));
        assertEquals("3.20 – 3.59", RankDistributionTableModel.rangeOf(AcademicRank.GOOD));
        assertEquals("2.50 – 3.19", RankDistributionTableModel.rangeOf(AcademicRank.FAIR));
        assertEquals("2.00 – 2.49", RankDistributionTableModel.rangeOf(AcademicRank.AVERAGE));
        assertEquals("< 2.00", RankDistributionTableModel.rangeOf(AcademicRank.WEAK));
        assertEquals("–", RankDistributionTableModel.rangeOf(null));
    }

    @Test
    void phanBoXepLoai_dongChuaCoDiem() {
        RankDistributionTableModel model = new RankDistributionTableModel();
        model.setItems(List.of(new RankCount(AcademicRank.GOOD, 2, new BigDecimal("20.0")),
                new RankCount(null, 4, null)));

        assertEquals("Giỏi", model.getValueAt(0, RankDistributionTableModel.COL_RANK));
        assertEquals(2, model.getValueAt(0, RankDistributionTableModel.COL_COUNT));
        assertEquals(new BigDecimal("20.0"), model.getValueAt(0, RankDistributionTableModel.COL_PERCENT));
        assertEquals(RankDistributionTableModel.NO_GRADE, model.getValueAt(1, RankDistributionTableModel.COL_RANK));
        assertEquals(4, model.getValueAt(1, RankDistributionTableModel.COL_COUNT));
        assertNull(model.getValueAt(1, RankDistributionTableModel.COL_PERCENT));
    }

    @Test
    void datTruot_cotCoDinhVaCotDiemChuTheoThuTuAdenF() {
        SectionStatsTableModel model = new SectionStatsTableModel();
        List<SectionStats> stats = ReportService.sectionStats(seed.sections(), seed.enrollments());
        model.setItems(stats);

        assertEquals(SectionStatsTableModel.COL_FIRST_LETTER + 8, model.getColumnCount());
        assertEquals("A", model.getColumnName(SectionStatsTableModel.COL_FIRST_LETTER));
        assertEquals("F", model.getColumnName(SectionStatsTableModel.COL_FIRST_LETTER + 7));

        int it101 = 1;
        assertEquals("IT101-01", model.getValueAt(it101, SectionStatsTableModel.COL_CODE));
        assertEquals(1, model.getValueAt(it101, SectionStatsTableModel.COL_SECTIONS));
        assertEquals(7, model.getValueAt(it101, SectionStatsTableModel.COL_ENROLLED));
        assertEquals(5, model.getValueAt(it101, SectionStatsTableModel.COL_PASSED));
        assertEquals(2, model.getValueAt(it101, SectionStatsTableModel.COL_FAILED));
        assertEquals(new BigDecimal("71.4"), model.getValueAt(it101, SectionStatsTableModel.COL_PASS_RATE));
        assertEquals(new BigDecimal("5.71"), model.getValueAt(it101, SectionStatsTableModel.COL_AVERAGE));
        assertEquals(1, model.getValueAt(it101, SectionStatsTableModel.COL_FIRST_LETTER));       // A
        assertEquals(2, model.getValueAt(it101, SectionStatsTableModel.COL_FIRST_LETTER + 7));   // F
    }
}
