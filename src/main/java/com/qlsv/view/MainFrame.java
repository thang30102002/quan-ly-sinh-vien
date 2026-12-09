package com.qlsv.view;

import com.qlsv.controller.ClassSectionController;
import com.qlsv.controller.CourseController;
import com.qlsv.controller.EnrollmentController;
import com.qlsv.controller.GradeController;
import com.qlsv.controller.ReportController;
import com.qlsv.controller.SemesterController;
import com.qlsv.controller.StudentController;
import com.qlsv.controller.TranscriptController;
import com.qlsv.model.User;
import com.qlsv.service.ClassSectionService;
import com.qlsv.service.CourseService;
import com.qlsv.service.EnrollmentService;
import com.qlsv.service.GradeService;
import com.qlsv.service.ReportService;
import com.qlsv.service.ScheduleService;
import com.qlsv.service.SemesterService;
import com.qlsv.service.StudentService;
import com.qlsv.service.TranscriptService;

import java.awt.BorderLayout;
import java.awt.Dimension;

import javax.swing.JFrame;
import javax.swing.JTabbedPane;

/**
 * Cửa sổ chính, mỗi chức năng là một tab. Chỉ mở sau khi đăng nhập (UC01).
 * Chưa phân quyền theo vai trò (#74): tài khoản nào cũng thấy đủ các tab và nút.
 */
public class MainFrame extends JFrame {

    static final String APP_TITLE = "Quản lý Sinh viên & Điểm số";

    /** @param currentUser tài khoản vừa đăng nhập, hiện trên thanh tiêu đề */
    public MainFrame(User currentUser) {
        super(titleFor(currentUser));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        CourseService courseService = new CourseService();
        SemesterService semesterService = new SemesterService();
        StudentService studentService = new StudentService();
        ClassSectionService sectionService = new ClassSectionService();
        ScheduleService scheduleService = new ScheduleService();

        StudentPanel studentPanel = new StudentPanel();
        StudentController studentController = new StudentController(studentPanel, studentService);

        CoursePanel coursePanel = new CoursePanel();
        CourseController courseController = new CourseController(coursePanel, courseService);

        SemesterPanel semesterPanel = new SemesterPanel();
        SemesterController semesterController = new SemesterController(semesterPanel, semesterService);

        ClassSectionPanel sectionPanel = new ClassSectionPanel();
        ClassSectionController sectionController = new ClassSectionController(sectionPanel,
                semesterService, courseService, sectionService, scheduleService);

        EnrollmentPanel enrollmentPanel = new EnrollmentPanel();
        EnrollmentController enrollmentController = new EnrollmentController(enrollmentPanel,
                semesterService, studentService, sectionService, scheduleService, new EnrollmentService());

        GradePanel gradePanel = new GradePanel();
        GradeController gradeController = new GradeController(
                gradePanel, semesterService, sectionService, new GradeService());

        TranscriptPanel transcriptPanel = new TranscriptPanel();
        TranscriptController transcriptController = new TranscriptController(transcriptPanel,
                studentService, new TranscriptService());

        ReportPanel reportPanel = new ReportPanel();
        ReportController reportController = new ReportController(reportPanel, semesterService,
                new ReportService());

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Sinh viên", studentPanel);
        tabs.addTab("Học phần", coursePanel);
        tabs.addTab("Học kỳ", semesterPanel);
        tabs.addTab("Lớp học phần", sectionPanel);
        tabs.addTab("Đăng ký", enrollmentPanel);
        tabs.addTab("Nhập điểm", gradePanel);
        tabs.addTab("Bảng điểm", transcriptPanel);
        tabs.addTab("Báo cáo", reportPanel);
        add(tabs, BorderLayout.CENTER);

        // Học phần, học kỳ, sinh viên, lớp có thể vừa đổi ở tab khác nên nạp lại khi mở tab
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedComponent() == sectionPanel) {
                sectionController.reloadLookups();
            } else if (tabs.getSelectedComponent() == enrollmentPanel) {
                enrollmentController.reloadLookups();
            } else if (tabs.getSelectedComponent() == gradePanel) {
                gradeController.onTabSelected();
            } else if (tabs.getSelectedComponent() == transcriptPanel) {
                // điểm có thể vừa nhập ở tab Nhập điểm
                transcriptController.reloadLookups();
            } else if (tabs.getSelectedComponent() == reportPanel) {
                // điểm, đăng ký có thể vừa đổi ở tab khác
                reportController.reloadLookups();
            }
        });

        setMinimumSize(new Dimension(1100, 600));
        setSize(1320, 720);
        setLocationRelativeTo(null);

        studentController.loadStudents();
        courseController.loadCourses();
        semesterController.loadSemesters();
    }

    /** "Quản lý Sinh viên & Điểm số - admin (Giáo vụ)". */
    static String titleFor(User user) {
        return user == null ? APP_TITLE : APP_TITLE + " - " + user;
    }
}
