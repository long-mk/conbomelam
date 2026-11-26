package com.qlhp.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class RegisterRequest {

    @Schema(description = "ID lớp học phần cần đăng ký", example = "10")
    @NotNull(message = "Mã lớp học phần không được để trống")
    @Positive(message = "Mã lớp học phần không hợp lệ")
    private Integer sectionId;

    @Schema(description = "ID đợt đăng ký sinh viên đã chọn (quyết định hạn mức tín chỉ áp dụng)", example = "3")
    @NotNull(message = "Mã đợt đăng ký không được để trống")
    @Positive(message = "Mã đợt đăng ký không hợp lệ")
    private Integer periodId;

    public RegisterRequest() {}

    public RegisterRequest(Integer sectionId, Integer periodId) {
        this.sectionId = sectionId;
        this.periodId = periodId;
    }

    public Integer getSectionId() {
        return sectionId;
    }

    public void setSectionId(Integer sectionId) {
        this.sectionId = sectionId;
    }

    public Integer getPeriodId() {
        return periodId;
    }

    public void setPeriodId(Integer periodId) {
        this.periodId = periodId;
    }
}
