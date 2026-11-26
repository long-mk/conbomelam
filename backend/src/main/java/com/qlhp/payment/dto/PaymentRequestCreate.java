package com.qlhp.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public class PaymentRequestCreate {

    @NotNull(message = "Học kỳ không được để trống")
    @Positive(message = "Mã học kỳ không hợp lệ")
    @Schema(description = "ID học kỳ cần thanh toán học phí", example = "2")
    private Integer semesterId;

    @NotNull(message = "Số tiền thanh toán không được để trống")
    @DecimalMin(value = "1000", message = "Số tiền thanh toán tối thiểu là 1,000 VNĐ")
    @Digits(integer = 16, fraction = 2, message = "Số tiền thanh toán không hợp lệ")
    @Schema(description = "Số tiền muốn nộp", example = "2500000.00")
    private BigDecimal amount;

    @NotNull(message = "Phương thức thanh toán không được để trống")
    @Pattern(regexp = "(?i)CASH|BANK_TRANSFER", message = "Hiện chỉ hỗ trợ yêu cầu chuyển khoản hoặc nộp tiền mặt tại quầy")
    @Schema(description = "Phương thức yêu cầu thanh toán (BANK_TRANSFER hoặc CASH)", example = "BANK_TRANSFER")
    private String paymentMethod;

    @Schema(description = "Mã tham chiếu ngân hàng / giao dịch", example = "FT240502918239")
    @Size(max = 100, message = "Mã tham chiếu không được quá 100 ký tự")
    private String referenceCode;

    @Schema(description = "Ghi chú giao dịch", example = "Nộp học phí HK2 qua chuyển khoản")
    @Size(max = 500, message = "Ghi chú không được quá 500 ký tự")
    private String note;

    public PaymentRequestCreate() {}

    public PaymentRequestCreate(Integer semesterId, BigDecimal amount, String paymentMethod, String referenceCode, String note) {
        this.semesterId = semesterId;
        this.amount = amount;
        this.paymentMethod = paymentMethod;
        this.referenceCode = referenceCode;
        this.note = note;
    }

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
