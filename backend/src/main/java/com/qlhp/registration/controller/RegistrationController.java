package com.qlhp.registration.controller;

import com.qlhp.common.ApiResponse;
import com.qlhp.registration.dto.*;
import com.qlhp.registration.service.RegistrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/registrations")
@PreAuthorize("hasRole('STUDENT')")
@Tag(name = "Đăng ký học phần", description = "Các API phục vụ sinh viên đăng ký môn, đổi lớp, hủy môn, tra cứu thời khóa biểu và tiến độ chương trình học")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping("/periods")
    @Operation(summary = "Lấy danh sách các đợt đăng ký đang mở", description = "Lọc theo khóa, ngành và thời gian thực của sinh viên")
    public ResponseEntity<ApiResponse<List<RegistrationPeriodDto>>> getOpenPeriods(Principal principal) {
        Integer studentId = registrationService.resolveStudentId(principal.getName());
        List<RegistrationPeriodDto> periods = registrationService.getOpenPeriods(studentId);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách đợt đăng ký thành công", periods));
    }

    @GetMapping("/sections")
    @Operation(summary = "Lấy danh sách các lớp học phần mở đăng ký", description = "Xem lịch học, giảng viên, số chỗ còn lại và trạng thái đã đăng ký")
    public ResponseEntity<ApiResponse<List<CourseSectionDto>>> getOpenSections(
            Principal principal,
            @RequestParam Integer periodId) {
        Integer studentId = registrationService.resolveStudentId(principal.getName());
        List<CourseSectionDto> sections = registrationService.getOpenSections(studentId, periodId);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách lớp học phần thành công", sections));
    }

    @PostMapping("/register")
    @Operation(summary = "Đăng ký lớp học phần", description = "Kiểm tra điều kiện tiên quyết, giới hạn tín chỉ, trùng lịch và tự động tính học phí với cơ chế concurrency an toàn")
    public ResponseEntity<ApiResponse<Void>> register(
            Principal principal,
            @Valid @RequestBody RegisterRequest request) {
        Integer studentId = registrationService.resolveStudentId(principal.getName());
        Integer actorUserId = registrationService.resolveUserId(principal.getName());
        registrationService.register(studentId, request.getSectionId(), request.getPeriodId(), actorUserId);
        return ResponseEntity.ok(ApiResponse.success("Đăng ký lớp học phần thành công", null));
    }

    @PostMapping("/cancel/{enrollmentId}")
    @Operation(summary = "Hủy đăng ký học phần", description = "Hủy lớp học phần trong thời gian cho phép, hoàn lại sĩ số và giảm trừ biểu phí")
    public ResponseEntity<ApiResponse<Void>> cancel(
            Principal principal,
            @PathVariable Long enrollmentId,
            @RequestBody(required = false) @Valid CancelRegistrationRequest request) {
        Integer studentId = registrationService.resolveStudentId(principal.getName());
        Integer actorUserId = registrationService.resolveUserId(principal.getName());
        String reason = request != null ? request.getReason() : "Hủy đăng ký học phần";
        registrationService.cancel(studentId, enrollmentId, actorUserId, reason);
        return ResponseEntity.ok(ApiResponse.success("Hủy đăng ký học phần thành công", null));
    }

    @GetMapping("/alternative-sections")
    @Operation(summary = "Lấy danh sách lớp học phần thay thế khả dụng", description = "Tra cứu các lớp học phần khác của cùng môn học để sinh viên đổi lớp")
    public ResponseEntity<ApiResponse<List<CourseSectionDto>>> getAlternativeSections(
            Principal principal,
            @RequestParam Long enrollmentId) {
        Integer studentId = registrationService.resolveStudentId(principal.getName());
        List<CourseSectionDto> list = registrationService.getAlternativeSections(studentId, enrollmentId);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách lớp học phần thay thế thành công", list));
    }

    @PostMapping("/change-section")
    @Operation(summary = "Đổi lớp học phần", description = "Chuyển sang lớp học phần khác cùng môn học trong giao dịch nguyên tử (Atomic transaction)")
    public ResponseEntity<ApiResponse<Void>> changeSection(
            Principal principal,
            @Valid @RequestBody ChangeSectionRequest request) {
        Integer studentId = registrationService.resolveStudentId(principal.getName());
        Integer actorUserId = registrationService.resolveUserId(principal.getName());
        registrationService.changeSection(studentId, request.getEnrollmentId(), request.getNewSectionId(), actorUserId);
        return ResponseEntity.ok(ApiResponse.success("Đổi lớp học phần thành công", null));
    }

    @GetMapping("/my-courses")
    @Operation(summary = "Danh sách học phần sinh viên đã đăng ký", description = "Tra cứu các môn học đang theo học trong học kỳ")
    public ResponseEntity<ApiResponse<List<EnrollmentDto>>> getMyRegistrations(
            Principal principal,
            @RequestParam(required = false) Integer semesterId) {
        Integer studentId = registrationService.resolveStudentId(principal.getName());
        List<EnrollmentDto> list = registrationService.getRegistrations(studentId, semesterId);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách học phần đã đăng ký thành công", list));
    }

    @GetMapping("/timetable")
    @Operation(summary = "Thời khóa biểu tuần của sinh viên", description = "Lấy lịch học chi tiết theo thứ, tiết, phòng học và giảng viên")
    public ResponseEntity<ApiResponse<List<ScheduleItemDto>>> getTimetable(
            Principal principal,
            @RequestParam(required = false) Integer semesterId) {
        Integer studentId = registrationService.resolveStudentId(principal.getName());
        List<ScheduleItemDto> timetable = registrationService.getTimetable(studentId, semesterId);
        return ResponseEntity.ok(ApiResponse.success("Lấy thời khóa biểu thành công", timetable));
    }

    @GetMapping("/curriculum")
    @Operation(summary = "Chương trình đào tạo và tiến độ tích lũy", description = "Tra cứu danh sách môn học theo khung đào tạo và trạng thái hoàn thành")
    public ResponseEntity<ApiResponse<List<CurriculumItemDto>>> getCurriculum(Principal principal) {
        Integer studentId = registrationService.resolveStudentId(principal.getName());
        List<CurriculumItemDto> curriculum = registrationService.getCurriculum(studentId);
        return ResponseEntity.ok(ApiResponse.success("Lấy chương trình đào tạo thành công", curriculum));
    }
}
