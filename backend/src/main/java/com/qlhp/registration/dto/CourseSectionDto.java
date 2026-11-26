package com.qlhp.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

public class CourseSectionDto {

    @Schema(description = "ID lớp học phần", example = "10")
    private Integer sectionId;

    @Schema(description = "Mã lớp học phần", example = "SEC-IT203-01")
    private String sectionCode;

    @Schema(description = "Mã môn học", example = "IT203")
    private String subjectCode;

    @Schema(description = "Tên môn học", example = "Lập trình hướng đối tượng Java")
    private String subjectName;

    @Schema(description = "Số tín chỉ", example = "3.0")
    private BigDecimal credits;

    @Schema(description = "Tên giảng viên phụ trách", example = "Nguyễn Minh An")
    private String teacherName;

    @Schema(description = "Số chỗ còn trống", example = "35")
    private Integer availableSeats;

    @Schema(description = "Lịch học và phòng học", example = "T2 tiết 1-3 phòng A1-101")
    private String schedule;

    @Schema(description = "Trạng thái sinh viên hiện tại đã đăng ký lớp này chưa", example = "false")
    private Boolean isRegistered;

    @Schema(description = "ID bản ghi đăng ký nếu sinh viên đã đăng ký lớp này", example = "null")
    private Long enrollmentId;

    public CourseSectionDto() {}

    public CourseSectionDto(Integer sectionId, String sectionCode, String subjectCode,
                            String subjectName, BigDecimal credits, String teacherName,
                            Integer availableSeats, String schedule) {
        this.sectionId = sectionId;
        this.sectionCode = sectionCode;
        this.subjectCode = subjectCode;
        this.subjectName = subjectName;
        this.credits = credits;
        this.teacherName = teacherName;
        this.availableSeats = availableSeats;
        this.schedule = schedule;
        this.isRegistered = false;
    }

    public Integer getSectionId() { return sectionId; }
    public void setSectionId(Integer sectionId) { this.sectionId = sectionId; }

    public String getSectionCode() { return sectionCode; }
    public void setSectionCode(String sectionCode) { this.sectionCode = sectionCode; }

    public String getSubjectCode() { return subjectCode; }
    public void setSubjectCode(String subjectCode) { this.subjectCode = subjectCode; }

    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName; }

    public BigDecimal getCredits() { return credits; }
    public void setCredits(BigDecimal credits) { this.credits = credits; }

    public String getTeacherName() { return teacherName; }
    public void setTeacherName(String teacherName) { this.teacherName = teacherName; }

    public Integer getAvailableSeats() { return availableSeats; }
    public void setAvailableSeats(Integer availableSeats) { this.availableSeats = availableSeats; }

    public String getSchedule() { return schedule; }
    public void setSchedule(String schedule) { this.schedule = schedule; }

    public Boolean getIsRegistered() { return isRegistered; }
    public void setIsRegistered(Boolean isRegistered) { this.isRegistered = isRegistered; }

    public Long getEnrollmentId() { return enrollmentId; }
    public void setEnrollmentId(Long enrollmentId) { this.enrollmentId = enrollmentId; }
}
