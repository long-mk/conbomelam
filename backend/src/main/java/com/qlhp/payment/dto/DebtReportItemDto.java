package com.qlhp.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

public class DebtReportItemDto {

    @Schema(description = "ID khoản công nợ", example = "10")
    private Long tuitionId;

    @Schema(description = "ID sinh viên", example = "2")
    private Integer studentId;

    @Schema(description = "Mã số sinh viên do đơn vị cấp")
    private String studentCode;

    @Schema(description = "Họ và tên sinh viên", example = "Nguyễn Văn An")
    private String studentName;

    @Schema(description = "Lớp hành chính", example = "22CNTT1")
    private String className;

    @Schema(description = "Học kỳ nợ học phí", example = "Học kỳ 2 (2024-2025)")
    private String semesterLabel;

    @Schema(description = "Tổng số tín chỉ đăng ký", example = "15.0")
    private BigDecimal totalCredits;

    @Schema(description = "Tổng học phí phải nộp", example = "5250000.00")
    private BigDecimal netAmount;

    @Schema(description = "Số tiền đã nộp", example = "3000000.00")
    private BigDecimal paidAmount;

    @Schema(description = "Số tiền còn nợ", example = "2250000.00")
    private BigDecimal debtAmount;

    @Schema(description = "Trạng thái công nợ (UNPAID, PARTIAL, PAID)", example = "PARTIAL")
    private String tuitionStatus;

    @Schema(description = "Đang bị khóa quyền ĐKHP hay không", example = "false")
    private boolean isTuitionBlocked;

    @Schema(description = "Snapshot công nợ đã được chốt", example = "false")
    private boolean isLocked;

    public DebtReportItemDto() {}

    public DebtReportItemDto(Long tuitionId, Integer studentId, String studentCode, String studentName,
                             String className, String semesterLabel, BigDecimal totalCredits,
                             BigDecimal netAmount, BigDecimal paidAmount, BigDecimal debtAmount,
                             String tuitionStatus, boolean isTuitionBlocked, boolean isLocked) {
        this.tuitionId = tuitionId;
        this.studentId = studentId;
        this.studentCode = studentCode;
        this.studentName = studentName;
        this.className = className;
        this.semesterLabel = semesterLabel;
        this.totalCredits = totalCredits;
        this.netAmount = netAmount;
        this.paidAmount = paidAmount;
        this.debtAmount = debtAmount;
        this.tuitionStatus = tuitionStatus;
        this.isTuitionBlocked = isTuitionBlocked;
        this.isLocked = isLocked;
    }

    public Long getTuitionId() { return tuitionId; }
    public void setTuitionId(Long tuitionId) { this.tuitionId = tuitionId; }

    public Integer getStudentId() { return studentId; }
    public void setStudentId(Integer studentId) { this.studentId = studentId; }

    public String getStudentCode() { return studentCode; }
    public void setStudentCode(String studentCode) { this.studentCode = studentCode; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getClassName() { return className; }
    public void setClassName(String className) { this.className = className; }

    public String getSemesterLabel() { return semesterLabel; }
    public void setSemesterLabel(String semesterLabel) { this.semesterLabel = semesterLabel; }

    public BigDecimal getTotalCredits() { return totalCredits; }
    public void setTotalCredits(BigDecimal totalCredits) { this.totalCredits = totalCredits; }

    public BigDecimal getNetAmount() { return netAmount; }
    public void setNetAmount(BigDecimal netAmount) { this.netAmount = netAmount; }

    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }

    public BigDecimal getDebtAmount() { return debtAmount; }
    public void setDebtAmount(BigDecimal debtAmount) { this.debtAmount = debtAmount; }

    public String getTuitionStatus() { return tuitionStatus; }
    public void setTuitionStatus(String tuitionStatus) { this.tuitionStatus = tuitionStatus; }

    public boolean isTuitionBlocked() { return isTuitionBlocked; }
    public void setTuitionBlocked(boolean tuitionBlocked) { isTuitionBlocked = tuitionBlocked; }

    public boolean isLocked() { return isLocked; }
    public void setLocked(boolean locked) { isLocked = locked; }
}
