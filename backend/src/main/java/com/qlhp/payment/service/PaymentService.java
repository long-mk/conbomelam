package com.qlhp.payment.service;

import com.qlhp.auth.model.AppUser;
import com.qlhp.auth.repository.AppUserRepository;
import com.qlhp.common.AppException;
import com.qlhp.common.NumberToWords;
import com.qlhp.payment.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Locale;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final DataSource dataSource;
    private final AppUserRepository appUserRepository;

    public PaymentService(DataSource dataSource, AppUserRepository appUserRepository) {
        this.dataSource = dataSource;
        this.appUserRepository = appUserRepository;
    }

    public Integer resolveStudentId(String username) {
        AppUser user = appUserRepository.findByUserNameIgnoreCase(username)
                .orElseThrow(() -> new AppException("Không tìm thấy tài khoản người dùng: " + username, HttpStatus.UNAUTHORIZED));
        if (user.getStudentId() == null) {
            throw new AppException("Tài khoản người dùng này không liên kết với hồ sơ sinh viên nào", HttpStatus.FORBIDDEN);
        }
        return user.getStudentId();
    }

    public Integer resolveUserId(String username) {
        return appUserRepository.findByUserNameIgnoreCase(username)
                .map(AppUser::getUserId)
                .orElseThrow(() -> new AppException("Không tìm thấy tài khoản người dùng", HttpStatus.UNAUTHORIZED));
    }

    public List<FinanceSemesterOption> getFinanceSemesters() {
        String sql = "SELECT SemesterID, SemesterName + N' (' + AcademicYear + N')' AS Label, Status FROM SEMESTER ORDER BY AcademicYear DESC, SemesterID DESC";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<FinanceSemesterOption> semesters = new ArrayList<>();
            while (rs.next()) semesters.add(new FinanceSemesterOption(rs.getInt("SemesterID"), rs.getString("Label"), rs.getString("Status")));
            return semesters;
        } catch (SQLException e) {
            log.error("Lỗi truy vấn học kỳ tài chính: {}", e.getMessage(), e);
            throw new AppException("Không thể tải danh sách học kỳ", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Chốt snapshot công nợ đã được cập nhật theo các học phần đăng ký.
     * Sau khi chốt, RegistrationService từ chối thay đổi đăng ký của kỳ này.
     */
    public int lockTuitionSnapshot(Long tuitionId) {
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement tuition = conn.prepareStatement(
                        "SELECT LockedAt FROM STUDENT_TUITION WITH (UPDLOCK, ROWLOCK) WHERE TuitionID = ?")) {
                    tuition.setLong(1, tuitionId);
                    try (ResultSet rs = tuition.executeQuery()) {
                        if (!rs.next()) {
                            throw new AppException("Không tìm thấy khoản công nợ: " + tuitionId, HttpStatus.NOT_FOUND);
                        }
                        if (rs.getTimestamp("LockedAt") != null) {
                            conn.commit();
                            return 0;
                        }
                    }
                }

                int locked;
                try (PreparedStatement ps = conn.prepareStatement("""
                        UPDATE STUDENT_TUITION
                        SET LockedAt = SYSUTCDATETIME()
                        WHERE TuitionID = ? AND LockedAt IS NULL
                        """)) {
                    ps.setLong(1, tuitionId);
                    locked = ps.executeUpdate();
                }
                conn.commit();
                return locked;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            log.error("Lỗi khi chốt snapshot công nợ {}: {}", tuitionId, e.getMessage(), e);
            throw new AppException("Không thể chốt snapshot học phí", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Tra cứu công nợ học phí các kỳ của sinh viên.
     */
    public List<StudentTuitionDto> getStudentTuitions(Integer studentId) {
        List<StudentTuitionDto> list = new ArrayList<>();
        String sql = """
            SELECT t.TuitionID, se.SemesterID, se.SemesterName + ' ' + se.AcademicYear AS SemesterLabel,
                   t.TotalCredits, t.GrossAmount, t.NetAmount, t.PaidAmount,
                   (t.NetAmount - t.PaidAmount) AS Balance, t.TuitionStatus,
                   CASE WHEN t.LockedAt IS NOT NULL THEN 1 ELSE 0 END AS IsLocked,
                   t.DueDate, st.StudentCode, st.StudentName
            FROM STUDENT_TUITION t
            JOIN SEMESTER se ON se.SemesterID = t.SemesterID
            JOIN STUDENT st ON st.StudentID = t.StudentID
            WHERE t.StudentID = ?
            ORDER BY se.AcademicYear DESC, se.SemesterID DESC
        """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new StudentTuitionDto(
                            rs.getLong("TuitionID"),
                            rs.getInt("SemesterID"),
                            rs.getString("SemesterLabel"),
                            rs.getBigDecimal("TotalCredits"),
                            rs.getBigDecimal("GrossAmount"),
                            rs.getBigDecimal("NetAmount"),
                            rs.getBigDecimal("PaidAmount"),
                            rs.getBigDecimal("Balance"),
                            rs.getString("TuitionStatus"),
                            rs.getInt("IsLocked") == 1,
                            rs.getDate("DueDate") != null ? rs.getDate("DueDate").toLocalDate() : null,
                            rs.getString("StudentCode"),
                            rs.getString("StudentName")
                    ));
                }
            }
        } catch (SQLException e) {
            log.error("Lỗi truy vấn học phí sinh viên: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tải thông tin học phí", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return list;
    }

    /**
     * Tra cứu danh sách biên lai thanh toán của sinh viên.
     */
    public List<ReceiptDto> getStudentReceipts(Integer studentId) {
        List<ReceiptDto> list = new ArrayList<>();
        String sql = """
            SELECT r.ReceiptID, r.ReceiptCode, se.SemesterID, se.SemesterName + ' ' + se.AcademicYear AS SemesterLabel,
                   s.StudentID, s.StudentCode, s.StudentName, s.Email,
                   COALESCE(c.ClassName, N'—') AS ClassName, COALESCE(m.MajorName, N'—') AS MajorName,
                   r.AmountPaid, r.PaymentMethod, r.PaymentStatus, r.PaymentDate,
                   r.ReferenceCode, r.Note, r.VerificationReason,
                   COALESCE((SELECT COALESCE(vs.StudentName, vt.TeacherName, u.UserName) FROM APP_USER vu LEFT JOIN STUDENT vs ON vs.StudentID = vu.StudentID LEFT JOIN TEACHER vt ON vt.TeacherID = vu.TeacherID WHERE vu.UserID = r.VerifiedBy), N'Hệ thống') AS VerifiedByName,
                   COALESCE(t.NetAmount, 0) AS NetAmount, COALESCE(t.PaidAmount, 0) AS TuitionPaidAmount
            FROM RECEIPT r
            JOIN STUDENT s ON s.StudentID = r.StudentID
            JOIN SEMESTER se ON se.SemesterID = r.SemesterID
            LEFT JOIN CLASS c ON c.ClassID = s.ClassID
            LEFT JOIN MAJOR m ON m.MajorID = c.MajorID
            LEFT JOIN APP_USER u ON u.UserID = r.VerifiedBy
            LEFT JOIN STUDENT_TUITION t ON t.StudentID = r.StudentID AND t.SemesterID = r.SemesterID
            WHERE r.StudentID = ?
            ORDER BY r.PaymentDate DESC, r.ReceiptID DESC
        """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapReceiptDto(rs));
                }
            }
        } catch (SQLException e) {
            log.error("Lỗi truy vấn biên lai sinh viên: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tải danh sách biên lai", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return list;
    }

    /** Sinh viên tạo yêu cầu chuyển khoản hoặc nộp tiền mặt để tài vụ đối soát thủ công. */
    public ReceiptDto createPaymentRequest(Integer studentId, PaymentRequestCreate req) {
        String method = req.getPaymentMethod() != null ? req.getPaymentMethod().toUpperCase() : "BANK_TRANSFER";
        if (!List.of("CASH", "BANK_TRANSFER").contains(method)) {
            throw new AppException("Phương thức thanh toán không hợp lệ: " + method, HttpStatus.BAD_REQUEST);
        }

        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // 1. Kiểm tra dư nợ còn lại trong kỳ
                BigDecimal due;
                String dueSql = "SELECT (NetAmount - PaidAmount) AS Balance FROM STUDENT_TUITION WITH(UPDLOCK,ROWLOCK) WHERE StudentID = ? AND SemesterID = ?";
                try (PreparedStatement ps = conn.prepareStatement(dueSql)) {
                    ps.setInt(1, studentId);
                    ps.setInt(2, req.getSemesterId());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            throw new AppException("Không tìm thấy biểu phí học kỳ chỉ định cho sinh viên.", HttpStatus.NOT_FOUND);
                        }
                        due = rs.getBigDecimal(1);
                    }
                }

                if (due.compareTo(BigDecimal.ZERO) <= 0) {
                    conn.rollback();
                    throw new AppException("Bạn đã hoàn thành toàn bộ học phí học kỳ này, không còn dư nợ cần thanh toán.", HttpStatus.BAD_REQUEST);
                }

                if (req.getAmount().compareTo(due) > 0) {
                    conn.rollback();
                    throw new AppException(String.format("Số tiền thanh toán (%s VNĐ) không được vượt quá số dư nợ hiện tại (%s VNĐ).",
                            new DecimalFormat("#,##0").format(req.getAmount()),
                            new DecimalFormat("#,##0").format(due)), HttpStatus.BAD_REQUEST);
                }

                // 2. Kiểm tra tổng số tiền các giao dịch PENDING đang chờ duyệt
                BigDecimal pending;
                String pendingSql = "SELECT COALESCE(SUM(AmountPaid), 0) FROM RECEIPT WITH(UPDLOCK,HOLDLOCK) WHERE StudentID = ? AND SemesterID = ? AND PaymentStatus = 'PENDING'";
                try (PreparedStatement ps = conn.prepareStatement(pendingSql)) {
                    ps.setInt(1, studentId);
                    ps.setInt(2, req.getSemesterId());
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        pending = rs.getBigDecimal(1);
                    }
                }

                if (req.getAmount().add(pending).compareTo(due) > 0) {
                    conn.rollback();
                    throw new AppException(String.format("Bạn đang có các giao dịch chờ duyệt trị giá %s VNĐ. Tổng số tiền nộp không được vượt quá dư nợ (%s VNĐ).",
                            new DecimalFormat("#,##0").format(pending),
                            new DecimalFormat("#,##0").format(due)), HttpStatus.BAD_REQUEST);
                }

                // 3. Sinh mã biên lai tự động
                String receiptCode = "REC-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(LocalDateTime.now()) + "-" + studentId + "-" + UUID.randomUUID().toString().substring(0, 8);

                long receiptId;
                String insertSql = """
                    INSERT INTO RECEIPT(ReceiptCode, StudentID, SemesterID, AmountPaid, PaymentMethod, PaymentStatus, ReferenceCode, Note)
                    VALUES (?, ?, ?, ?, ?, 'PENDING', ?, ?)
                """;
                try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, receiptCode);
                    ps.setInt(2, studentId);
                    ps.setInt(3, req.getSemesterId());
                    ps.setBigDecimal(4, req.getAmount());
                    ps.setString(5, method);
                    ps.setString(6, req.getReferenceCode() != null && !req.getReferenceCode().trim().isEmpty() ? req.getReferenceCode().trim() : null);
                    ps.setString(7, req.getNote() != null && !req.getNote().trim().isEmpty() ? req.getNote().trim() : "Sinh viên gửi yêu cầu nộp học phí");
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        receiptId = keys.getLong(1);
                    }
                }

                conn.commit();
                return getReceiptForStudent(receiptId, studentId);
            } catch (SQLException e) {
                conn.rollback();
                log.error("Lỗi SQL khi tạo yêu cầu thanh toán: {}", e.getMessage(), e);
                throw new AppException("Không thể tạo yêu cầu thanh toán do lỗi cơ sở dữ liệu. Vui lòng thử lại sau.", HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (SQLException e) {
            log.error("Lỗi kết nối cơ sở dữ liệu: {}", e.getMessage(), e);
            throw new AppException("Lỗi kết nối cơ sở dữ liệu", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Tra cứu chi tiết một biên lai điện tử.
     */
    /** Sinh viên chỉ xem được biên lai của chính mình. */
    public ReceiptDto getReceiptForStudent(Long receiptId, Integer studentId) {
        if (studentId == null) throw new AppException("Tài khoản chưa liên kết hồ sơ sinh viên.", HttpStatus.FORBIDDEN);
        return receiptDetail(receiptId, studentId);
    }

    /** Cán bộ tài vụ xem được mọi biên lai để in và đối soát. */
    public ReceiptDto getReceiptForStaff(Long receiptId) {
        return receiptDetail(receiptId, null);
    }

    private ReceiptDto receiptDetail(Long receiptId, Integer ownerStudentId) {
        String sql = """
            SELECT r.ReceiptID, r.ReceiptCode, se.SemesterID, se.SemesterName + ' ' + se.AcademicYear AS SemesterLabel,
                   s.StudentID, s.StudentCode, s.StudentName, s.Email,
                   COALESCE(c.ClassName, N'—') AS ClassName, COALESCE(m.MajorName, N'—') AS MajorName,
                   r.AmountPaid, r.PaymentMethod, r.PaymentStatus, r.PaymentDate,
                   r.ReferenceCode, r.Note, r.VerificationReason,
                   COALESCE((SELECT COALESCE(vs.StudentName, vt.TeacherName, u.UserName) FROM APP_USER vu LEFT JOIN STUDENT vs ON vs.StudentID = vu.StudentID LEFT JOIN TEACHER vt ON vt.TeacherID = vu.TeacherID WHERE vu.UserID = r.VerifiedBy), N'Hệ thống') AS VerifiedByName,
                   COALESCE(t.NetAmount, 0) AS NetAmount, COALESCE(t.PaidAmount, 0) AS TuitionPaidAmount
            FROM RECEIPT r
            JOIN STUDENT s ON s.StudentID = r.StudentID
            JOIN SEMESTER se ON se.SemesterID = r.SemesterID
            LEFT JOIN CLASS c ON c.ClassID = s.ClassID
            LEFT JOIN MAJOR m ON m.MajorID = c.MajorID
            LEFT JOIN APP_USER u ON u.UserID = r.VerifiedBy
            LEFT JOIN STUDENT_TUITION t ON t.StudentID = r.StudentID AND t.SemesterID = r.SemesterID
            WHERE r.ReceiptID = ?
                """ + (ownerStudentId != null ? " AND r.StudentID = ? " : "");

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, receiptId);
            if (ownerStudentId != null) {
                ps.setInt(2, ownerStudentId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapReceiptDto(rs);
                } else {
                    throw new AppException("Không tìm thấy biên lai thanh toán hoặc bạn không có quyền xem.", HttpStatus.NOT_FOUND);
                }
            }
        } catch (SQLException e) {
            log.error("Lỗi truy vấn chi tiết biên lai: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tải chi tiết biên lai", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Danh sách các yêu cầu nộp học phí đang chờ duyệt (Dành cho cán bộ tài vụ).
     */
    public List<ReceiptDto> getPendingVerifications() {
        List<ReceiptDto> list = new ArrayList<>();
        String sql = """
            SELECT r.ReceiptID, r.ReceiptCode, se.SemesterID, se.SemesterName + ' ' + se.AcademicYear AS SemesterLabel,
                   s.StudentID, s.StudentCode, s.StudentName, s.Email,
                   COALESCE(c.ClassName, N'—') AS ClassName, COALESCE(m.MajorName, N'—') AS MajorName,
                   r.AmountPaid, r.PaymentMethod, r.PaymentStatus, r.PaymentDate,
                   r.ReferenceCode, r.Note, r.VerificationReason,
                   COALESCE((SELECT COALESCE(vs.StudentName, vt.TeacherName, vu.UserName) FROM APP_USER vu LEFT JOIN STUDENT vs ON vs.StudentID = vu.StudentID LEFT JOIN TEACHER vt ON vt.TeacherID = vu.TeacherID WHERE vu.UserID = r.VerifiedBy), N'—') AS VerifiedByName,
                   COALESCE(t.NetAmount, 0) AS NetAmount, COALESCE(t.PaidAmount, 0) AS TuitionPaidAmount
            FROM RECEIPT r
            JOIN STUDENT s ON s.StudentID = r.StudentID
            JOIN SEMESTER se ON se.SemesterID = r.SemesterID
            LEFT JOIN CLASS c ON c.ClassID = s.ClassID
            LEFT JOIN MAJOR m ON m.MajorID = c.MajorID
            LEFT JOIN APP_USER u ON u.UserID = r.VerifiedBy
            LEFT JOIN STUDENT_TUITION t ON t.StudentID = r.StudentID AND t.SemesterID = r.SemesterID
            WHERE r.PaymentStatus = 'PENDING'
            ORDER BY r.PaymentDate ASC, r.ReceiptID ASC
        """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapReceiptDto(rs));
            }
        } catch (SQLException e) {
            log.error("Lỗi truy vấn danh sách chờ duyệt thanh toán: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tải danh sách chờ duyệt", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return list;
    }

    /**
     * Duyệt hoặc Từ chối giao dịch thanh toán (Cán bộ tài vụ / Admin).
     */
    public void verifyPayment(Integer actorUserId, String actorRole, PaymentVerificationRequest req) {
        boolean approve = Boolean.TRUE.equals(req.getApprove());
        if (!approve && (req.getReason() == null || req.getReason().trim().isEmpty())) {
            throw new AppException("Bắt buộc phải nhập lý do khi từ chối giao dịch nộp học phí.", HttpStatus.BAD_REQUEST);
        }

        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int studentID, semesterID;
                BigDecimal amount;

                // 1. Khóa bi quan và kiểm tra idempotency của biên lai
                String lockSql = "SELECT StudentID, SemesterID, AmountPaid, PaymentStatus FROM RECEIPT WITH (UPDLOCK, ROWLOCK) WHERE ReceiptID = ?";
                try (PreparedStatement ps = conn.prepareStatement(lockSql)) {
                    ps.setLong(1, req.getReceiptId());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            throw new AppException("Không tìm thấy biên lai thanh toán: " + req.getReceiptId(), HttpStatus.NOT_FOUND);
                        }
                        String status = rs.getString("PaymentStatus");
                        if (!"PENDING".equalsIgnoreCase(status)) {
                            conn.rollback();
                            throw new AppException("Giao dịch này đã được xử lý trước đó với trạng thái: " + status, HttpStatus.CONFLICT);
                        }
                        studentID = rs.getInt("StudentID");
                        semesterID = rs.getInt("SemesterID");
                        amount = rs.getBigDecimal("AmountPaid");
                    }
                }

                if (approve) {
                    long tuitionID;
                    BigDecimal balance;

                    // 2. Khóa và kiểm tra công nợ học phí
                    String tSql = "SELECT TuitionID, (NetAmount - PaidAmount) AS Balance FROM STUDENT_TUITION WITH (UPDLOCK, ROWLOCK) WHERE StudentID = ? AND SemesterID = ?";
                    try (PreparedStatement ps = conn.prepareStatement(tSql)) {
                        ps.setInt(1, studentID);
                        ps.setInt(2, semesterID);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                conn.rollback();
                                throw new AppException("Không tìm thấy biểu phí học kỳ của sinh viên.", HttpStatus.NOT_FOUND);
                            }
                            tuitionID = rs.getLong("TuitionID");
                            balance = rs.getBigDecimal("Balance");
                        }
                    }

                    if (amount.compareTo(balance) > 0) {
                        conn.rollback();
                        throw new AppException(String.format("Số tiền thanh toán (%s) vượt quá dư nợ còn lại của sinh viên (%s).",
                                new DecimalFormat("#,##0").format(amount),
                                new DecimalFormat("#,##0").format(balance)), HttpStatus.BAD_REQUEST);
                    }

                    // 3. Cập nhật số tiền đã đóng vào STUDENT_TUITION
                    String updateTuitionSql = """
                        UPDATE STUDENT_TUITION
                        SET PaidAmount = PaidAmount + ?,
                            TuitionStatus = CASE WHEN PaidAmount + ? >= NetAmount THEN 'PAID' ELSE 'PARTIAL' END
                        WHERE TuitionID = ?
                    """;
                    try (PreparedStatement ps = conn.prepareStatement(updateTuitionSql)) {
                        ps.setBigDecimal(1, amount);
                        ps.setBigDecimal(2, amount);
                        ps.setLong(3, tuitionID);
                        ps.executeUpdate();
                    }

                    // 4. Ghi nhận phân bổ PAYMENT_ALLOCATION
                    String allocSql = "INSERT INTO PAYMENT_ALLOCATION(ReceiptID, TuitionID, AllocatedAmount) VALUES (?, ?, ?)";
                    try (PreparedStatement ps = conn.prepareStatement(allocSql)) {
                        ps.setLong(1, req.getReceiptId());
                        ps.setLong(2, tuitionID);
                        ps.setBigDecimal(3, amount);
                        ps.executeUpdate();
                    }

                    // 5. Kiểm tra tự động mở khóa quyền ĐKHP nếu sinh viên đã hết nợ tất cả các kỳ
                    String debtCheckSql = "SELECT COUNT(*) FROM STUDENT_TUITION WHERE StudentID = ? AND (NetAmount - PaidAmount) > 0";
                    try (PreparedStatement ps = conn.prepareStatement(debtCheckSql)) {
                        ps.setInt(1, studentID);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next() && rs.getInt(1) == 0) {
                                try (PreparedStatement unblockPs = conn.prepareStatement("UPDATE STUDENT SET IsTuitionBlocked = 0 WHERE StudentID = ? AND IsTuitionBlocked = 1")) {
                                    unblockPs.setInt(1, studentID);
                                    int unblocked = unblockPs.executeUpdate();
                                    if (unblocked > 0) {
                                        try (PreparedStatement notifPs = conn.prepareStatement(
                                                "INSERT INTO NOTIFICATION(UserID, Title, Message, Channel, Status) " +
                                                "SELECT u.UserID, N'Mở khóa quyền đăng ký học phần', " +
                                                "N'Khoản thanh toán học phí của bạn đã được xác thực thành công và bạn đã hoàn tất toàn bộ học phí. Quyền đăng ký học phần đã được tự động mở lại.', 'IN_APP', 'UNREAD' " +
                                                "FROM APP_USER u WHERE u.StudentID = ?")) {
                                            notifPs.setInt(1, studentID);
                                            notifPs.executeUpdate();
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6. Cập nhật RECEIPT thành SUCCESS
                    String updateReceiptSql = "UPDATE RECEIPT SET PaymentStatus = 'SUCCESS', VerifiedBy = ?, VerificationReason = NULL WHERE ReceiptID = ?";
                    try (PreparedStatement ps = conn.prepareStatement(updateReceiptSql)) {
                        ps.setInt(1, actorUserId);
                        ps.setLong(2, req.getReceiptId());
                        ps.executeUpdate();
                    }
                } else {
                    // Từ chối giao dịch: cập nhật REJECTED và lý do
                    String updateReceiptSql = "UPDATE RECEIPT SET PaymentStatus = 'REJECTED', VerifiedBy = ?, VerificationReason = ? WHERE ReceiptID = ?";
                    try (PreparedStatement ps = conn.prepareStatement(updateReceiptSql)) {
                        ps.setInt(1, actorUserId);
                        ps.setString(2, req.getReason().trim());
                        ps.setLong(3, req.getReceiptId());
                        ps.executeUpdate();
                    }

                    // Gửi thông báo cho sinh viên biết lý do từ chối
                    try (PreparedStatement notifPs = conn.prepareStatement(
                            "INSERT INTO NOTIFICATION(UserID, Title, Message, Channel, Status) " +
                            "SELECT u.UserID, N'Yêu cầu nộp học phí bị từ chối', ?, 'IN_APP', 'UNREAD' " +
                            "FROM APP_USER u WHERE u.StudentID = ?")) {
                        notifPs.setString(1, "Yêu cầu thanh toán của bạn bị từ chối bởi Phòng Tài vụ. Lý do: " + req.getReason().trim());
                        notifPs.setInt(2, studentID);
                        notifPs.executeUpdate();
                    }
                }

                // 7. Ghi nhật ký kiểm toán: thao tác tiền bạc phải để lại dấu vết (StudentID + biên lai).
                // AUDIT.Reason la nvarchar(500), ly do tu choi cung 500 -> phai cat chuoi sau khi noi tien to,
                // neu khong INSERT se bao "String or binary data would be truncated" va rollback ca phep duyet.
                String auditAction = approve ? "VERIFY_PAYMENT" : "REJECT_PAYMENT";
                String money = new DecimalFormat("#,##0").format(amount);
                String auditReason = approve
                        ? String.format("Duyệt nộp học phí %s VNĐ cho StudentID=%d (biên lai %d)", money, studentID, req.getReceiptId())
                        : String.format("Từ chối nộp học phí %s VNĐ của StudentID=%d (biên lai %d): %s", money, studentID, req.getReceiptId(), req.getReason().trim());
                if (auditReason.length() > 500) auditReason = auditReason.substring(0, 500);
                String auditSql = "INSERT INTO REGISTRATION_AUDIT_LOG(ActorUserID, ActorRole, ActionType, StudentID, ResultStatus, Reason) "
                        + "VALUES (?, ?, ?, ?, 'SUCCESS', ?)";
                try (PreparedStatement pAudit = conn.prepareStatement(auditSql)) {
                    pAudit.setInt(1, actorUserId);
                    pAudit.setString(2, actorRole);
                    pAudit.setString(3, auditAction);
                    pAudit.setInt(4, studentID);
                    pAudit.setString(5, auditReason);
                    pAudit.executeUpdate();
                }

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                log.error("Lỗi SQL khi xác thực thanh toán: {}", e.getMessage(), e);
                throw new AppException("Không thể xác thực thanh toán do lỗi cơ sở dữ liệu. Vui lòng thử lại sau.", HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (SQLException e) {
            log.error("Lỗi kết nối cơ sở dữ liệu: {}", e.getMessage(), e);
            throw new AppException("Lỗi kết nối cơ sở dữ liệu", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Thu học phí trực tiếp tại quầy (Tạo biên lai SUCCESS ngay lập tức).
     */
    public ReceiptDto directPayment(Integer actorUserId, String actorRole, DirectPaymentRequest req) {
        String method = req.getPaymentMethod() == null ? "CASH" : req.getPaymentMethod().trim().toUpperCase(Locale.ROOT);
        if (!List.of("CASH", "BANK_TRANSFER").contains(method)) {
            throw new AppException("Phương thức thanh toán không hợp lệ", HttpStatus.BAD_REQUEST);
        }
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // 1. Kiểm tra dư nợ
                long tuitionID;
                BigDecimal balance;
                String tSql = "SELECT TuitionID, (NetAmount - PaidAmount) AS Balance FROM STUDENT_TUITION WITH (UPDLOCK, ROWLOCK) WHERE StudentID = ? AND SemesterID = ?";
                try (PreparedStatement ps = conn.prepareStatement(tSql)) {
                    ps.setInt(1, req.getStudentId());
                    ps.setInt(2, req.getSemesterId());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            throw new AppException("Không tìm thấy biểu phí học kỳ của sinh viên.", HttpStatus.NOT_FOUND);
                        }
                        tuitionID = rs.getLong("TuitionID");
                        balance = rs.getBigDecimal("Balance");
                    }
                }

                if (req.getAmount().compareTo(balance) > 0) {
                    conn.rollback();
                    throw new AppException(String.format("Số tiền thu (%s VNĐ) vượt quá dư nợ còn lại (%s VNĐ).",
                            new DecimalFormat("#,##0").format(req.getAmount()),
                            new DecimalFormat("#,##0").format(balance)), HttpStatus.BAD_REQUEST);
                }

                // 2. Tạo biên lai SUCCESS
                String receiptCode = "REC-DIR-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(LocalDateTime.now()) + "-" + req.getStudentId() + "-" + UUID.randomUUID().toString().substring(0, 8);
                long receiptId;
                String insertSql = """
                    INSERT INTO RECEIPT(ReceiptCode, StudentID, SemesterID, AmountPaid, PaymentMethod, PaymentStatus, ReferenceCode, Note, VerifiedBy)
                    VALUES (?, ?, ?, ?, ?, 'SUCCESS', ?, ?, ?)
                """;
                try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, receiptCode);
                    ps.setInt(2, req.getStudentId());
                    ps.setInt(3, req.getSemesterId());
                    ps.setBigDecimal(4, req.getAmount());
                    ps.setString(5, method);
                    ps.setString(6, req.getReferenceCode());
                    ps.setString(7, req.getNote() != null ? req.getNote() : "Thu trực tiếp tại quầy Tài vụ");
                    ps.setInt(8, actorUserId);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        receiptId = keys.getLong(1);
                    }
                }

                // 3. Cập nhật STUDENT_TUITION
                String updateTuitionSql = """
                    UPDATE STUDENT_TUITION
                    SET PaidAmount = PaidAmount + ?,
                        TuitionStatus = CASE WHEN PaidAmount + ? >= NetAmount THEN 'PAID' ELSE 'PARTIAL' END
                    WHERE TuitionID = ?
                """;
                try (PreparedStatement ps = conn.prepareStatement(updateTuitionSql)) {
                    ps.setBigDecimal(1, req.getAmount());
                    ps.setBigDecimal(2, req.getAmount());
                    ps.setLong(3, tuitionID);
                    ps.executeUpdate();
                }

                // 4. Phân bổ PAYMENT_ALLOCATION
                String allocSql = "INSERT INTO PAYMENT_ALLOCATION(ReceiptID, TuitionID, AllocatedAmount) VALUES (?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(allocSql)) {
                    ps.setLong(1, receiptId);
                    ps.setLong(2, tuitionID);
                    ps.setBigDecimal(3, req.getAmount());
                    ps.executeUpdate();
                }

                // 5. Tự động mở khóa nếu hết nợ
                String debtCheckSql = "SELECT COUNT(*) FROM STUDENT_TUITION WHERE StudentID = ? AND (NetAmount - PaidAmount) > 0";
                try (PreparedStatement ps = conn.prepareStatement(debtCheckSql)) {
                    ps.setInt(1, req.getStudentId());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next() && rs.getInt(1) == 0) {
                            try (PreparedStatement unblockPs = conn.prepareStatement("UPDATE STUDENT SET IsTuitionBlocked = 0 WHERE StudentID = ? AND IsTuitionBlocked = 1")) {
                                unblockPs.setInt(1, req.getStudentId());
                                unblockPs.executeUpdate();
                            }
                        }
                    }
                }

                conn.commit();
                return getReceiptForStaff(receiptId);
            } catch (SQLException e) {
                conn.rollback();
                log.error("Lỗi SQL khi thu học phí trực tiếp: {}", e.getMessage(), e);
                throw new AppException("Không thể thu học phí trực tiếp do lỗi cơ sở dữ liệu. Vui lòng thử lại sau.", HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (SQLException e) {
            log.error("Lỗi kết nối cơ sở dữ liệu: {}", e.getMessage(), e);
            throw new AppException("Lỗi kết nối cơ sở dữ liệu", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Tra cứu lịch sử toàn bộ biên lai trong hệ thống (Bộ lọc học kỳ, trạng thái, từ khóa).
     */
    public List<ReceiptDto> getAllReceipts(Integer semesterId, String status, String keyword) {
        List<ReceiptDto> list = new ArrayList<>();
        String sql = """
            SELECT r.ReceiptID, r.ReceiptCode, se.SemesterID, se.SemesterName + ' ' + se.AcademicYear AS SemesterLabel,
                   s.StudentID, s.StudentCode, s.StudentName, s.Email,
                   COALESCE(c.ClassName, N'—') AS ClassName, COALESCE(m.MajorName, N'—') AS MajorName,
                   r.AmountPaid, r.PaymentMethod, r.PaymentStatus, r.PaymentDate,
                   r.ReferenceCode, r.Note, r.VerificationReason,
                   COALESCE((SELECT COALESCE(vs.StudentName, vt.TeacherName, vu.UserName) FROM APP_USER vu LEFT JOIN STUDENT vs ON vs.StudentID = vu.StudentID LEFT JOIN TEACHER vt ON vt.TeacherID = vu.TeacherID WHERE vu.UserID = r.VerifiedBy), N'—') AS VerifiedByName,
                   COALESCE(t.NetAmount, 0) AS NetAmount, COALESCE(t.PaidAmount, 0) AS TuitionPaidAmount
            FROM RECEIPT r
            JOIN STUDENT s ON s.StudentID = r.StudentID
            JOIN SEMESTER se ON se.SemesterID = r.SemesterID
            LEFT JOIN CLASS c ON c.ClassID = s.ClassID
            LEFT JOIN MAJOR m ON m.MajorID = c.MajorID
            LEFT JOIN APP_USER u ON u.UserID = r.VerifiedBy
            LEFT JOIN STUDENT_TUITION t ON t.StudentID = r.StudentID AND t.SemesterID = r.SemesterID
            WHERE 1=1
        """ + (semesterId != null ? " AND r.SemesterID = ? " : "")
           + (status != null && !status.trim().isEmpty() ? " AND r.PaymentStatus = ? " : "")
           + (keyword != null && !keyword.trim().isEmpty() ? " AND (r.ReceiptCode LIKE ? OR s.StudentCode LIKE ? OR s.StudentName LIKE ?) " : "")
           + " ORDER BY r.PaymentDate DESC, r.ReceiptID DESC";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int idx = 1;
            if (semesterId != null) ps.setInt(idx++, semesterId);
            if (status != null && !status.trim().isEmpty()) ps.setString(idx++, status.trim().toUpperCase());
            if (keyword != null && !keyword.trim().isEmpty()) {
                String kw = "%" + keyword.trim() + "%";
                ps.setString(idx++, kw);
                ps.setString(idx++, kw);
                ps.setString(idx++, kw);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapReceiptDto(rs));
                }
            }
        } catch (SQLException e) {
            log.error("Lỗi tra cứu toàn bộ biên lai: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tải danh sách biên lai", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return list;
    }

    /**
     * Báo cáo danh sách chi tiết sinh viên còn nợ học phí.
     */
    public List<DebtReportItemDto> getDebtReport(Integer semesterId, String keyword) {
        return getDebtReport(semesterId,keyword,"DEBT","ALL");
    }

    public List<DebtReportItemDto> getDebtReport(Integer semesterId, String keyword, String balanceStatus, String registrationStatus) {
        List<DebtReportItemDto> list = new ArrayList<>();
        String balanceSql=switch(balanceStatus==null?"DEBT":balanceStatus.toUpperCase(java.util.Locale.ROOT)){case "ALL"->"";case "DEBT"->" AND (t.NetAmount-t.PaidAmount)>0 ";case "PAID"->" AND (t.NetAmount-t.PaidAmount)<=0 ";default->throw new AppException("Bộ lọc công nợ không hợp lệ.",HttpStatus.BAD_REQUEST);};
        String registrationSql=switch(registrationStatus==null?"ALL":registrationStatus.toUpperCase(java.util.Locale.ROOT)){case "ALL"->"";case "BLOCKED"->" AND s.IsTuitionBlocked=1 ";case "NORMAL"->" AND s.IsTuitionBlocked=0 ";default->throw new AppException("Bộ lọc quyền đăng ký không hợp lệ.",HttpStatus.BAD_REQUEST);};
        String sql = """
            SELECT t.TuitionID, s.StudentID, s.StudentCode, s.StudentName,
                   COALESCE(c.ClassName, N'—') AS ClassName,
                   se.SemesterName + ' ' + se.AcademicYear AS SemesterLabel,
                   t.TotalCredits, t.NetAmount, t.PaidAmount,
                   (t.NetAmount - t.PaidAmount) AS DebtAmount,
                   t.TuitionStatus, s.IsTuitionBlocked,
                   CASE WHEN t.LockedAt IS NULL THEN 0 ELSE 1 END AS IsLocked
            FROM STUDENT_TUITION t
            JOIN STUDENT s ON s.StudentID = t.StudentID
            JOIN SEMESTER se ON se.SemesterID = t.SemesterID
            LEFT JOIN CLASS c ON c.ClassID = s.ClassID
            WHERE 1=1
        """ + (semesterId != null ? " AND t.SemesterID = ? " : "")
           + (keyword != null && !keyword.trim().isEmpty() ? " AND (s.StudentCode LIKE ? OR s.StudentName LIKE ? OR c.ClassName LIKE ?) " : "")
           + balanceSql + registrationSql
           + " ORDER BY DebtAmount DESC, s.StudentCode ASC";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int idx = 1;
            if (semesterId != null) ps.setInt(idx++, semesterId);
            if (keyword != null && !keyword.trim().isEmpty()) {
                String kw = "%" + keyword.trim() + "%";
                ps.setString(idx++, kw);
                ps.setString(idx++, kw);
                ps.setString(idx++, kw);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new DebtReportItemDto(
                            rs.getLong("TuitionID"),
                            rs.getInt("StudentID"),
                            rs.getString("StudentCode"),
                            rs.getString("StudentName"),
                            rs.getString("ClassName"),
                            rs.getString("SemesterLabel"),
                            rs.getBigDecimal("TotalCredits"),
                            rs.getBigDecimal("NetAmount"),
                            rs.getBigDecimal("PaidAmount"),
                            rs.getBigDecimal("DebtAmount"),
                            rs.getString("TuitionStatus"),
                            rs.getBoolean("IsTuitionBlocked"),
                            rs.getBoolean("IsLocked")
                    ));
                }
            }
        } catch (SQLException e) {
            log.error("Lỗi truy vấn báo cáo công nợ: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tải báo cáo công nợ", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return list;
    }

    /**
     * Thống kê tổng quan chỉ số công nợ.
     */
    public DebtSummaryDto getDebtSummary(Integer semesterId) {
        return getDebtSummary(semesterId, null, "ALL", "ALL");
    }

    public DebtSummaryDto getDebtSummary(Integer semesterId, String keyword, String balanceStatus, String registrationStatus) {
        String balanceSql=switch(balanceStatus==null?"DEBT":balanceStatus.toUpperCase(java.util.Locale.ROOT)){case "ALL"->"";case "DEBT"->" AND (t.NetAmount-t.PaidAmount)>0 ";case "PAID"->" AND (t.NetAmount-t.PaidAmount)<=0 ";default->throw new AppException("Bộ lọc công nợ không hợp lệ.",HttpStatus.BAD_REQUEST);};
        String registrationSql=switch(registrationStatus==null?"ALL":registrationStatus.toUpperCase(java.util.Locale.ROOT)){case "ALL"->"";case "BLOCKED"->" AND s.IsTuitionBlocked=1 ";case "NORMAL"->" AND s.IsTuitionBlocked=0 ";default->throw new AppException("Bộ lọc quyền đăng ký không hợp lệ.",HttpStatus.BAD_REQUEST);};
        String sql = """
            SELECT COALESCE(SUM(t.NetAmount), 0) AS TotalGross,
                   COALESCE(SUM(t.PaidAmount), 0) AS TotalPaid,
                   COALESCE(SUM(t.NetAmount - t.PaidAmount), 0) AS TotalDebt,
                   COUNT(DISTINCT CASE WHEN (t.NetAmount - t.PaidAmount) > 0 THEN s.StudentID END) AS DebtStudentsCount,
                   COUNT(DISTINCT CASE WHEN s.IsTuitionBlocked = 1 THEN s.StudentID END) AS BlockedStudentsCount
            FROM STUDENT_TUITION t
            JOIN STUDENT s ON s.StudentID = t.StudentID
            LEFT JOIN CLASS c ON c.ClassID=s.ClassID
            WHERE 1=1
        """ + (semesterId != null ? " AND t.SemesterID = ? " : "")
           + (keyword != null && !keyword.trim().isEmpty() ? " AND (s.StudentCode LIKE ? OR s.StudentName LIKE ? OR c.ClassName LIKE ?) " : "")
           + balanceSql + registrationSql;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int idx=1;
            if (semesterId != null) ps.setInt(idx++, semesterId);
            if (keyword != null && !keyword.trim().isEmpty()) { String kw="%"+keyword.trim()+"%"; ps.setString(idx++,kw); ps.setString(idx++,kw); ps.setString(idx,kw); }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new DebtSummaryDto(
                            rs.getBigDecimal("TotalGross"),
                            rs.getBigDecimal("TotalPaid"),
                            rs.getBigDecimal("TotalDebt"),
                            rs.getInt("DebtStudentsCount"),
                            rs.getInt("BlockedStudentsCount")
                    );
                }
            }
        } catch (SQLException e) {
            log.error("Lỗi thống kê công nợ: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tổng hợp số liệu công nợ", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return new DebtSummaryDto(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0, 0);
    }

    /**
     * Rà soát nợ và tạm khóa quyền ĐKHP cho sinh viên còn nợ.
     */
    public int scanDebtAndBlock(Integer semesterId, Integer actorUserId, String actorRole) {
        String findSql = """
            SELECT DISTINCT s.StudentID, s.StudentCode, SUM(t.NetAmount - t.PaidAmount) AS TotalDebt
            FROM STUDENT_TUITION t
            JOIN STUDENT s ON s.StudentID = t.StudentID
            WHERE (t.NetAmount - t.PaidAmount) > 0 AND s.IsTuitionBlocked = 0
        """ + (semesterId != null ? " AND t.SemesterID = ? " : "") + """
            GROUP BY s.StudentID, s.StudentCode
            HAVING SUM(t.NetAmount - t.PaidAmount) > 0
        """;

        int blockedCount = 0;
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                List<Object[]> debtStudents = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(findSql)) {
                    if (semesterId != null) ps.setInt(1, semesterId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            debtStudents.add(new Object[]{rs.getInt("StudentID"), rs.getString("StudentCode"), rs.getBigDecimal("TotalDebt")});
                        }
                    }
                }

                if (!debtStudents.isEmpty()) {
                    String updateSql = "UPDATE STUDENT SET IsTuitionBlocked = 1 WHERE StudentID = ?";
                    String notifSql = "INSERT INTO NOTIFICATION(UserID, Title, Message, Channel, Status) " +
                            "SELECT u.UserID, N'Tạm khóa quyền đăng ký học phần do nợ học phí', ?, 'IN_APP', 'UNREAD' " +
                            "FROM APP_USER u WHERE u.StudentID = ?";
                    String auditSql = "INSERT INTO REGISTRATION_AUDIT_LOG(ActorUserID, ActorRole, ActionType, ResultStatus, Reason) " +
                            "VALUES (?, ?, 'BLOCK_TUITION_DEBT', 'SUCCESS', ?)";

                    DecimalFormat df = new DecimalFormat("#,##0");
                    try (PreparedStatement pUpdate = conn.prepareStatement(updateSql);
                         PreparedStatement pNotif = conn.prepareStatement(notifSql);
                         PreparedStatement pAudit = conn.prepareStatement(auditSql)) {

                        for (Object[] row : debtStudents) {
                            int stId = (int) row[0];
                            String stCode = (String) row[1];
                            BigDecimal debt = (BigDecimal) row[2];

                            pUpdate.setInt(1, stId);
                            pUpdate.executeUpdate();

                            String msg = "Hệ thống ghi nhận bạn còn nợ học phí " + df.format(debt) + " VNĐ. Quyền đăng ký học phần của bạn tạm thời bị khóa cho đến khi hoàn tất học phí.";
                            pNotif.setString(1, msg);
                            pNotif.setInt(2, stId);
                            pNotif.executeUpdate();

                            pAudit.setInt(1, actorUserId);
                            pAudit.setString(2, actorRole);
                            pAudit.setString(3, "Khóa ĐKHP sinh viên " + stCode + " do nợ học phí " + df.format(debt) + " VNĐ");
                            pAudit.executeUpdate();

                            blockedCount++;
                        }
                    }
                }
                conn.commit();
                return blockedCount;
            } catch (SQLException e) {
                conn.rollback();
                log.error("Lỗi khi rà soát và khóa sinh viên nợ học phí: {}", e.getMessage(), e);
                throw new AppException("Lỗi khi thực hiện rà soát công nợ", HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (SQLException e) {
            log.error("Lỗi kết nối cơ sở dữ liệu: {}", e.getMessage(), e);
            throw new AppException("Lỗi kết nối cơ sở dữ liệu", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Mở khóa quyền ĐKHP cho sinh viên đã hoàn thành học phí.
     */
    public int unlockPaidStudents(Integer actorUserId, String actorRole) {
        String findSql = """
            SELECT s.StudentID, s.StudentCode
            FROM STUDENT s
            WHERE s.IsTuitionBlocked = 1
              AND NOT EXISTS (
                  SELECT 1 FROM STUDENT_TUITION t
                  WHERE t.StudentID = s.StudentID AND (t.NetAmount - t.PaidAmount) > 0
              )
        """;

        int unlockedCount = 0;
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                List<Object[]> eligible = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(findSql);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        eligible.add(new Object[]{rs.getInt("StudentID"), rs.getString("StudentCode")});
                    }
                }

                if (!eligible.isEmpty()) {
                    String updateSql = "UPDATE STUDENT SET IsTuitionBlocked = 0 WHERE StudentID = ?";
                    String notifSql = "INSERT INTO NOTIFICATION(UserID, Title, Message, Channel, Status) " +
                            "SELECT u.UserID, N'Mở khóa quyền đăng ký học phần', " +
                            "N'Học phí của bạn đã được thanh toán đầy đủ. Quyền đăng ký học phần của bạn đã được mở khóa bình thường.', 'IN_APP', 'UNREAD' " +
                            "FROM APP_USER u WHERE u.StudentID = ?";
                    String auditSql = "INSERT INTO REGISTRATION_AUDIT_LOG(ActorUserID, ActorRole, ActionType, ResultStatus, Reason) " +
                            "VALUES (?, ?, 'UNBLOCK_TUITION_DEBT', 'SUCCESS', ?)";

                    try (PreparedStatement pUpdate = conn.prepareStatement(updateSql);
                         PreparedStatement pNotif = conn.prepareStatement(notifSql);
                         PreparedStatement pAudit = conn.prepareStatement(auditSql)) {

                        for (Object[] row : eligible) {
                            int stId = (int) row[0];
                            String stCode = (String) row[1];

                            pUpdate.setInt(1, stId);
                            pUpdate.executeUpdate();

                            pNotif.setInt(1, stId);
                            pNotif.executeUpdate();

                            pAudit.setInt(1, actorUserId);
                            pAudit.setString(2, actorRole);
                            pAudit.setString(3, "Mở khóa ĐKHP sinh viên " + stCode + " do đã hoàn tất toàn bộ học phí.");
                            pAudit.executeUpdate();

                            unlockedCount++;
                        }
                    }
                }
                conn.commit();
                return unlockedCount;
            } catch (SQLException e) {
                conn.rollback();
                log.error("Lỗi khi mở khóa cho sinh viên đã thanh toán: {}", e.getMessage(), e);
                throw new AppException("Lỗi khi mở khóa quyền đăng ký học phần", HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (SQLException e) {
            log.error("Lỗi kết nối cơ sở dữ liệu: {}", e.getMessage(), e);
            throw new AppException("Lỗi kết nối cơ sở dữ liệu", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Bật / Tắt thủ công trạng thái khóa ĐKHP của một sinh viên cụ thể.
     */
    public void setStudentBlock(Integer studentId, boolean blocked, String reason, Integer actorUserId, String actorRole) {
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String updateSql = "UPDATE STUDENT SET IsTuitionBlocked = ? WHERE StudentID = ?";
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setBoolean(1, blocked);
                    ps.setInt(2, studentId);
                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        throw new AppException("Không tìm thấy sinh viên ID: " + studentId, HttpStatus.NOT_FOUND);
                    }
                }

                String title = blocked ? "Tạm khóa quyền đăng ký học phần" : "Mở khóa quyền đăng ký học phần";
                String msg = blocked
                        ? "Quyền đăng ký học phần của bạn đã bị tạm khóa bởi Phòng Tài vụ / Quản trị viên. Lý do: " + (reason != null && !reason.trim().isEmpty() ? reason.trim() : "Nợ học phí")
                        : "Quyền đăng ký học phần của bạn đã được mở khóa bởi Phòng Tài vụ. Ghi chú: " + (reason != null && !reason.trim().isEmpty() ? reason.trim() : "Đã giải quyết công nợ");

                try (PreparedStatement pNotif = conn.prepareStatement(
                        "INSERT INTO NOTIFICATION(UserID, Title, Message, Channel, Status) " +
                        "SELECT u.UserID, ?, ?, 'IN_APP', 'UNREAD' FROM APP_USER u WHERE u.StudentID = ?")) {
                    pNotif.setString(1, title);
                    pNotif.setString(2, clip(msg, 1000));
                    pNotif.setInt(3, studentId);
                    pNotif.executeUpdate();
                }

                try (PreparedStatement pAudit = conn.prepareStatement(
                        "INSERT INTO REGISTRATION_AUDIT_LOG(ActorUserID, ActorRole, ActionType, ResultStatus, Reason) " +
                        "VALUES (?, ?, ?, 'SUCCESS', ?)")) {
                    pAudit.setInt(1, actorUserId);
                    pAudit.setString(2, actorRole);
                    pAudit.setString(3, blocked ? "MANUAL_BLOCK_TUITION" : "MANUAL_UNBLOCK_TUITION");
                    pAudit.setString(4, clip("Cập nhật StudentID=" + studentId + " IsTuitionBlocked=" + blocked
                            + " (" + (reason != null ? reason.trim() : "") + ")", 500));
                    pAudit.executeUpdate();
                }

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                log.error("Lỗi khi cập nhật trạng thái khóa ĐKHP: {}", e.getMessage(), e);
                throw new AppException("Không thể cập nhật trạng thái khóa đăng ký do lỗi cơ sở dữ liệu. Vui lòng thử lại sau.", HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (SQLException e) {
            log.error("Lỗi kết nối cơ sở dữ liệu: {}", e.getMessage(), e);
            throw new AppException("Lỗi kết nối cơ sở dữ liệu", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * "Điều chỉnh giảm tiền đã thu" cho Tài vụ: giải phóng một khoản PaidAmount không còn
     * giữ nữa (đã hoàn tiền/bù trừ ngoài hệ thống). Chỉ giảm PaidAmount theo sổ cái;
     * KHÔNG chạm biên lai cũ, KHÔNG phải luồng VOID. Đây là đường khiến sinh viên hủy được
     * học phần mà tiền đã nộp từng bao trùm (guard của cancel so PaidAmount với nợ còn lại).
     */
    public void adjustPaidAmount(Integer actorUserId, String actorRole, TuitionAdjustmentRequest req) {
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                long tuitionId;
                BigDecimal paidBefore;
                try (PreparedStatement q = conn.prepareStatement(
                        "SELECT TuitionID, PaidAmount, LockedAt FROM STUDENT_TUITION WITH (UPDLOCK, ROWLOCK) WHERE StudentID = ? AND SemesterID = ?")) {
                    q.setInt(1, req.getStudentId());
                    q.setInt(2, req.getSemesterId());
                    try (ResultSet rs = q.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            throw new AppException("Không tìm thấy khoản công nợ học phí của sinh viên ở học kỳ này.", HttpStatus.NOT_FOUND);
                        }
                        if (rs.getTimestamp("LockedAt") != null) {
                            conn.rollback();
                            throw new AppException("Công nợ học kỳ này đã chốt sổ kế toán; không thể điều chỉnh.", HttpStatus.FORBIDDEN);
                        }
                        tuitionId = rs.getLong(1);
                        paidBefore = rs.getBigDecimal(2);
                        if (req.getAmount().compareTo(paidBefore) > 0) {
                            conn.rollback();
                            throw new AppException(String.format("Số tiền điều chỉnh (%s VNĐ) vượt quá tiền đã thu của học kỳ này (%s VNĐ).",
                                    new DecimalFormat("#,##0").format(req.getAmount()), new DecimalFormat("#,##0").format(paidBefore)), HttpStatus.BAD_REQUEST);
                        }
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE STUDENT_TUITION SET PaidAmount = PaidAmount - ?, " +
                        "TuitionStatus = CASE WHEN PaidAmount - ? = 0 THEN 'UNPAID' ELSE 'PARTIAL' END, " +
                        "CalculatedAt = SYSUTCDATETIME() " +
                        "WHERE TuitionID = ? AND LockedAt IS NULL AND PaidAmount >= ?")) {
                    ps.setBigDecimal(1, req.getAmount());
                    ps.setBigDecimal(2, req.getAmount());
                    ps.setLong(3, tuitionId);
                    ps.setBigDecimal(4, req.getAmount());
                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        throw new AppException("Khoản công nợ vừa thay đổi (bị chốt hoặc đã điều chỉnh trước đó); vui lòng kiểm tra lại.", HttpStatus.CONFLICT);
                    }
                }

                String amountText = new DecimalFormat("#,##0").format(req.getAmount()) + " VNĐ";
                try (PreparedStatement pNotif = conn.prepareStatement(
                        "INSERT INTO NOTIFICATION(UserID, Title, Message, Channel, Status) " +
                        "SELECT u.UserID, N'Điều chỉnh giảm học phí đã thu', ?, 'IN_APP', 'UNREAD' FROM APP_USER u WHERE u.StudentID = ?")) {
                    pNotif.setString(1, clip("Phòng Tài vụ đã ghi nhận hoàn/bù trừ " + amountText
                            + " trên sổ thu của bạn (lý do: " + req.getReason().trim()
                            + "). Công nợ học kỳ sẽ giảm tương ứng khi bạn thao tác đăng ký/rút môn.", 1000));
                    pNotif.setInt(2, req.getStudentId());
                    pNotif.executeUpdate();
                }

                try (PreparedStatement pAudit = conn.prepareStatement(
                        "INSERT INTO REGISTRATION_AUDIT_LOG(ActorUserID, ActorRole, ActionType, StudentID, ResultStatus, Reason) " +
                        "VALUES (?, ?, 'ADJUST_PAID_TUITION', ?, 'SUCCESS', ?)")) {
                    pAudit.setInt(1, actorUserId);
                    pAudit.setString(2, actorRole);
                    pAudit.setInt(3, req.getStudentId());
                    pAudit.setString(4, clip("TuitionID=" + tuitionId + " SemesterID=" + req.getSemesterId()
                            + " giảm PaidAmount " + amountText + " (đã thu " + new DecimalFormat("#,##0").format(paidBefore)
                            + " VNĐ). Lý do: " + req.getReason().trim(), 500));
                    pAudit.executeUpdate();
                }

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                log.error("Lỗi khi điều chỉnh giảm tiền đã thu: {}", e.getMessage(), e);
                throw new AppException("Không thể điều chỉnh giảm tiền đã thu do lỗi cơ sở dữ liệu.", HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (SQLException e) {
            log.error("Lỗi kết nối cơ sở dữ liệu: {}", e.getMessage(), e);
            throw new AppException("Lỗi kết nối cơ sở dữ liệu", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    // --- Helper Mapping & Tiếng Việt Đọc tiền ---

    /** Cắt chuỗi theo số ký tự tối đa của cột NVARCHAR để INSERT không báo "String or binary data would be truncated" (làm rollback cả giao dịch). */
    private static String clip(String value, int maxChars) {
        if (value == null) return null;
        return value.length() <= maxChars ? value : value.substring(0, maxChars);
    }

    private ReceiptDto mapReceiptDto(ResultSet rs) throws SQLException {
        ReceiptDto dto = new ReceiptDto();
        dto.setReceiptId(rs.getLong("ReceiptID"));
        dto.setReceiptCode(rs.getString("ReceiptCode"));
        dto.setSemesterId(rs.getInt("SemesterID"));
        dto.setSemesterLabel(rs.getString("SemesterLabel"));
        dto.setStudentId(rs.getInt("StudentID"));
        dto.setStudentCode(rs.getString("StudentCode"));
        dto.setStudentName(rs.getString("StudentName"));
        dto.setEmail(rs.getString("Email"));
        dto.setClassName(rs.getString("ClassName"));
        dto.setMajorName(rs.getString("MajorName"));
        BigDecimal amount = rs.getBigDecimal("AmountPaid");
        dto.setAmountPaid(amount);
        dto.setAmountInWords(NumberToWords.convert(amount));
        dto.setPaymentMethod(rs.getString("PaymentMethod"));
        dto.setPaymentStatus(rs.getString("PaymentStatus"));
        dto.setPaymentDate(rs.getTimestamp("PaymentDate") != null ? rs.getTimestamp("PaymentDate").toLocalDateTime() : null);
        dto.setReferenceCode(rs.getString("ReferenceCode"));
        dto.setNote(rs.getString("Note"));
        dto.setVerifiedByName(rs.getString("VerifiedByName"));
        dto.setVerificationReason(rs.getString("VerificationReason"));
        dto.setNetAmount(rs.getBigDecimal("NetAmount"));
        dto.setTuitionPaidAmount(rs.getBigDecimal("TuitionPaidAmount"));
        return dto;
    }
}
