package com.qlhp.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public class ChangeSectionRequest {

    @NotNull(message = "Mã đăng ký học phần không được để trống")
    @Schema(description = "ID đăng ký học phần hiện tại cần đổi", example = "5")
    private Long enrollmentId;

    @NotNull(message = "Mã lớp học phần mới không được để trống")
    @Schema(description = "ID lớp học phần mới muốn chuyển sang", example = "12")
    private Integer newSectionId;

    public ChangeSectionRequest() {}

    public ChangeSectionRequest(Long enrollmentId, Integer newSectionId) {
        this.enrollmentId = enrollmentId;
        this.newSectionId = newSectionId;
    }

    public Long getEnrollmentId() {
        return enrollmentId;
    }

    public void setEnrollmentId(Long enrollmentId) {
        this.enrollmentId = enrollmentId;
    }

    public Integer getNewSectionId() {
        return newSectionId;
    }

    public void setNewSectionId(Integer newSectionId) {
        this.newSectionId = newSectionId;
    }
}
