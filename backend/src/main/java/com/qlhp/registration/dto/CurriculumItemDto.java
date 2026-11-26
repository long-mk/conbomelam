package com.qlhp.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

public class CurriculumItemDto {

    @Schema(description = "ID môn học", example = "1")
    private Integer subjectId;

    @Schema(description = "Mã môn học", example = "IT202")
    private String subjectCode;

    @Schema(description = "Tên môn học", example = "Cơ sở dữ liệu")
    private String subjectName;

    @Schema(description = "Số tín chỉ", example = "3.0")
    private BigDecimal credits;

    @Schema(description = "Học kỳ theo kế hoạch", example = "3")
    private Integer semesterPlan;

    @Schema(description = "Loại môn (Bắt buộc / Tự chọn)", example = "COMPULSORY")
    private String courseType;

    @Schema(description = "Môn tiên quyết (nếu có)", example = "IT101")
    private String prerequisite;

    @Schema(description = "Trạng thái tích lũy của sinh viên", example = "PASSED")
    private String status;

    public CurriculumItemDto() {}

    public CurriculumItemDto(Integer subjectId, String subjectCode, String subjectName,
                             BigDecimal credits, Integer semesterPlan, String courseType,
                             String prerequisite, String status) {
        this.subjectId = subjectId;
        this.subjectCode = subjectCode;
        this.subjectName = subjectName;
        this.credits = credits;
        this.semesterPlan = semesterPlan;
        this.courseType = courseType;
        this.prerequisite = prerequisite;
        this.status = status;
    }

    public Integer getSubjectId() { return subjectId; }
    public void setSubjectId(Integer subjectId) { this.subjectId = subjectId; }

    public String getSubjectCode() { return subjectCode; }
    public void setSubjectCode(String subjectCode) { this.subjectCode = subjectCode; }

    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName; }

    public BigDecimal getCredits() { return credits; }
    public void setCredits(BigDecimal credits) { this.credits = credits; }

    public Integer getSemesterPlan() { return semesterPlan; }
    public void setSemesterPlan(Integer semesterPlan) { this.semesterPlan = semesterPlan; }

    public String getCourseType() { return courseType; }
    public void setCourseType(String courseType) { this.courseType = courseType; }

    public String getPrerequisite() { return prerequisite; }
    public void setPrerequisite(String prerequisite) { this.prerequisite = prerequisite; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
