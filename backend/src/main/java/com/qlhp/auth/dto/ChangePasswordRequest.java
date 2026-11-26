package com.qlhp.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public class ChangePasswordRequest {

    @Schema(description = "Mật khẩu hiện tại")
    private String oldPassword;

    @Schema(description = "Mật khẩu mới (ít nhất 8 ký tự)")
    private String newPassword;

    public ChangePasswordRequest() {}

    public ChangePasswordRequest(String oldPassword, String newPassword) {
        this.oldPassword = oldPassword;
        this.newPassword = newPassword;
    }

    public String getOldPassword() {
        return oldPassword;
    }

    public void setOldPassword(String oldPassword) {
        this.oldPassword = oldPassword;
    }

    public String getNewPassword() {
        return newPassword;
    }

    public void setNewPassword(String newPassword) {
        this.newPassword = newPassword;
    }
}
