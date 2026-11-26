package com.qlhp.student.controller;

import com.qlhp.common.ApiResponse;
import com.qlhp.student.service.StudentNotificationService;
import com.qlhp.teacher.dto.TeacherDtos.NotificationItem;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/student/notifications")
@PreAuthorize("hasRole('STUDENT')")
public class StudentNotificationController {
    private final StudentNotificationService service;

    public StudentNotificationController(StudentNotificationService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<NotificationItem>>> list(Principal principal,
            @RequestParam(defaultValue = "ALL") String status) {
        return ResponseEntity.ok(ApiResponse.success("Thông báo của bạn", service.getNotifications(principal.getName(), status)));
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<ApiResponse<Void>> markRead(Principal principal, @PathVariable long notificationId) {
        service.markRead(principal.getName(), notificationId);
        return ResponseEntity.ok(ApiResponse.success("Đã đánh dấu thông báo đã đọc.", null));
    }

    @PostMapping("/read-all")
    public ResponseEntity<ApiResponse<Integer>> markAllRead(Principal principal) {
        int count = service.markAllRead(principal.getName());
        return ResponseEntity.ok(ApiResponse.success("Đã đánh dấu " + count + " thông báo đã đọc.", count));
    }
}
