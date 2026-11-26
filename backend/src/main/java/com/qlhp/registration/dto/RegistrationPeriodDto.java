package com.qlhp.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public class RegistrationPeriodDto {

    @Schema(description = "ID đợt đăng ký", example = "1")
    private Integer periodId;

    @Schema(description = "ID học kỳ", example = "2")
    private Integer semesterId;

    @Schema(description = "Tên đợt đăng ký", example = "Đợt đăng ký chính quy HK2 (2024-2025)")
    private String periodName;

    @Schema(description = "Tên học kỳ và năm học", example = "Học kỳ 2 (2024-2025)")
    private String semesterLabel;

    @Schema(description = "Số tín chỉ tối thiểu", example = "10")
    private Integer minCredits;

    @Schema(description = "Số tín chỉ tối đa", example = "24")
    private Integer maxCredits;

    public RegistrationPeriodDto() {}

    public RegistrationPeriodDto(Integer periodId, Integer semesterId, String periodName,
                                 String semesterLabel, Integer minCredits, Integer maxCredits) {
        this.periodId = periodId;
        this.semesterId = semesterId;
        this.periodName = periodName;
        this.semesterLabel = semesterLabel;
        this.minCredits = minCredits;
        this.maxCredits = maxCredits;
    }

    public Integer getPeriodId() { return periodId; }
    public void setPeriodId(Integer periodId) { this.periodId = periodId; }

    public Integer getSemesterId() { return semesterId; }
    public void setSemesterId(Integer semesterId) { this.semesterId = semesterId; }

    public String getPeriodName() { return periodName; }
    public void setPeriodName(String periodName) { this.periodName = periodName; }

    public String getSemesterLabel() { return semesterLabel; }
    public void setSemesterLabel(String semesterLabel) { this.semesterLabel = semesterLabel; }

    public Integer getMinCredits() { return minCredits; }
    public void setMinCredits(Integer minCredits) { this.minCredits = minCredits; }

    public Integer getMaxCredits() { return maxCredits; }
    public void setMaxCredits(Integer maxCredits) { this.maxCredits = maxCredits; }
}
