package com.qlhp.teacher.controller;

import com.qlhp.common.ApiResponse;
import com.qlhp.teacher.dto.TeacherDtos.LockedSectionResult;
import com.qlhp.teacher.service.TeacherService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/v1/admin/grade-locks")
@PreAuthorize("hasRole('ADMIN')")
public class AdminGradeController {
    private final TeacherService service;
    public AdminGradeController(TeacherService service) { this.service = service; }

    @GetMapping
    public ResponseEntity<ApiResponse<LockedSectionResult>> lockedSections(@RequestParam(required = false) Integer semesterId) {
        return ResponseEntity.ok(ApiResponse.success("Danh sách sổ điểm đang khóa", service.getLockedSections(semesterId)));
    }

    @PostMapping("/{sectionId}/unlock")
    public ResponseEntity<ApiResponse<Void>> unlock(Principal principal, @PathVariable int sectionId, @RequestParam String reason) {
        service.unlockGrades(sectionId, principal.getName(), reason);
        return ResponseEntity.ok(ApiResponse.success("Đã mở khóa sổ điểm.", null));
    }
}
