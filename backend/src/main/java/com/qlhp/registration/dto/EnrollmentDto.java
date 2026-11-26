package com.qlhp.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

public class EnrollmentDto {

    @Schema(description = "Mã số đăng ký", example = "101")
    private Long enrollmentId;

    @Schema(description = "ID lớp học phần", example = "10")
    private Integer sectionId;

    @Schema(description = "Mã môn học", example = "IT203")
    private String subjectCode;

    @Schema(description = "Tên môn học", example = "Lập trình hướng đối tượng Java")
    private String subjectName;

    @Schema(description = "Số tín chỉ", example = "3.0")
    private BigDecimal credits;

    @Schema(description = "Mã lớp học phần", example = "SEC-IT203-01")
    private String sectionCode;

    @Schema(description = "Tên giảng viên", example = "Nguyễn Minh An")
    private String teacherName;

    @Schema(description = "Học kỳ và năm học", example = "Học kỳ 2 (2024-2025)")
    private String semesterLabel;

    @Schema(description = "Trạng thái đăng ký", example = "CONFIRMED")
    private String enrollmentStatus;

    @Schema(description = "ID đợt đăng ký", example = "1")
    private Integer registrationPeriodId;

    @Schema(description = "ID học kỳ", example = "2")
    private Integer semesterId;

    public EnrollmentDto() {}

    public EnrollmentDto(Long enrollmentId, Integer sectionId, String subjectCode,
                         String subjectName, BigDecimal credits, String sectionCode,
                         String teacherName, String semesterLabel, String enrollmentStatus,
                         Integer registrationPeriodId, Integer semesterId) {
        this.enrollmentId = enrollmentId;
        this.sectionId = sectionId;
        this.subjectCode = subjectCode;
        this.subjectName = subjectName;
        this.credits = credits;
        this.sectionCode = sectionCode;
        this.teacherName = teacherName;
        this.semesterLabel = semesterLabel;
        this.enrollmentStatus = enrollmentStatus;
        this.registrationPeriodId = registrationPeriodId;
        this.semesterId = semesterId;
    }

    public Long getEnrollmentId() { return enrollmentId; }
    public void setEnrollmentId(Long enrollmentId) { this.enrollmentId = enrollmentId; }

    public Integer getSectionId() { return sectionId; }
    public void setSectionId(Integer sectionId) { this.sectionId = sectionId; }

    public String getSubjectCode() { return subjectCode; }
    public void setSubjectCode(String subjectCode) { this.subjectCode = subjectCode; }

    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName; }

    public BigDecimal getCredits() { return credits; }
    public void setCredits(BigDecimal credits) { this.credits = credits; }

    public String getSectionCode() { return sectionCode; }
    public void setSectionCode(String sectionCode) { this.sectionCode = sectionCode; }

    public String getTeacherName() { return teacherName; }
    public void setTeacherName(String teacherName) { this.teacherName = teacherName; }

    public String getSemesterLabel() { return semesterLabel; }
    public void setSemesterLabel(String semesterLabel) { this.semesterLabel = semesterLabel; }

    public String getEnrollmentStatus() { return enrollmentStatus; }
    public void setEnrollmentStatus(String enrollmentStatus) { this.enrollmentStatus = enrollmentStatus; }

    public Integer getRegistrationPeriodId() { return registrationPeriodId; }
    public void setRegistrationPeriodId(Integer registrationPeriodId) { this.registrationPeriodId = registrationPeriodId; }

    public Integer getSemesterId() { return semesterId; }
    public void setSemesterId(Integer semesterId) { this.semesterId = semesterId; }
}
