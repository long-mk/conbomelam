package com.qlhp.admin.controller;

import com.qlhp.admin.dto.AdminUserDtos.*;
import com.qlhp.admin.service.AdminUserService;
import com.qlhp.academic.dto.AcademicDtos.Choice;
import com.qlhp.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {
    private final AdminUserService service;
    public AdminUserController(AdminUserService service){this.service=service;}
    @GetMapping("/students") public ResponseEntity<ApiResponse<List<Person>>> students(@RequestParam(required=false) String keyword){return ResponseEntity.ok(ApiResponse.success("Danh sách hồ sơ sinh viên",service.students(keyword)));}
    @GetMapping("/teachers") public ResponseEntity<ApiResponse<List<Person>>> teachers(@RequestParam(required=false) String keyword){return ResponseEntity.ok(ApiResponse.success("Danh sách hồ sơ giảng viên",service.teachers(keyword)));}
    @GetMapping("/classes") public ResponseEntity<ApiResponse<List<Choice>>> classes(){return ResponseEntity.ok(ApiResponse.success("Danh sách lớp hành chính",service.classes()));}
    @PostMapping("/students") public ResponseEntity<ApiResponse<Void>> createStudent(@Valid @RequestBody StudentProfile body){service.createStudent(body);return ResponseEntity.ok(ApiResponse.success("Đã tạo hồ sơ sinh viên và khởi tạo tài khoản nếu có ngày sinh",null));}
    @PutMapping("/students/{id}") public ResponseEntity<ApiResponse<Void>> updateStudent(@PathVariable int id,@Valid @RequestBody StudentProfile body){service.updateStudent(id,body);return ResponseEntity.ok(ApiResponse.success("Đã cập nhật hồ sơ sinh viên",null));}
    @PatchMapping("/students/{id}/status") public ResponseEntity<ApiResponse<Void>> studentStatus(@PathVariable int id,@Valid @RequestBody StudentStatus body){service.setStudentStatus(id,body);return ResponseEntity.ok(ApiResponse.success("Đã cập nhật tình trạng học vụ",null));}
    @PostMapping("/teachers") public ResponseEntity<ApiResponse<Void>> createTeacher(@Valid @RequestBody TeacherCreate body){service.createTeacher(body);return ResponseEntity.ok(ApiResponse.success("Đã tạo hồ sơ và tài khoản giảng viên",null));}
    @PutMapping("/teachers/{id}") public ResponseEntity<ApiResponse<Void>> updateTeacher(@PathVariable int id,@Valid @RequestBody TeacherProfile body){service.updateTeacher(id,body);return ResponseEntity.ok(ApiResponse.success("Đã cập nhật hồ sơ giảng viên",null));}
    @DeleteMapping("/teachers/{id}") public ResponseEntity<ApiResponse<Void>> deactivateTeacher(@PathVariable int id){service.deactivateTeacher(id);return ResponseEntity.ok(ApiResponse.success("Đã ngừng hoạt động giảng viên và khóa tài khoản",null));}
    @PatchMapping("/accounts/{id}/status") public ResponseEntity<ApiResponse<Void>> status(@PathVariable int id,@Valid @RequestBody AccountStatus body){service.setStatus(id,body.active());return ResponseEntity.ok(ApiResponse.success("Đã cập nhật trạng thái tài khoản",null));}
    @PostMapping("/accounts/{id}/reset-password") public ResponseEntity<ApiResponse<Void>> resetPassword(@PathVariable int id,@Valid @RequestBody PasswordReset body){service.resetPassword(id,body.newPassword());return ResponseEntity.ok(ApiResponse.success("Đã đặt lại mật khẩu",null));}
    @PostMapping("/accounts/{id}/reset-student-password") public ResponseEntity<ApiResponse<Void>> resetStudentPassword(@PathVariable int id){service.resetStudentPasswordToBirthDate(id);return ResponseEntity.ok(ApiResponse.success("Đã khôi phục mật khẩu về ngày sinh dd/MM/yyyy",null));}
    @PostMapping("/accounts/provision-students") public ResponseEntity<ApiResponse<Integer>> provisionStudents(){int count=service.provisionMissingStudentAccounts();return ResponseEntity.ok(ApiResponse.success("Đã cấp tài khoản cho "+count+" sinh viên còn thiếu.",count));}
}
