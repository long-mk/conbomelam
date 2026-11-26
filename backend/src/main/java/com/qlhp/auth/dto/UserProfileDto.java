package com.qlhp.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public class UserProfileDto {

    @Schema(description = "ID người dùng trong bảng APP_USER", example = "1")
    private Integer userId;

    @Schema(description = "Tên đăng nhập do đơn vị cấp")
    private String username;

    @Schema(description = "Họ và tên hiển thị", example = "Nguyễn Văn An")
    private String displayName;

    @Schema(description = "Vai trò chính", example = "STUDENT")
    private String role;

    @Schema(description = "Danh sách tất cả vai trò được phân quyền", example = "[\"STUDENT\"]")
    private List<String> roles;

    @Schema(description = "ID sinh viên nếu là tài khoản sinh viên", example = "1")
    private Integer studentId;

    @Schema(description = "ID giảng viên nếu là tài khoản giảng viên", example = "null")
    private Integer teacherId;

    @Schema(description = "Trạng thái kích hoạt tài khoản", example = "true")
    private Boolean accountStatus;

    public UserProfileDto() {}

    public UserProfileDto(Integer userId, String username, String displayName, String role,
                          List<String> roles, Integer studentId, Integer teacherId, Boolean accountStatus) {
        this.userId = userId;
        this.username = username;
        this.displayName = displayName;
        this.role = role;
        this.roles = roles;
        this.studentId = studentId;
        this.teacherId = teacherId;
        this.accountStatus = accountStatus;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public List<String> getRoles() {
        return roles;
    }

    public void setRoles(List<String> roles) {
        this.roles = roles;
    }

    public Integer getStudentId() {
        return studentId;
    }

    public void setStudentId(Integer studentId) {
        this.studentId = studentId;
    }

    public Integer getTeacherId() {
        return teacherId;
    }

    public void setTeacherId(Integer teacherId) {
        this.teacherId = teacherId;
    }

    public Boolean getAccountStatus() {
        return accountStatus;
    }

    public void setAccountStatus(Boolean accountStatus) {
        this.accountStatus = accountStatus;
    }
}
