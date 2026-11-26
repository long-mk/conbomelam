package com.qlhp.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

public class DebtSummaryDto {

    @Schema(description = "Tổng học phí phát sinh toàn trường", example = "450000000.00")
    private BigDecimal totalGross;

    @Schema(description = "Tổng số tiền đã thu vào ngân quỹ", example = "380000000.00")
    private BigDecimal totalPaid;

    @Schema(description = "Tổng dư nợ còn phải thu", example = "70000000.00")
    private BigDecimal totalDebt;

    @Schema(description = "Tổng số sinh viên còn nợ học phí", example = "24")
    private int totalStudentsInDebt;

    @Schema(description = "Tổng số sinh viên đang bị khóa quyền ĐKHP", example = "8")
    private int totalStudentsBlocked;

    public DebtSummaryDto() {}

    public DebtSummaryDto(BigDecimal totalGross, BigDecimal totalPaid, BigDecimal totalDebt, int totalStudentsInDebt, int totalStudentsBlocked) {
        this.totalGross = totalGross;
        this.totalPaid = totalPaid;
        this.totalDebt = totalDebt;
        this.totalStudentsInDebt = totalStudentsInDebt;
        this.totalStudentsBlocked = totalStudentsBlocked;
    }

    public BigDecimal getTotalGross() { return totalGross; }
    public void setTotalGross(BigDecimal totalGross) { this.totalGross = totalGross; }

    public BigDecimal getTotalPaid() { return totalPaid; }
    public void setTotalPaid(BigDecimal totalPaid) { this.totalPaid = totalPaid; }

    public BigDecimal getTotalDebt() { return totalDebt; }
    public void setTotalDebt(BigDecimal totalDebt) { this.totalDebt = totalDebt; }

    public int getTotalStudentsInDebt() { return totalStudentsInDebt; }
    public void setTotalStudentsInDebt(int totalStudentsInDebt) { this.totalStudentsInDebt = totalStudentsInDebt; }

    public int getTotalStudentsBlocked() { return totalStudentsBlocked; }
    public void setTotalStudentsBlocked(int totalStudentsBlocked) { this.totalStudentsBlocked = totalStudentsBlocked; }
}
