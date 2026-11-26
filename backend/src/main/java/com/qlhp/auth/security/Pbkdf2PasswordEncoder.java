package com.qlhp.auth.security;

import org.springframework.stereotype.Component;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

@Component
public class Pbkdf2PasswordEncoder {

    public static final int DEFAULT_ITERATIONS = 310_000;
    public static final int SALT_BYTES = 16;
    public static final int HASH_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /**
     * Sinh salt ngẫu nhiên 16 bytes.
     */
    public byte[] generateSalt() {
        byte[] salt = new byte[SALT_BYTES];
        SECURE_RANDOM.nextBytes(salt);
        return salt;
    }

    /**
     * Băm mật khẩu sử dụng PBKDF2WithHmacSHA256 (Tương thích 100% với CSDL v4 hiện tại).
     */
    public byte[] derivePasswordHash(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, HASH_BYTES * 8);
        try {
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return skf.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Không thể tạo băm PBKDF2: " + e.getMessage(), e);
        } finally {
            spec.clearPassword();
        }
    }

    /**
     * So sánh mật khẩu nhập vào với mật khẩu đã lưu trong database.
     */
    public boolean matches(String rawPassword, byte[] expectedHash, byte[] salt, int iterations) {
        if (rawPassword == null || expectedHash == null || salt == null || iterations <= 0) {
            return false;
        }
        char[] passwordChars = rawPassword.toCharArray();
        try {
            byte[] actualHash = derivePasswordHash(passwordChars, salt, iterations);
            return MessageDigest.isEqual(expectedHash, actualHash);
        } finally {
            Arrays.fill(passwordChars, '\0');
        }
    }
}
