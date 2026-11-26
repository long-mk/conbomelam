package com.qlhp.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Tai vu ghi nhan mot khoan TIEN DA THU khong con nam giu nua (da hoan lien
 * ngoai he thong hoac bu tru sang cong no khac): giam PaidAmount cua ky.
 * Khong tao bien lai, khong doi trang thai bien lai cu (khong phai VOID).
 */
public class TuitionAdjustmentRequest {

    @NotNull(message = "Mã sinh viên không được để trống")
    @Positive(message = "Mã sinh viên không hợp lệ")
    @Schema(description = "ID sinh viên", example = "2")
    private Integer studentId;

    @NotNull(message = "Học kỳ không được để trống")
    @Positive(message = "Mã học kỳ không hợp lệ")
    @Schema(description = "ID học kỳ cần điều chỉnh", example = "4")
    private Integer semesterId;

    @NotNull(message = "Số tiền điều chỉnh không được để trống")
    @DecimalMin(value = "1000", message = "Số tiền điều chỉnh tối thiểu là 1,000 VNĐ")
    @Digits(integer = 16, fraction = 2, message = "Số tiền điều chỉnh không hợp lệ")
    @Schema(description = "Số tiền đã thu nay giải phóng (hoàn/bù trừ ngoài hệ thống)", example = "720000")
    private BigDecimal amount;

    @NotBlank(message = "Bắt buộc ghi rõ lý do điều chỉnh")
    @Size(max = 500, message = "Lý do không được quá 500 ký tự")
    @Schema(description = "Lý do (ví dụ: hoàn tiền hủy môn BA101, phiếu UNC-123)", example = "Hoàn tiền do sinh viên rút học phần BA101")
    private String reason;

    public TuitionAdjustmentRequest() {}

    public Integer getStudentId() { return studentId; }
    public void setStudentId(Integer studentId) { this.studentId = studentId; }

    public Integer getSemesterId() { return semesterId; }
    public void setSemesterId(Integer semesterId) { this.semesterId = semesterId; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
