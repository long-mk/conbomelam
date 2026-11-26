package com.qlhp.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class StudentBlockRequest {

    @NotNull(message = "Mã sinh viên không được để trống")
    @Schema(description = "ID sinh viên cần thay đổi quyền ĐKHP", example = "2")
    private Integer studentId;

    @NotNull(message = "Trạng thái khóa không được để trống")
    @Schema(description = "true: Khóa ĐKHP, false: Mở khóa ĐKHP", example = "true")
    private Boolean blocked;

    @Size(max = 500, message = "Lý do tối đa 500 ký tự")
    @Schema(description = "Lý do khóa hoặc mở khóa", example = "Nợ học phí kéo dài quá hạn quy định")
    private String reason;

    public StudentBlockRequest() {}

    public StudentBlockRequest(Integer studentId, Boolean blocked, String reason) {
        this.studentId = studentId;
        this.blocked = blocked;
        this.reason = reason;
    }

    public Integer getStudentId() { return studentId; }
    public void setStudentId(Integer studentId) { this.studentId = studentId; }

    public Boolean getBlocked() { return blocked; }
    public void setBlocked(Boolean blocked) { this.blocked = blocked; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
