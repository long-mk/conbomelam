package com.qlhp.teacher.controller;

import com.qlhp.common.ApiResponse;
import com.qlhp.teacher.dto.TeacherDtos.*;
import com.qlhp.teacher.service.TeacherService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/teacher")
@PreAuthorize("hasRole('TEACHER')")
public class TeacherController {
    private final TeacherService service;
    public TeacherController(TeacherService service) { this.service = service; }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<TeacherProfile>> profile(Principal p) {
        return ResponseEntity.ok(ApiResponse.success("Hồ sơ giảng viên", service.getProfile(p.getName())));
    }
    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<Void>> updateProfile(Principal p, @Valid @RequestBody ProfileUpdate update) {
        service.updateProfile(p.getName(), update);
        return ResponseEntity.ok(ApiResponse.success("Đã cập nhật hồ sơ giảng viên.", null));
    }
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<DashboardStats>> dashboard(Principal p, @RequestParam(required=false) Integer semesterId) {
        return ResponseEntity.ok(ApiResponse.success("Thống kê giảng dạy", service.getDashboardStats(p.getName(), semesterId)));
    }
    @GetMapping("/notifications")
    public ResponseEntity<ApiResponse<List<NotificationItem>>> notifications(Principal p, @RequestParam(defaultValue="ALL") String status) {
        return ResponseEntity.ok(ApiResponse.success("Thông báo giảng viên", service.getNotifications(p.getName(), status)));
    }
    @PatchMapping("/notifications/{notificationId}/read")
    public ResponseEntity<ApiResponse<Void>> markNotificationRead(Principal p, @PathVariable long notificationId) {
        service.markNotificationRead(p.getName(), notificationId);
        return ResponseEntity.ok(ApiResponse.success("Đã đánh dấu thông báo đã đọc.", null));
    }
    @PostMapping("/notifications/read-all")
    public ResponseEntity<ApiResponse<Integer>> markAllNotificationsRead(Principal p) {
        int count=service.markAllNotificationsRead(p.getName());
        return ResponseEntity.ok(ApiResponse.success("Đã đánh dấu " + count + " thông báo đã đọc.", count));
    }

    @GetMapping("/semesters")
    public ResponseEntity<ApiResponse<List<SemesterOption>>> semesters(Principal p) {
        return ResponseEntity.ok(ApiResponse.success("Danh sách học kỳ", service.getSemesters(p.getName())));
    }
    @GetMapping("/schedule")
    public ResponseEntity<ApiResponse<List<ScheduleItem>>> schedule(Principal p, @RequestParam(required=false) Integer semesterId) {
        return ResponseEntity.ok(ApiResponse.success("Lịch giảng dạy", service.getSchedule(p.getName(), semesterId)));
    }
    @GetMapping("/sections")
    public ResponseEntity<ApiResponse<List<SectionItem>>> sections(Principal p,
            @RequestParam(required=false) Integer semesterId, @RequestParam(required=false) String status,
            @RequestParam(required=false) String keyword) {
        return ResponseEntity.ok(ApiResponse.success("Lớp học phần được phân công", service.getSections(p.getName(), semesterId, status, keyword)));
    }
    @GetMapping("/sections/{sectionId}/roster")
    public ResponseEntity<ApiResponse<List<RosterItem>>> roster(Principal p, @PathVariable int sectionId) {
        return ResponseEntity.ok(ApiResponse.success("Danh sách sinh viên lớp học phần", service.getRoster(p.getName(), sectionId)));
    }
    @GetMapping("/sections/{sectionId}/grades")
    public ResponseEntity<ApiResponse<List<GradeItem>>> grades(Principal p, @PathVariable int sectionId) {
        return ResponseEntity.ok(ApiResponse.success("Bảng điểm lớp học phần", service.getGrades(p.getName(), sectionId)));
    }
    @PutMapping("/sections/{sectionId}/grades")
    public ResponseEntity<ApiResponse<Integer>> saveGrades(Principal p, @PathVariable int sectionId, @Valid @RequestBody List<@Valid GradeSave> grades) {
        int saved = service.saveGrades(p.getName(), sectionId, grades);
        return ResponseEntity.ok(ApiResponse.success("Đã lưu điểm cho " + saved + " sinh viên.", saved));
    }
    @PostMapping("/sections/{sectionId}/lock-grades")
    public ResponseEntity<ApiResponse<Void>> lockGrades(Principal p, @PathVariable int sectionId) {
        service.lockGrades(p.getName(), sectionId);
        return ResponseEntity.ok(ApiResponse.success("Đã khóa sổ điểm lớp học phần.", null));
    }
    @GetMapping("/advisor/classes")
    public ResponseEntity<ApiResponse<List<AdvisedClass>>> advisedClasses(Principal p) {
        return ResponseEntity.ok(ApiResponse.success("Lớp cố vấn", service.getAdvisedClasses(p.getName())));
    }
    @GetMapping("/advisor/classes/{classId}/students")
    public ResponseEntity<ApiResponse<List<Advisee>>> advisees(Principal p, @PathVariable int classId) {
        return ResponseEntity.ok(ApiResponse.success("Danh sách sinh viên cố vấn", service.getAdvisees(p.getName(), classId)));
    }
    @GetMapping("/advisor/classes/{classId}/students/{studentId}/history")
    public ResponseEntity<ApiResponse<List<GradeHistory>>> history(Principal p, @PathVariable int classId, @PathVariable int studentId) {
        return ResponseEntity.ok(ApiResponse.success("Lịch sử kết quả học tập", service.getStudentHistory(p.getName(), classId, studentId)));
    }
}
