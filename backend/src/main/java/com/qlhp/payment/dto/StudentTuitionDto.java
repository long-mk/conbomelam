package com.qlhp.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

public class StudentTuitionDto {

    @Schema(description = "ID công nợ học phí", example = "10")
    private Long tuitionId;

    @Schema(description = "ID học kỳ", example = "2")
    private Integer semesterId;

    @Schema(description = "Tên học kỳ & năm học", example = "Học kỳ 2 (2024-2025)")
    private String semesterLabel;

    @Schema(description = "Tổng số tín chỉ đăng ký", example = "15.0")
    private BigDecimal totalCredits;

    @Schema(description = "Tổng học phí ban đầu", example = "5250000.00")
    private BigDecimal grossAmount;

    @Schema(description = "Số tiền phải nộp", example = "5250000.00")
    private BigDecimal netAmount;

    @Schema(description = "Số tiền đã thanh toán", example = "3000000.00")
    private BigDecimal paidAmount;

    @Schema(description = "Dư nợ còn lại phải nộp", example = "2250000.00")
    private BigDecimal balance;

    @Schema(description = "Trạng thái công nợ (UNPAID, PARTIAL, PAID, LOCKED)", example = "PARTIAL")
    private String tuitionStatus;

    @Schema(description = "Đã bị chốt khóa sổ kế toán chưa", example = "false")
    private boolean isLocked;

    @Schema(description = "Hạn cuối nộp học phí", example = "2025-04-30")
    private LocalDate dueDate;
    private String studentCode;
    private String studentName;

    public StudentTuitionDto() {}

    public StudentTuitionDto(Long tuitionId, Integer semesterId, String semesterLabel,
                             BigDecimal totalCredits, BigDecimal grossAmount,
                             BigDecimal netAmount, BigDecimal paidAmount, BigDecimal balance,
                             String tuitionStatus, boolean isLocked, LocalDate dueDate, String studentCode, String studentName) {
        this.tuitionId = tuitionId;
        this.semesterId = semesterId;
        this.semesterLabel = semesterLabel;
        this.totalCredits = totalCredits;
        this.grossAmount = grossAmount;
        this.netAmount = netAmount;
        this.paidAmount = paidAmount;
        this.balance = balance;
        this.tuitionStatus = tuitionStatus;
        this.isLocked = isLocked;
        this.dueDate = dueDate;
        this.studentCode = studentCode;
        this.studentName = studentName;
    }

    public Long getTuitionId() { return tuitionId; }
    public void setTuitionId(Long tuitionId) { this.tuitionId = tuitionId; }

    public Integer getSemesterId() { return semesterId; }
    public void setSemesterId(Integer semesterId) { this.semesterId = semesterId; }

    public String getSemesterLabel() { return semesterLabel; }
    public void setSemesterLabel(String semesterLabel) { this.semesterLabel = semesterLabel; }

    public BigDecimal getTotalCredits() { return totalCredits; }
    public void setTotalCredits(BigDecimal totalCredits) { this.totalCredits = totalCredits; }

    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }

    public BigDecimal getNetAmount() { return netAmount; }
    public void setNetAmount(BigDecimal netAmount) { this.netAmount = netAmount; }

    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }

    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }

    public String getTuitionStatus() { return tuitionStatus; }
    public void setTuitionStatus(String tuitionStatus) { this.tuitionStatus = tuitionStatus; }

    public boolean isLocked() { return isLocked; }
    public void setLocked(boolean locked) { isLocked = locked; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getStudentCode() { return studentCode; }
    public void setStudentCode(String studentCode) { this.studentCode = studentCode; }
    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }
}
