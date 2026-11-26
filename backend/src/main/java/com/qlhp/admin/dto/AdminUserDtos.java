package com.qlhp.admin.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class AdminUserDtos {
    private AdminUserDtos() {}
    public record Person(int personId, Integer userId, String code, String fullName, String email,
                         String phone, String className, String username, Boolean accountActive,
                         String academicStatus, Boolean tuitionBlocked, LocalDate dateOfBirth, LocalDateTime accountCreatedAt,
                         String trainingSystem, Integer classId, String gender, String address, String facultyName) {}
    public record AccountStatus(boolean active) {}
    public record PasswordReset(@Size(min=8,max=128) String newPassword) {}
    public record StudentProfile(@NotBlank @Size(max=20) @Pattern(regexp="[A-Za-z0-9._-]+") String code,
                                 @NotBlank @Size(max=150) String fullName, @Email @Size(max=150) String email,
                                 @Positive Integer classId, @NotBlank @Size(max=50) String trainingSystem,
                                 LocalDate dateOfBirth, @Pattern(regexp="Nam|Nữ|Khác") String gender, @Size(max=300) String address) {}
    public record StudentStatus(@NotBlank @Pattern(regexp="ACTIVE|WARNING_1|WARNING_2|SUSPENDED|RESERVED|GRADUATED|WITHDRAWN") String academicStatus, boolean tuitionBlocked) {}
    public record TeacherProfile(@NotBlank @Size(max=150) String fullName, @Email @NotBlank @Size(max=150) String email,
                                 @Size(max=30) String phone) {}
    public record TeacherCreate(@NotBlank @Pattern(regexp="[A-Za-z0-9._-]{4,20}") String username,
                                @NotBlank @Size(max=150) String fullName, @Email @NotBlank @Size(max=150) String email,
                                @Size(max=30) String phone, @NotBlank @Size(min=8,max=128) String password) {}
}
