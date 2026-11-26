package com.qlhp.academic.controller;

import com.qlhp.academic.dto.AcademicDtos.*;
import com.qlhp.academic.service.AcademicService;
import com.qlhp.academic.service.AcademicCatalogService;
import com.qlhp.academic.service.AcademicRulesService;
import com.qlhp.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/academic")
@PreAuthorize("hasRole('ADMIN')")
public class AcademicController {
    private final AcademicService service;
    private final AcademicCatalogService catalog;
    private final AcademicRulesService rules;
    public AcademicController(AcademicService service,AcademicCatalogService catalog,AcademicRulesService rules) { this.service = service;this.catalog=catalog;this.rules=rules; }

    @GetMapping("/semesters") public ResponseEntity<ApiResponse<List<Semester>>> semesters() { return ResponseEntity.ok(ApiResponse.success("Danh sách học kỳ", service.getSemesters())); }
    @PostMapping("/semesters") public ResponseEntity<ApiResponse<Integer>> createSemester(@Valid @RequestBody SemesterCreate body) { return ResponseEntity.ok(ApiResponse.success("Đã tạo học kỳ", service.createSemester(body))); }
    @PatchMapping("/semesters/{id}/status") public ResponseEntity<ApiResponse<Void>> semesterStatus(@PathVariable int id, @RequestParam String status) { service.changeSemesterStatus(id,status); return ResponseEntity.ok(ApiResponse.success("Đã cập nhật trạng thái học kỳ",null)); }

    @GetMapping("/periods") public ResponseEntity<ApiResponse<List<RegistrationPeriod>>> periods() { return ResponseEntity.ok(ApiResponse.success("Danh sách đợt đăng ký", service.getPeriods())); }
    @PostMapping("/periods") public ResponseEntity<ApiResponse<Integer>> createPeriod(@Valid @RequestBody PeriodCreate body, Principal principal) { return ResponseEntity.ok(ApiResponse.success("Đã tạo đợt đăng ký",service.createPeriod(body,principal.getName()))); }
    @PatchMapping("/periods/{id}/status") public ResponseEntity<ApiResponse<Void>> periodStatus(@PathVariable int id,@RequestParam String status) { service.changePeriodStatus(id,status); return ResponseEntity.ok(ApiResponse.success("Đã cập nhật đợt đăng ký",null)); }

    @GetMapping("/choices/subjects") public ResponseEntity<ApiResponse<List<Choice>>> subjects() { return ResponseEntity.ok(ApiResponse.success("Danh mục học phần",service.getSubjects())); }
    @GetMapping("/choices/teachers") public ResponseEntity<ApiResponse<List<Choice>>> teachers() { return ResponseEntity.ok(ApiResponse.success("Danh mục giảng viên",service.getTeachers())); }
    @GetMapping("/choices/rooms") public ResponseEntity<ApiResponse<List<Choice>>> rooms() { return ResponseEntity.ok(ApiResponse.success("Danh mục phòng học",service.getRooms())); }
    @GetMapping("/choices/majors") public ResponseEntity<ApiResponse<List<Choice>>> majors() { return ResponseEntity.ok(ApiResponse.success("Danh mục ngành",service.getMajors())); }
    @GetMapping("/sections") public ResponseEntity<ApiResponse<List<CourseSection>>> sections(@RequestParam(required=false) Integer semesterId,@RequestParam(required=false) String status,@RequestParam(required=false) String keyword) { return ResponseEntity.ok(ApiResponse.success("Danh sách lớp học phần",service.getSections(semesterId,status,keyword))); }
    @PostMapping("/sections") public ResponseEntity<ApiResponse<Integer>> createSection(@Valid @RequestBody SectionCreate body) { return ResponseEntity.ok(ApiResponse.success("Đã tạo lớp học phần ở trạng thái nháp",service.createSection(body))); }
    @PostMapping("/sections/{id}/open") public ResponseEntity<ApiResponse<Void>> openSection(@PathVariable int id) { service.openSection(id); return ResponseEntity.ok(ApiResponse.success("Đã mở lớp học phần",null)); }
    @GetMapping("/sections/{id}/schedules") public ResponseEntity<ApiResponse<List<SectionSchedule>>> schedules(@PathVariable int id){return ResponseEntity.ok(ApiResponse.success("Lịch lớp học phần",service.getSchedules(id)));}
    @PostMapping("/sections/{id}/schedules") public ResponseEntity<ApiResponse<Void>> addSchedule(@PathVariable int id,@Valid @RequestBody ScheduleCreate body){service.addSchedule(id,body);return ResponseEntity.ok(ApiResponse.success("Đã thêm lịch học",null));}
    @DeleteMapping("/sections/{id}/schedules/{scheduleId}") public ResponseEntity<ApiResponse<Void>> removeSchedule(@PathVariable int id,@PathVariable int scheduleId){service.removeSchedule(id,scheduleId);return ResponseEntity.ok(ApiResponse.success("Đã xóa lịch học",null));}
    @PostMapping("/sections/{id}/lock") public ResponseEntity<ApiResponse<Void>> lockSection(@PathVariable int id){service.lockSection(id);return ResponseEntity.ok(ApiResponse.success("Đã khóa lớp học phần",null));}
    @PostMapping("/sections/{id}/cancel") public ResponseEntity<ApiResponse<Integer>> cancelSection(@PathVariable int id,@RequestParam String reason,Principal principal){return ResponseEntity.ok(ApiResponse.success("Đã hủy lớp, giải phóng đăng ký và cập nhật học phí",service.cancelSection(id,reason,principal.getName())));}

    @GetMapping("/catalog/{entity}") public ResponseEntity<ApiResponse<List<Map<String,Object>>>> catalog(@PathVariable String entity){return ResponseEntity.ok(ApiResponse.success("Danh mục đào tạo",catalog.list(entity)));}
    @GetMapping("/catalog/choices/{entity}") public ResponseEntity<ApiResponse<List<Choice>>> choices(@PathVariable String entity){return ResponseEntity.ok(ApiResponse.success("Danh sách lựa chọn",catalog.choices(entity)));}
    @PostMapping("/catalog/faculties") public ResponseEntity<ApiResponse<Void>> faculty(@Valid @RequestBody FacultyCreate body){catalog.createFaculty(body);return ResponseEntity.ok(ApiResponse.success("Đã thêm khoa",null));}
    @PostMapping("/catalog/majors") public ResponseEntity<ApiResponse<Void>> major(@Valid @RequestBody MajorCreate body){catalog.createMajor(body);return ResponseEntity.ok(ApiResponse.success("Đã thêm ngành",null));}
    @PostMapping("/catalog/cohorts") public ResponseEntity<ApiResponse<Void>> cohort(@Valid @RequestBody CohortCreate body){catalog.createCohort(body);return ResponseEntity.ok(ApiResponse.success("Đã thêm khóa",null));}
    @PostMapping("/catalog/classes") public ResponseEntity<ApiResponse<Void>> adminClass(@Valid @RequestBody ClassCreate body){catalog.createClass(body);return ResponseEntity.ok(ApiResponse.success("Đã thêm lớp hành chính",null));}
    @PostMapping("/catalog/rooms") public ResponseEntity<ApiResponse<Void>> room(@Valid @RequestBody RoomCreate body){catalog.createRoom(body);return ResponseEntity.ok(ApiResponse.success("Đã thêm phòng học",null));}
    @PostMapping("/catalog/subjects") public ResponseEntity<ApiResponse<Void>> subject(@Valid @RequestBody SubjectCreate body){catalog.createSubject(body);return ResponseEntity.ok(ApiResponse.success("Đã thêm học phần",null));}
    @PatchMapping("/catalog/{entity}/{id}/status") public ResponseEntity<ApiResponse<Void>> catalogStatus(@PathVariable String entity,@PathVariable int id,@RequestParam String status){catalog.changeStatus(entity,id,status);return ResponseEntity.ok(ApiResponse.success("Đã cập nhật trạng thái",null));}
    @GetMapping("/rules/prerequisites") public ResponseEntity<ApiResponse<List<AcademicRulesService.Prerequisite>>> prerequisites(){return ResponseEntity.ok(ApiResponse.success("Điều kiện tiên quyết",rules.prerequisites()));}
    @PostMapping("/rules/prerequisites") public ResponseEntity<ApiResponse<Void>> addPrerequisite(@Valid @RequestBody PrerequisiteCreate body){rules.addPrerequisite(body);return ResponseEntity.ok(ApiResponse.success("Đã thêm điều kiện",null));}
    @DeleteMapping("/rules/prerequisites/{id}") public ResponseEntity<ApiResponse<Void>> removePrerequisite(@PathVariable int id){rules.removePrerequisite(id);return ResponseEntity.ok(ApiResponse.success("Đã xóa điều kiện",null));}
    @GetMapping("/rules/curricula") public ResponseEntity<ApiResponse<List<AcademicRulesService.Curriculum>>> curricula(){return ResponseEntity.ok(ApiResponse.success("Chương trình đào tạo",rules.curricula()));}
    @GetMapping("/rules/curricula/{id}/details") public ResponseEntity<ApiResponse<List<AcademicRulesService.CurriculumDetail>>> curriculumDetails(@PathVariable int id){return ResponseEntity.ok(ApiResponse.success("Học phần trong chương trình",rules.details(id)));}
    @PostMapping("/rules/curricula") public ResponseEntity<ApiResponse<Integer>> createCurriculum(@Valid @RequestBody CurriculumCreate body){return ResponseEntity.ok(ApiResponse.success("Đã tạo bản nháp chương trình",rules.createCurriculum(body)));}
    @PostMapping("/rules/curricula/{id}/details") public ResponseEntity<ApiResponse<Void>> addCurriculumDetail(@PathVariable int id,@Valid @RequestBody CurriculumDetailCreate body){rules.addDetail(id,body);return ResponseEntity.ok(ApiResponse.success("Đã thêm học phần vào bản nháp",null));}
    @DeleteMapping("/rules/curricula/{id}/details/{detailId}") public ResponseEntity<ApiResponse<Void>> removeCurriculumDetail(@PathVariable int id,@PathVariable int detailId){rules.removeDetail(id,detailId);return ResponseEntity.ok(ApiResponse.success("Đã gỡ học phần khỏi bản nháp",null));}
    @PostMapping("/rules/curricula/{id}/approve") public ResponseEntity<ApiResponse<Void>> approveCurriculum(@PathVariable int id,Principal principal){rules.approve(id,principal.getName());return ResponseEntity.ok(ApiResponse.success("Đã duyệt chương trình đào tạo",null));}
}
