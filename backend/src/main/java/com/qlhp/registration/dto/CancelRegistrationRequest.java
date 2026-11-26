package com.qlhp.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public class CancelRegistrationRequest {

    @Size(max = 500, message = "Lý do tối đa 500 ký tự")
    @Schema(description = "Lý do hủy học phần", example = "Trùng lịch cá nhân hoặc đổi nguyện vọng")
    private String reason;

    public CancelRegistrationRequest() {}

    public CancelRegistrationRequest(String reason) {
        this.reason = reason;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
