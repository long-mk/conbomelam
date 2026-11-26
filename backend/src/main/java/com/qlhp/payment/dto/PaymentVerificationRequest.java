package com.qlhp.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class PaymentVerificationRequest {

    @NotNull(message = "Mã biên lai không được để trống")
    @Schema(description = "ID biên lai cần duyệt hoặc từ chối", example = "105")
    private Long receiptId;

    @NotNull(message = "Quyết định duyệt không được để trống")
    @Schema(description = "true: Duyệt chấp thuận, false: Từ chối", example = "true")
    private Boolean approve;

    @Size(max = 500, message = "Lý do tối đa 500 ký tự")
    @Schema(description = "Lý do từ chối (bắt buộc khi approve = false)", example = "Mã giao dịch ngân hàng không khớp hoặc số tiền chuyển chưa đủ")
    private String reason;

    public PaymentVerificationRequest() {}

    public PaymentVerificationRequest(Long receiptId, Boolean approve, String reason) {
        this.receiptId = receiptId;
        this.approve = approve;
        this.reason = reason;
    }

    public Long getReceiptId() { return receiptId; }
    public void setReceiptId(Long receiptId) { this.receiptId = receiptId; }

    public Boolean getApprove() { return approve; }
    public void setApprove(Boolean approve) { this.approve = approve; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
