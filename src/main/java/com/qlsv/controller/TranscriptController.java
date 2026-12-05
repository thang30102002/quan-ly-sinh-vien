package com.qlsv.controller;

import com.qlsv.exception.BusinessException;
import com.qlsv.model.Student;
import com.qlsv.service.StudentService;
import com.qlsv.service.Transcript;
import com.qlsv.service.TranscriptService;
import com.qlsv.view.TranscriptPanel;
import com.qlsv.view.TranscriptTableModel;

import java.util.List;
import java.util.Objects;

/**
 * Xử lý sự kiện của {@link TranscriptPanel} (UC09): chọn sinh viên thì tải bảng điểm, GPA học kỳ,
 * GPA tích lũy và xếp loại do {@link TranscriptService} tính.
 */
public class TranscriptController {

    private final TranscriptPanel view;
    private final StudentService studentService;
    private final TranscriptService transcriptService;
    private final TranscriptTableModel model = new TranscriptTableModel();
    private DialogHandler dialogs = DialogHandler.swing();

    /** Đang nạp lại combo sinh viên bằng code, bỏ qua sự kiện chọn. */
    private boolean updatingStudents;

    public TranscriptController(TranscriptPanel view, StudentService studentService,
                                TranscriptService transcriptService) {
        this.view = Objects.requireNonNull(view, "view");
        this.studentService = Objects.requireNonNull(studentService, "studentService");
        this.transcriptService = Objects.requireNonNull(transcriptService, "transcriptService");
        view.setTableModel(model);
        view.setStudentInfo(null);
        view.getCboStudent().addActionListener(e -> {
            if (!updatingStudents) {
                refresh();
            }
        });
        view.getBtnRefresh().addActionListener(e -> reloadLookups());
    }

    public void setDialogHandler(DialogHandler dialogs) {
        this.dialogs = Objects.requireNonNull(dialogs, "dialogs");
    }

    /**
     * Nạp lại danh sách sinh viên (có thể đã đổi ở tab khác), giữ sinh viên đang chọn nếu còn,
     * rồi tải lại bảng điểm (điểm có thể vừa nhập ở tab khác).
     */
    public void reloadLookups() {
        Student current = view.getSelectedStudent();
        List<Student> students;
        try {
            students = studentService.findAll();
        } catch (BusinessException ex) {
            show(null);
            dialogs.error(view, "Không tải được danh sách sinh viên.\n" + ex.getMessage());
            return;
        }
        updatingStudents = true;
        try {
            view.setStudents(students, current != null ? current.getId() : null);
        } finally {
            updatingStudents = false;
        }
        refresh();
    }

    /** Tải bảng điểm của sinh viên đang chọn; chưa chọn thì để trống. */
    public void refresh() {
        Student student = view.getSelectedStudent();
        view.setStudentInfo(student);
        if (student == null) {
            show(null);
            return;
        }
        try {
            show(transcriptService.getTranscript(student.getId()));
        } catch (BusinessException ex) {
            show(null);
            dialogs.error(view, "Không tải được bảng điểm của " + student.getStudentCode() + ".\n"
                    + ex.getMessage());
        }
    }

    private void show(Transcript transcript) {
        model.setTranscript(transcript);
        view.setSummary(transcript);
    }

    TranscriptTableModel getModel() {
        return model;
    }
}
