package com.qlhp.payment.dto;

/**
 * Thông tin tài khoản nhận học phí, cấp phát từ cấu hình ứng dụng thay vì hardcode
 * trong frontend. Nhom nay doi khi truong doi ngan hang / so tai khoan; neu nam
 * trong file .tsx thi moi lan doi phai rebuild va redeploy toan bo FE.
 *
 * <p>qrUrl van co the tro den asset tinh trong /public (mac dinh giu ngan han vi
 * ma QR hien tai la anh dinh). Khi ngan hang cap QR dong theo tai khoan, chi can
 * tro qrUrl sang URL QR VietQR va khong doi mot dong code FE nao.
 */
public record PaymentConfigDto(
        String qrUrl,
        String bankName,
        String accountNumber,
        String accountHolder) {
}
