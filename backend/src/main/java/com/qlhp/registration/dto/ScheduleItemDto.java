package com.qlhp.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public class ScheduleItemDto {

    @Schema(description = "Mã môn học", example = "IT203")
    private String subjectCode;

    @Schema(description = "Tên môn học", example = "Lập trình hướng đối tượng Java")
    private String subjectName;

    @Schema(description = "Mã lớp học phần", example = "SEC-IT203-01")
    private String sectionCode;

    @Schema(description = "Thứ trong tuần (2: Thứ 2, ..., 8: Chủ nhật)", example = "2")
    private Integer dayOfWeek;

    @Schema(description = "Tiết bắt đầu", example = "1")
    private Integer startPeriod;

    @Schema(description = "Tiết kết thúc", example = "3")
    private Integer endPeriod;

    @Schema(description = "Tuần bắt đầu", example = "1")
    private Integer startWeek;

    @Schema(description = "Tuần kết thúc", example = "16")
    private Integer endWeek;

    @Schema(description = "Mẫu tuần học (ALL, EVEN, ODD)", example = "ALL")
    private String weekPattern;

    @Schema(description = "Phòng học", example = "A1-101")
    private String roomCode;

    @Schema(description = "Giảng viên", example = "Nguyễn Minh An")
    private String teacherName;

    public ScheduleItemDto() {}

    public ScheduleItemDto(String subjectCode, String subjectName, String sectionCode,
                           Integer dayOfWeek, Integer startPeriod, Integer endPeriod,
                           Integer startWeek, Integer endWeek, String weekPattern,
                           String roomCode, String teacherName) {
        this.subjectCode = subjectCode;
        this.subjectName = subjectName;
        this.sectionCode = sectionCode;
        this.dayOfWeek = dayOfWeek;
        this.startPeriod = startPeriod;
        this.endPeriod = endPeriod;
        this.startWeek = startWeek;
        this.endWeek = endWeek;
        this.weekPattern = weekPattern;
        this.roomCode = roomCode;
        this.teacherName = teacherName;
    }

    public String getSubjectCode() { return subjectCode; }
    public void setSubjectCode(String subjectCode) { this.subjectCode = subjectCode; }

    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName; }

    public String getSectionCode() { return sectionCode; }
    public void setSectionCode(String sectionCode) { this.sectionCode = sectionCode; }

    public Integer getDayOfWeek() { return dayOfWeek; }
    public void setDayOfWeek(Integer dayOfWeek) { this.dayOfWeek = dayOfWeek; }

    public Integer getStartPeriod() { return startPeriod; }
    public void setStartPeriod(Integer startPeriod) { this.startPeriod = startPeriod; }

    public Integer getEndPeriod() { return endPeriod; }
    public void setEndPeriod(Integer endPeriod) { this.endPeriod = endPeriod; }

    public Integer getStartWeek() { return startWeek; }
    public void setStartWeek(Integer startWeek) { this.startWeek = startWeek; }

    public Integer getEndWeek() { return endWeek; }
    public void setEndWeek(Integer endWeek) { this.endWeek = endWeek; }

    public String getWeekPattern() { return weekPattern; }
    public void setWeekPattern(String weekPattern) { this.weekPattern = weekPattern; }

    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }

    public String getTeacherName() { return teacherName; }
    public void setTeacherName(String teacherName) { this.teacherName = teacherName; }
}
