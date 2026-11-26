package com.qlhp.payment.controller;

import com.qlhp.common.ApiResponse;
import com.qlhp.payment.dto.*;
import com.qlhp.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/tuition")
@PreAuthorize("hasRole('STUDENT')")
@Tag(name = "Học phí & Thanh toán (Sinh viên)", description = "Các API phục vụ sinh viên tra cứu công nợ, gửi yêu cầu nộp học phí và xem biên lai")
public class TuitionController {

    private final PaymentService paymentService;

    @Value("${app.payment.qr-url:/images/tuition-transfer-qr.png}")
    private String paymentQrUrl;
    @Value("${app.payment.bank-name:Techcombank}")
    private String paymentBankName;
    /* Mac dinh de trong vi chua co so chinh thuc tu nha truong; frontend chi in dong
       nay khi gia tri khong rong - khong dat so gia vao man hinh that cua sinh vien. */
    @Value("${app.payment.account-number:}")
    private String paymentAccountNumber;
    @Value("${app.payment.account-holder:}")
    private String paymentAccountHolder;

    public TuitionController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/my-tuition")
    @Operation(summary = "Xem tổng hợp công nợ học phí của sinh viên", description = "Tra cứu học phí phải nộp, số đã nộp và dư nợ qua các học kỳ")
    public ResponseEntity<ApiResponse<List<StudentTuitionDto>>> getMyTuition(Principal principal) {
        Integer studentId = paymentService.resolveStudentId(principal.getName());
        List<StudentTuitionDto> list = paymentService.getStudentTuitions(studentId);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin học phí thành công", list));
    }

    @GetMapping("/my-receipts")
    @Operation(summary = "Xem lịch sử biên lai nộp học phí của sinh viên", description = "Tra cứu các biên lai điện tử và trạng thái thanh toán")
    public ResponseEntity<ApiResponse<List<ReceiptDto>>> getMyReceipts(Principal principal) {
        Integer studentId = paymentService.resolveStudentId(principal.getName());
        List<ReceiptDto> list = paymentService.getStudentReceipts(studentId);
        return ResponseEntity.ok(ApiResponse.success("Lấy lịch sử biên lai thành công", list));
    }

    @PostMapping("/request-payment")
    @Operation(summary = "Tạo yêu cầu nộp học phí", description = "Sinh viên gửi yêu cầu chuyển khoản hoặc nộp tại quầy (trạng thái PENDING); cán bộ tài vụ đối soát thủ công")
    public ResponseEntity<ApiResponse<ReceiptDto>> createPaymentRequest(
            Principal principal,
            @Valid @RequestBody PaymentRequestCreate req) {
        Integer studentId = paymentService.resolveStudentId(principal.getName());
        ReceiptDto receipt = paymentService.createPaymentRequest(studentId, req);
        return ResponseEntity.ok(ApiResponse.success("Tạo yêu cầu nộp học phí thành công. Vui lòng chờ Phòng Tài vụ xác thực.", receipt));
    }

    @GetMapping("/receipts/{receiptId}")
    @Operation(summary = "Xem chi tiết biên lai điện tử", description = "Lấy đầy đủ thông tin biên lai bao gồm số tiền viết bằng chữ để in hoặc lưu trữ")
    public ResponseEntity<ApiResponse<ReceiptDto>> getReceiptDetail(
            Principal principal,
            @PathVariable Long receiptId) {
        Integer studentId = paymentService.resolveStudentId(principal.getName());
        ReceiptDto receipt = paymentService.getReceiptForStudent(receiptId, studentId);
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết biên lai thành công", receipt));
    }

    /* Thong tin tai khoan nhan hoc phi nam trong cau hinh (app.payment.*), khong hardcode
       trong .tsx: truong doi ngan hang or so tai khoan thi sua cau hinh roi restart backend,
       khong phai rebuild va redeploy toan bo frontend.
       Endpoint ke thua @PreAuthorize hasRole('STUDENT') o class, va nam sau
       anyRequest().authenticated() trong SecurityConfig -> khong lo loi ro. */
    @GetMapping("/payment-config")
    @Operation(summary = "Lấy thông tin tài khoản nhận học phí", description = "URL mã QR cùng tên ngân hàng/số tài khoản nhà trường để sinh viên đối chiếu khi chuyển khoản")
    public ResponseEntity<ApiResponse<PaymentConfigDto>> getPaymentConfig() {
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin nộp học phí thành công",
                new PaymentConfigDto(paymentQrUrl, paymentBankName, paymentAccountNumber, paymentAccountHolder)));
    }
}
