package com.qlhp.auth.service;

import com.qlhp.auth.dto.ChangePasswordRequest;
import com.qlhp.auth.dto.LoginRequest;
import com.qlhp.auth.dto.LoginResponse;
import com.qlhp.auth.dto.UserProfileDto;
import com.qlhp.auth.model.AppUser;
import com.qlhp.auth.repository.AppUserRepository;
import com.qlhp.auth.security.JwtTokenProvider;
import com.qlhp.auth.security.Pbkdf2PasswordEncoder;
import com.qlhp.common.AppException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuthService {

    private final AppUserRepository appUserRepository;
    private final Pbkdf2PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(AppUserRepository appUserRepository,
                       Pbkdf2PasswordEncoder passwordEncoder,
                       JwtTokenProvider jwtTokenProvider) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /**
     * Xác thực thông tin đăng nhập và sinh JWT Token.
     */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        if (request.getUsername() == null || request.getUsername().trim().isEmpty() ||
            request.getPassword() == null || request.getPassword().isEmpty()) {
            throw new AppException("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu", HttpStatus.BAD_REQUEST);
        }

        String username = request.getUsername().trim();

        // 1. Tìm tài khoản trong database
        AppUser user = appUserRepository.findByUserNameIgnoreCase(username)
                .orElseThrow(() -> new AppException("Tên đăng nhập hoặc mật khẩu không chính xác", HttpStatus.UNAUTHORIZED));

        // 2. Kiểm tra trạng thái tài khoản
        if (Boolean.FALSE.equals(user.getAccountStatus())) {
            throw new AppException("Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên.", HttpStatus.FORBIDDEN);
        }

        // 3. Kiểm tra mật khẩu băm PBKDF2 khớp hoàn toàn với CSDL cũ
        boolean matches = passwordEncoder.matches(
                request.getPassword(),
                user.getPasswordHash(),
                user.getPasswordSalt(),
                user.getHashIterations()
        );

        if (!matches) {
            throw new AppException("Tên đăng nhập hoặc mật khẩu không chính xác", HttpStatus.UNAUTHORIZED);
        }

        // 4. Lấy danh sách Roles và Tên hiển thị
        List<String> roles = appUserRepository.findRoleCodesByUserId(user.getUserId());
        if (roles.isEmpty()) {
            throw new AppException("Tài khoản chưa được cấp vai trò. Vui lòng liên hệ quản trị viên.", HttpStatus.FORBIDDEN);
        }
        String primaryRole = roles.get(0);
        String displayName = appUserRepository.findDisplayNameByUserId(user.getUserId());
        if (displayName == null || displayName.trim().isEmpty()) {
            displayName = user.getUserName();
        }

        // 5. Sinh JWT Token
        String accessToken = jwtTokenProvider.generateToken(
                user.getUserId(),
                user.getUserName(),
                primaryRole,
                roles,
                displayName,
                user.getStudentId(),
                user.getTeacherId()
        );

        // 6. Đóng gói UserProfileDto
        UserProfileDto profileDto = new UserProfileDto(
                user.getUserId(),
                user.getUserName(),
                displayName,
                primaryRole,
                roles,
                user.getStudentId(),
                user.getTeacherId(),
                user.getAccountStatus()
        );

        return new LoginResponse(
                accessToken,
                "Bearer",
                jwtTokenProvider.getExpirationMs(),
                profileDto
        );
    }

    /**
     * Lấy thông tin người dùng hiện tại theo tên tài khoản.
     */
    @Transactional(readOnly = true)
    public UserProfileDto getCurrentUser(String username) {
        AppUser user = appUserRepository.findByUserNameIgnoreCase(username)
                .orElseThrow(() -> new AppException("Không tìm thấy thông tin người dùng", HttpStatus.NOT_FOUND));

        List<String> roles = appUserRepository.findRoleCodesByUserId(user.getUserId());
        if (!Boolean.TRUE.equals(user.getAccountStatus()) || roles.isEmpty()) {
            throw new AppException("Tài khoản hiện không được phép truy cập hệ thống.", HttpStatus.FORBIDDEN);
        }
        String primaryRole = roles.get(0);
        String displayName = appUserRepository.findDisplayNameByUserId(user.getUserId());
        if (displayName == null || displayName.trim().isEmpty()) {
            displayName = user.getUserName();
        }

        return new UserProfileDto(
                user.getUserId(),
                user.getUserName(),
                displayName,
                primaryRole,
                roles,
                user.getStudentId(),
                user.getTeacherId(),
                user.getAccountStatus()
        );
    }

    /**
     * Đổi mật khẩu tài khoản người dùng.
     */
    @Transactional
    public void changePassword(String username, ChangePasswordRequest request) {
        if (request.getNewPassword() == null || request.getNewPassword().length() < 8) {
            throw new AppException("Mật khẩu mới phải có độ dài ít nhất 8 ký tự", HttpStatus.BAD_REQUEST);
        }

        AppUser user = appUserRepository.findByUserNameIgnoreCase(username)
                .orElseThrow(() -> new AppException("Không tìm thấy thông tin tài khoản", HttpStatus.NOT_FOUND));

        // Kiểm tra mật khẩu cũ
        boolean matches = passwordEncoder.matches(
                request.getOldPassword(),
                user.getPasswordHash(),
                user.getPasswordSalt(),
                user.getHashIterations()
        );

        if (!matches) {
            throw new AppException("Mật khẩu hiện tại không chính xác", HttpStatus.BAD_REQUEST);
        }

        // Sinh salt mới và băm mật khẩu mới
        byte[] newSalt = passwordEncoder.generateSalt();
        int iterations = user.getHashIterations() != null ? user.getHashIterations() : Pbkdf2PasswordEncoder.DEFAULT_ITERATIONS;
        byte[] newHash = passwordEncoder.derivePasswordHash(request.getNewPassword().toCharArray(), newSalt, iterations);

        user.setPasswordHash(newHash);
        user.setPasswordSalt(newSalt);
        user.setUpdatedAt(LocalDateTime.now());

        appUserRepository.save(user);
    }
}
