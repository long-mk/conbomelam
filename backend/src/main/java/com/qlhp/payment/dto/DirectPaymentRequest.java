package com.qlhp.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public class DirectPaymentRequest {

    @NotNull(message = "Mã sinh viên không được để trống")
    @Positive(message = "Mã sinh viên không hợp lệ")
    @Schema(description = "ID sinh viên nộp học phí", example = "2")
    private Integer studentId;

    @NotNull(message = "Học kỳ không được để trống")
    @Positive(message = "Mã học kỳ không hợp lệ")
    @Schema(description = "ID học kỳ thanh toán", example = "2")
    private Integer semesterId;

    @NotNull(message = "Số tiền thanh toán không được để trống")
    @DecimalMin(value = "1000", message = "Số tiền thanh toán tối thiểu là 1,000 VNĐ")
    @Digits(integer = 16, fraction = 2, message = "Số tiền thanh toán không hợp lệ")
    @Schema(description = "Số tiền nộp tại quầy", example = "3000000.00")
    private BigDecimal amount;

    @Schema(description = "Phương thức thu đã xác nhận tại quầy (CASH hoặc BANK_TRANSFER)", example = "CASH")
    @Pattern(regexp = "(?i)CASH|BANK_TRANSFER", message = "Chỉ hỗ trợ tiền mặt hoặc chuyển khoản đã đối soát")
    private String paymentMethod = "CASH";

    @Schema(description = "Mã tham chiếu ngân hàng (nếu có)")
    @Size(max = 100, message = "Mã tham chiếu không được quá 100 ký tự")
    private String referenceCode;

    @Schema(description = "Ghi chú biên lai thu tiền", example = "Thu tiền mặt trực tiếp tại Phòng Tài vụ")
    @Size(max = 500, message = "Ghi chú không được quá 500 ký tự")
    private String note;

    public DirectPaymentRequest() {}

    public DirectPaymentRequest(Integer studentId, Integer semesterId, BigDecimal amount, String paymentMethod, String referenceCode, String note) {
        this.studentId = studentId;
        this.semesterId = semesterId;
        this.amount = amount;
        this.paymentMethod = paymentMethod;
        this.referenceCode = referenceCode;
        this.note = note;
    }

    public Integer getStudentId() { return studentId; }
    public void setStudentId(Integer studentId) { this.studentId = studentId; }

    public Integer getSemesterId() { return semesterId; }
    public void setSemesterId(Integer semesterId) { this.semesterId = semesterId; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getReferenceCode() { return referenceCode; }
    public void setReferenceCode(String referenceCode) { this.referenceCode = referenceCode; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
