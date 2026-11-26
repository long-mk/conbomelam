package com.qlhp.auth.controller;

import com.qlhp.auth.dto.ChangePasswordRequest;
import com.qlhp.auth.dto.LoginRequest;
import com.qlhp.auth.dto.LoginResponse;
import com.qlhp.auth.dto.UserProfileDto;
import com.qlhp.auth.service.AuthService;
import com.qlhp.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Xác thực & Phân quyền", description = "Các API phục vụ đăng nhập JWT, tra cứu thông tin tài khoản và đổi mật khẩu")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập hệ thống", description = "Xác thực tài khoản và mật khẩu từ CSDL SQL Server, trả về JWT Token và thông tin vai trò")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.success("Đăng nhập thành công", response));
    }

    @GetMapping("/me")
    @Operation(summary = "Lấy thông tin tài khoản hiện tại", description = "Truy xuất thông tin người dùng đang đăng nhập dựa trên JWT Bearer Token")
    public ResponseEntity<ApiResponse<UserProfileDto>> getCurrentUser(Principal principal) {
        UserProfileDto profile = authService.getCurrentUser(principal.getName());
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin người dùng thành công", profile));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Đổi mật khẩu", description = "Người dùng tự đổi mật khẩu với mật khẩu hiện tại hợp lệ")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            Principal principal,
            @RequestBody ChangePasswordRequest request) {
        authService.changePassword(principal.getName(), request);
        return ResponseEntity.ok(ApiResponse.success("Đổi mật khẩu thành công", null));
    }
}
