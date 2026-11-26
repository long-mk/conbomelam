package com.qlhp.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ReceiptDto {

    @Schema(description = "ID biên lai", example = "101")
    private Long receiptId;

    @Schema(description = "Mã số biên lai điện tử", example = "REC-202502-00042")
    private String receiptCode;

    @Schema(description = "ID học kỳ", example = "2")
    private Integer semesterId;

    @Schema(description = "Tên học kỳ & năm học", example = "Học kỳ 2 (2024-2025)")
    private String semesterLabel;

    @Schema(description = "ID sinh viên", example = "2")
    private Integer studentId;

    @Schema(description = "Mã số sinh viên do đơn vị cấp")
    private String studentCode;

    @Schema(description = "Họ và tên sinh viên", example = "Nguyễn Văn An")
    private String studentName;

    @Schema(description = "Email sinh viên", example = "an.nv@student.edu.vn")
    private String email;

    @Schema(description = "Lớp học sinh viên", example = "22CNTT1")
    private String className;

    @Schema(description = "Ngành học", example = "Công nghệ thông tin")
    private String majorName;

    @Schema(description = "Số tiền thanh toán", example = "2500000.00")
    private BigDecimal amountPaid;

    @Schema(description = "Số tiền viết bằng chữ tiếng Việt", example = "Hai triệu năm trăm nghìn đồng chẵn")
    private String amountInWords;

    @Schema(description = "Phương thức thanh toán", example = "BANK_TRANSFER")
    private String paymentMethod;

    @Schema(description = "Trạng thái thanh toán (PENDING, SUCCESS, REJECTED, VOID)", example = "SUCCESS")
    private String paymentStatus;

    @Schema(description = "Thời điểm thực hiện giao dịch")
    private LocalDateTime paymentDate;

    @Schema(description = "Mã tham chiếu ngân hàng", example = "FT240502918239")
    private String referenceCode;

    @Schema(description = "Ghi chú giao dịch")
    private String note;

    @Schema(description = "Người xác thực / duyệt giao dịch", example = "Nguyễn Thị Thu (Kế toán)")
    private String verifiedByName;

    @Schema(description = "Lý do từ chối (nếu bị từ chối)")
    private String verificationReason;

    @Schema(description = "Tổng học phí phải nộp của kỳ", example = "5250000.00")
    private BigDecimal netAmount;

    @Schema(description = "Tổng số tiền đã tích lũy nộp của kỳ", example = "2500000.00")
    private BigDecimal tuitionPaidAmount;

    public ReceiptDto() {}

    public Long getReceiptId() { return receiptId; }
    public void setReceiptId(Long receiptId) { this.receiptId = receiptId; }

    public String getReceiptCode() { return receiptCode; }
    public void setReceiptCode(String receiptCode) { this.receiptCode = receiptCode; }

    public Integer getSemesterId() { return semesterId; }
    public void setSemesterId(Integer semesterId) { this.semesterId = semesterId; }

    public String getSemesterLabel() { return semesterLabel; }
    public void setSemesterLabel(String semesterLabel) { this.semesterLabel = semesterLabel; }

    public Integer getStudentId() { return studentId; }
    public void setStudentId(Integer studentId) { this.studentId = studentId; }

    public String getStudentCode() { return studentCode; }
    public void setStudentCode(String studentCode) { this.studentCode = studentCode; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getClassName() { return className; }
    public void setClassName(String className) { this.className = className; }

    public String getMajorName() { return majorName; }
    public void setMajorName(String majorName) { this.majorName = majorName; }

    public BigDecimal getAmountPaid() { return amountPaid; }
    public void setAmountPaid(BigDecimal amountPaid) { this.amountPaid = amountPaid; }

    public String getAmountInWords() { return amountInWords; }
    public void setAmountInWords(String amountInWords) { this.amountInWords = amountInWords; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }

    public LocalDateTime getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDateTime paymentDate) { this.paymentDate = paymentDate; }

    public String getReferenceCode() { return referenceCode; }
    public void setReferenceCode(String referenceCode) { this.referenceCode = referenceCode; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public String getVerifiedByName() { return verifiedByName; }
    public void setVerifiedByName(String verifiedByName) { this.verifiedByName = verifiedByName; }

    public String getVerificationReason() { return verificationReason; }
    public void setVerificationReason(String verificationReason) { this.verificationReason = verificationReason; }

    public BigDecimal getNetAmount() { return netAmount; }
    public void setNetAmount(BigDecimal netAmount) { this.netAmount = netAmount; }

    public BigDecimal getTuitionPaidAmount() { return tuitionPaidAmount; }
    public void setTuitionPaidAmount(BigDecimal tuitionPaidAmount) { this.tuitionPaidAmount = tuitionPaidAmount; }
}
