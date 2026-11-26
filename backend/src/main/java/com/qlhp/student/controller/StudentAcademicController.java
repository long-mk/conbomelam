package com.qlhp.student.controller;

import com.qlhp.common.ApiResponse;
import com.qlhp.student.service.StudentAcademicService;
import com.qlhp.teacher.dto.TeacherDtos.AcademicSummary;
import com.qlhp.teacher.dto.TeacherDtos.GradeHistory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/student/academic-history")
@PreAuthorize("hasRole('STUDENT')")
public class StudentAcademicController {
    private final StudentAcademicService service;
    public StudentAcademicController(StudentAcademicService service){this.service=service;}
    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<AcademicSummary>> summary(Principal principal){return ResponseEntity.ok(ApiResponse.success("Tổng hợp kết quả học tập",service.getSummary(principal.getName())));}
    @GetMapping
    public ResponseEntity<ApiResponse<List<GradeHistory>>> history(Principal principal){return ResponseEntity.ok(ApiResponse.success("Lịch sử học tập",service.getHistory(principal.getName())));}
}
