package com.qlhp.payment.controller;

import com.qlhp.common.ApiResponse;
import com.qlhp.payment.dto.*;
import com.qlhp.payment.service.PaymentService;
import com.qlhp.academic.dto.AcademicDtos.TuitionRate;
import com.qlhp.academic.dto.AcademicDtos.TuitionRateCreate;
import com.qlhp.academic.service.AcademicService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/finance")
@PreAuthorize("hasRole('FINANCE')")
@Tag(name = "Kế toán & Quản lý Tài chính", description = "Các API dành cho Cán bộ Tài vụ để duyệt thanh toán, thu trực tiếp, quản lý biên lai và báo cáo công nợ. Quản trị viên không còn quyền trên phân hệ này.")
public class FinanceController {

    private final PaymentService paymentService;
    private final AcademicService academicService;

    public FinanceController(PaymentService paymentService, AcademicService academicService) {
        this.paymentService = paymentService;
        this.academicService = academicService;
    }

    @GetMapping("/tuition-rates")
    public ResponseEntity<ApiResponse<List<TuitionRate>>> getTuitionRates() {
        return ResponseEntity.ok(ApiResponse.success("Biểu giá tín chỉ", academicService.getTuitionRates()));
    }

    @PostMapping("/tuition-rates")
    public ResponseEntity<ApiResponse<Void>> createTuitionRate(@Valid @RequestBody TuitionRateCreate body) {
        academicService.createTuitionRate(body);
        return ResponseEntity.ok(ApiResponse.success("Đã thêm biểu giá tín chỉ", null));
    }

    @PostMapping("/tuition-snapshot/{tuitionId}")
    @Operation(summary = "Chốt snapshot công nợ học phí", description = "Khóa khoản công nợ của sinh viên được chọn để bảo toàn số liệu và ngăn thay đổi đăng ký sau khi chốt")
    public ResponseEntity<ApiResponse<Integer>> lockTuitionSnapshot(@PathVariable Long tuitionId) {
        int count = paymentService.lockTuitionSnapshot(tuitionId);
        return ResponseEntity.ok(ApiResponse.success(
                count == 1 ? "Đã chốt snapshot công nợ." : "Khoản công nợ này đã được chốt trước đó.", count));
    }

    @GetMapping("/verifications")
    @Operation(summary = "Danh sách yêu cầu nộp tiền chờ duyệt", description = "Lấy tất cả các biên lai thanh toán đang ở trạng thái PENDING")
    public ResponseEntity<ApiResponse<List<ReceiptDto>>> getPendingVerifications() {
        List<ReceiptDto> list = paymentService.getPendingVerifications();
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách yêu cầu chờ duyệt thành công", list));
    }

    @GetMapping("/semesters")
    @Operation(summary = "Danh sách học kỳ phục vụ nghiệp vụ tài chính")
    public ResponseEntity<ApiResponse<List<FinanceSemesterOption>>> getSemesters() {
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách học kỳ thành công", paymentService.getFinanceSemesters()));
    }

    @PostMapping("/verify")
    @Operation(summary = "Duyệt hoặc từ chối giao dịch nộp tiền", description = "Xác thực biên lai thanh toán: cộng tiền vào sổ cái nếu duyệt, hoặc ghi rõ lý do nếu từ chối")
    public ResponseEntity<ApiResponse<Void>> verifyPayment(
            Authentication authentication,
            @Valid @RequestBody PaymentVerificationRequest request) {
        Integer actorUserId = paymentService.resolveUserId(authentication.getName());
        paymentService.verifyPayment(actorUserId, actorRole(authentication), request);
        String msg = Boolean.TRUE.equals(request.getApprove())
                ? "Duyệt giao dịch thanh toán thành công. Đã cập nhật công nợ sinh viên."
                : "Đã từ chối giao dịch nộp tiền.";
        return ResponseEntity.ok(ApiResponse.success(msg, null));
    }

    @PostMapping("/direct-collection")
    @Operation(summary = "Thu học phí trực tiếp tại quầy", description = "Lập biên lai thanh toán trực tiếp (SUCCESS) và trừ nợ ngay tại quầy Tài vụ")
    public ResponseEntity<ApiResponse<ReceiptDto>> directCollection(
            Authentication authentication,
            @Valid @RequestBody DirectPaymentRequest request) {
        Integer actorUserId = paymentService.resolveUserId(authentication.getName());
        ReceiptDto receipt = paymentService.directPayment(actorUserId, actorRole(authentication), request);
        return ResponseEntity.ok(ApiResponse.success("Thu học phí trực tiếp thành công", receipt));
    }

    @GetMapping("/receipts")
    @Operation(summary = "Lịch sử toàn bộ biên lai trong hệ thống", description = "Tra cứu toàn diện các biên lai theo học kỳ, trạng thái và từ khóa tìm kiếm")
    public ResponseEntity<ApiResponse<List<ReceiptDto>>> getAllReceipts(
            @RequestParam(required = false) Integer semesterId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        List<ReceiptDto> list = paymentService.getAllReceipts(semesterId, status, keyword);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách biên lai thành công", list));
    }

    @GetMapping("/receipts/{receiptId}")
    @Operation(summary = "Xem chi tiết biên lai dành cho Cán bộ", description = "Lấy chi tiết biên lai bất kỳ để in ấn hoặc đối soát")
    public ResponseEntity<ApiResponse<ReceiptDto>> getReceiptDetail(@PathVariable Long receiptId) {
        ReceiptDto receipt = paymentService.getReceiptForStaff(receiptId);
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết biên lai thành công", receipt));
    }

    @GetMapping("/debt-report")
    @Operation(summary = "Báo cáo danh sách chi tiết sinh viên nợ học phí", description = "Lọc các sinh viên còn nợ học phí theo học kỳ và từ khóa")
    public ResponseEntity<ApiResponse<List<DebtReportItemDto>>> getDebtReport(
            @RequestParam(required = false) Integer semesterId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false, defaultValue = "ALL") String balanceStatus,
            @RequestParam(required = false, defaultValue = "ALL") String registrationStatus) {
        List<DebtReportItemDto> list = paymentService.getDebtReport(semesterId, keyword, balanceStatus, registrationStatus);
        return ResponseEntity.ok(ApiResponse.success("Lấy báo cáo công nợ thành công", list));
    }

    @GetMapping("/debt-summary")
    @Operation(summary = "Thống kê tổng quan chỉ số công nợ", description = "Tổng học phí, tổng đã thu, tổng nợ, số sinh viên nợ và số sinh viên đang bị khóa ĐKHP")
    public ResponseEntity<ApiResponse<DebtSummaryDto>> getDebtSummary(
            @RequestParam(required = false) Integer semesterId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false, defaultValue = "ALL") String balanceStatus,
            @RequestParam(required = false, defaultValue = "ALL") String registrationStatus) {
        DebtSummaryDto summary = paymentService.getDebtSummary(semesterId, keyword, balanceStatus, registrationStatus);
        return ResponseEntity.ok(ApiResponse.success("Lấy thống kê công nợ thành công", summary));
    }

    @PostMapping("/scan-and-block")
    @Operation(summary = "Tự động rà soát nợ và khóa quyền ĐKHP", description = "Quét tất cả sinh viên còn nợ học phí và chuyển IsTuitionBlocked = 1 kèm thông báo")
    public ResponseEntity<ApiResponse<Integer>> scanDebtAndBlock(
            Authentication authentication,
            @RequestParam(required = false) Integer semesterId) {
        Integer actorUserId = paymentService.resolveUserId(authentication.getName());
        int count = paymentService.scanDebtAndBlock(semesterId, actorUserId, actorRole(authentication));
        return ResponseEntity.ok(ApiResponse.success("Đã rà soát và khóa quyền đăng ký của " + count + " sinh viên còn nợ học phí.", count));
    }

    @PostMapping("/unlock-paid")
    @Operation(summary = "Mở khóa quyền ĐKHP cho sinh viên đã nộp đủ", description = "Quét các sinh viên đang bị khóa nhưng không còn nợ học phí để mở khóa tự động")
    public ResponseEntity<ApiResponse<Integer>> unlockPaid(Authentication authentication) {
        Integer actorUserId = paymentService.resolveUserId(authentication.getName());
        int count = paymentService.unlockPaidStudents(actorUserId, actorRole(authentication));
        return ResponseEntity.ok(ApiResponse.success("Đã mở khóa quyền đăng ký cho " + count + " sinh viên đã hoàn thành học phí.", count));
    }

    @PostMapping("/student-block")
    @Operation(summary = "Khóa hoặc mở khóa thủ công một sinh viên", description = "Thay đổi trạng thái IsTuitionBlocked cho sinh viên cụ thể kèm lý do")
    public ResponseEntity<ApiResponse<Void>> setStudentBlock(
            Authentication authentication,
            @Valid @RequestBody StudentBlockRequest request) {
        Integer actorUserId = paymentService.resolveUserId(authentication.getName());
        paymentService.setStudentBlock(request.getStudentId(), Boolean.TRUE.equals(request.getBlocked()), request.getReason(), actorUserId, actorRole(authentication));
        String msg = Boolean.TRUE.equals(request.getBlocked())
                ? "Đã khóa quyền đăng ký học phần của sinh viên."
                : "Đã mở khóa quyền đăng ký học phần cho sinh viên.";
        return ResponseEntity.ok(ApiResponse.success(msg, null));
    }

    @PostMapping("/tuition-adjustment")
    @Operation(summary = "Điều chỉnh giảm tiền đã thu (hoàn/bù trừ ngoài hệ thống)",
            description = "Giảm PaidAmount của một học kỳ khi sinh viên đã được hoàn tiền hoặc bù trừ ngoài hệ thống. Không tạo/hủy biên lai; có audit và thông báo cho sinh viên.")
    public ResponseEntity<ApiResponse<Void>> adjustPaidAmount(
            Authentication authentication,
            @Valid @RequestBody TuitionAdjustmentRequest request) {
        Integer actorUserId = paymentService.resolveUserId(authentication.getName());
        paymentService.adjustPaidAmount(actorUserId, actorRole(authentication), request);
        return ResponseEntity.ok(ApiResponse.success("Đã điều chỉnh giảm tiền đã thu và thông báo cho sinh viên.", null));
    }

    private String actorRole(Authentication authentication) {
        /* Phan nay chi FINANCE truy cap duoc (xem @PreAuthorize cua class),
           nen ActorRole trong nhat ky luon la 'FINANCE'. */
        return "FINANCE";
    }
}
