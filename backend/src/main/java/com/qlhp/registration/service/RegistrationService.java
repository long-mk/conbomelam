package com.qlhp.registration.service;

import com.qlhp.auth.model.AppUser;
import com.qlhp.auth.repository.AppUserRepository;
import com.qlhp.common.AppException;
import com.qlhp.registration.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@Service
public class RegistrationService {

    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);

    private final DataSource dataSource;
    private final AppUserRepository appUserRepository;

    public RegistrationService(DataSource dataSource, AppUserRepository appUserRepository) {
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

    /**
     * Lấy danh sách các đợt đăng ký học phần đang mở hợp lệ với sinh viên.
     */
    public List<RegistrationPeriodDto> getOpenPeriods(Integer studentId) {
        List<RegistrationPeriodDto> list = new ArrayList<>();
        String sql = """
            SELECT p.PeriodID, p.PeriodName, p.PhaseType, p.StartTime, p.EndTime,
                   p.MinCredits, p.MaxCredits, sem.SemesterName, sem.AcademicYear, sem.SemesterID
            FROM REGISTRATION_PERIOD p
            JOIN SEMESTER sem ON sem.SemesterID = p.SemesterID
            JOIN STUDENT st ON st.StudentID = ?
            JOIN CLASS cl ON cl.ClassID = st.ClassID
            WHERE p.Status = 'OPEN'
              AND p.PhaseType <> 'WITHDRAW_ONLY'
              AND sem.Status IN ('OPEN', 'IN_PROGRESS')
              AND GETDATE() BETWEEN p.StartTime AND p.EndTime
              AND (NOT EXISTS (SELECT 1 FROM PERIOD_COHORT pc WHERE pc.PeriodID = p.PeriodID)
                   OR EXISTS (SELECT 1 FROM PERIOD_COHORT pc WHERE pc.PeriodID = p.PeriodID AND pc.CohortID = cl.CohortID))
              AND (NOT EXISTS (SELECT 1 FROM PERIOD_MAJOR pm WHERE pm.PeriodID = p.PeriodID)
                   OR EXISTS (SELECT 1 FROM PERIOD_MAJOR pm WHERE pm.PeriodID = p.PeriodID AND pm.MajorID = cl.MajorID))
              AND (p.PhaseType <> 'PRIORITY'
                   OR EXISTS (SELECT 1 FROM PERIOD_COHORT pc WHERE pc.PeriodID = p.PeriodID AND pc.CohortID = cl.CohortID)
                   OR EXISTS (SELECT 1 FROM PERIOD_MAJOR pm WHERE pm.PeriodID = p.PeriodID AND pm.MajorID = cl.MajorID))
            ORDER BY p.StartTime DESC
        """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String semLabel = rs.getString("SemesterName") + " (" + rs.getString("AcademicYear") + ")";
                    list.add(new RegistrationPeriodDto(
                            rs.getInt("PeriodID"),
                            rs.getInt("SemesterID"),
                            rs.getString("PeriodName"),
                            semLabel,
                            rs.getInt("MinCredits"),
                            rs.getInt("MaxCredits")
                    ));
                }
            }
        } catch (SQLException e) {
            log.error("Lỗi truy vấn đợt đăng ký: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tải danh sách đợt đăng ký", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return list;
    }

    /**
     * Lấy danh sách các lớp học phần mở đăng ký trong đợt.
     */
    public List<CourseSectionDto> getOpenSections(Integer studentId, Integer periodId) {
        List<CourseSectionDto> list = new ArrayList<>();
        String sql = """
            SELECT cs.SectionID, cs.SectionCode, su.SubjectCode, su.SubjectName, su.Credit,
                   COALESCE(t.TeacherName, N'Chưa phân công') AS TeacherName,
                   (cs.MaxStudents - cs.CurrentStudents) AS Seats,
                   COALESCE((
                       SELECT STRING_AGG(CONCAT(N'Thứ ', s.DayOfWeek, N' (Tiết ', s.StartPeriod, N'-', s.EndPeriod, N') ', COALESCE(r.RoomCode, N'')), N'; ')
                       FROM CLASS_SCHEDULE s LEFT JOIN ROOM r ON r.RoomID = s.RoomID WHERE s.SectionID = cs.SectionID
                   ), N'Chưa xếp lịch') AS Schedule,
                   (SELECT TOP 1 e.EnrollmentID FROM ENROLLMENT e WHERE e.SectionID = cs.SectionID AND e.StudentID = ? AND e.IsCurrent = 1) AS EnrollmentID
            FROM COURSE_SECTION cs
            JOIN SUBJECT su ON su.SubjectID = cs.SubjectID
            JOIN REGISTRATION_PERIOD p ON p.SemesterID = cs.SemesterID
            JOIN SEMESTER se ON se.SemesterID = cs.SemesterID
            JOIN STUDENT st ON st.StudentID = ?
            JOIN CLASS c ON c.ClassID = st.ClassID
            LEFT JOIN TEACHER t ON t.TeacherID = cs.TeacherID
            WHERE p.PeriodID = ? AND p.Status = 'OPEN' AND p.PhaseType <> 'WITHDRAW_ONLY'
              AND se.Status IN ('OPEN', 'IN_PROGRESS')
              AND GETDATE() BETWEEN p.StartTime AND p.EndTime
              AND cs.SectionStatus = 'OPEN'
              AND su.IsActive = 1
              AND (cs.RestrictedMajorID IS NULL OR cs.RestrictedMajorID = c.MajorID)
              AND (NOT EXISTS (SELECT 1 FROM PERIOD_COHORT pc WHERE pc.PeriodID = p.PeriodID)
                   OR EXISTS (SELECT 1 FROM PERIOD_COHORT pc WHERE pc.PeriodID = p.PeriodID AND pc.CohortID = c.CohortID))
              AND (NOT EXISTS (SELECT 1 FROM PERIOD_MAJOR pm WHERE pm.PeriodID = p.PeriodID)
                   OR EXISTS (SELECT 1 FROM PERIOD_MAJOR pm WHERE pm.PeriodID = p.PeriodID AND pm.MajorID = c.MajorID))
              AND (p.PhaseType <> 'PRIORITY'
                   OR EXISTS (SELECT 1 FROM PERIOD_COHORT pc WHERE pc.PeriodID = p.PeriodID AND pc.CohortID = c.CohortID)
                   OR EXISTS (SELECT 1 FROM PERIOD_MAJOR pm WHERE pm.PeriodID = p.PeriodID AND pm.MajorID = c.MajorID))
            ORDER BY su.SubjectCode, cs.SectionCode
        """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.setInt(2, studentId);
            ps.setInt(3, periodId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CourseSectionDto dto = new CourseSectionDto(
                            rs.getInt("SectionID"),
                            rs.getString("SectionCode"),
                            rs.getString("SubjectCode"),
                            rs.getString("SubjectName"),
                            rs.getBigDecimal("Credit"),
                            rs.getString("TeacherName"),
                            rs.getInt("Seats"),
                            rs.getString("Schedule")
                    );
                    long enrId = rs.getLong("EnrollmentID");
                    if (!rs.wasNull() && enrId > 0) {
                        dto.setIsRegistered(true);
                        dto.setEnrollmentId(enrId);
                    }
                    list.add(dto);
                }
            }
        } catch (SQLException e) {
            log.error("Lỗi truy vấn lớp học phần mở: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tải danh sách lớp học phần", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return list;
    }

    /**
     * Nghiệp vụ đăng ký học phần: Kiểm tra toàn bộ điều kiện tiên quyết, hạn mức tín chỉ, trùng lịch và concurrency.
     */
    public void register(Integer studentId, Integer sectionId, Integer periodId, Integer actorUserId) {
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // 1. Kiểm tra trạng thái học vụ và khóa nợ học phí của sinh viên
                int majorId, cohortId;
                String studentCheckSql = """
                    SELECT st.AcademicStatus, st.IsTuitionBlocked, c.MajorID, c.CohortID
                    FROM STUDENT st
                    LEFT JOIN CLASS c ON c.ClassID = st.ClassID
                    WHERE st.StudentID = ?
                """;
                try (PreparedStatement ps = conn.prepareStatement(studentCheckSql)) {
                    ps.setInt(1, studentId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            throw new AppException("Không tìm thấy thông tin sinh viên.", HttpStatus.NOT_FOUND);
                        }
                        if (rs.getInt("IsTuitionBlocked") == 1) {
                            conn.rollback();
                            auditRejected(conn, actorUserId, studentId, sectionId, "REGISTER", "Bị khóa ĐKHP do nợ học phí");
                            throw new AppException("Tài khoản của bạn đang bị khóa quyền đăng ký học phần do nợ học phí. Vui lòng thanh toán học phí hoặc liên hệ Phòng Kế hoạch - Tài chính.", HttpStatus.FORBIDDEN);
                        }
                        String status = rs.getString("AcademicStatus");
                        if (!"ACTIVE".equalsIgnoreCase(status)) {
                            conn.rollback();
                            auditRejected(conn, actorUserId, studentId, sectionId, "REGISTER", "Trạng thái học vụ không hợp lệ: " + status);
                            throw new AppException("Trạng thái học vụ của bạn không hợp lệ để đăng ký học phần (" + status + ").", HttpStatus.BAD_REQUEST);
                        }
                        majorId = rs.getInt("MajorID");
                        cohortId = rs.getInt("CohortID");
                    }
                }

                int semesterID, periodID, maxCredits, subjectID;
                double credits;

                // 2. Kiểm tra đợt đăng ký và lớp học phần mở
                String checkSql = """
                    SELECT p.PeriodID,
                           CASE WHEN p.MaxCredits < se.MaxCredits THEN p.MaxCredits ELSE se.MaxCredits END AS MaxCredits,
                           cs.SemesterID, cs.SubjectID, su.Credit, su.SubjectCode, su.SubjectName
                    FROM COURSE_SECTION cs
                    JOIN SUBJECT su ON su.SubjectID = cs.SubjectID
                    JOIN REGISTRATION_PERIOD p ON p.SemesterID = cs.SemesterID
                    JOIN SEMESTER se ON se.SemesterID = cs.SemesterID
                    WHERE cs.SectionID = ? AND p.PeriodID = ? AND p.Status = 'OPEN' AND p.PhaseType IN ('OPEN_ALL', 'PRIORITY')
                      AND GETDATE() BETWEEN p.StartTime AND p.EndTime
                      AND cs.SectionStatus = 'OPEN' AND cs.IsGradeLocked = 0 AND se.Status IN ('OPEN', 'IN_PROGRESS')
                      AND (cs.RestrictedMajorID IS NULL OR cs.RestrictedMajorID = ?)
                      AND (NOT EXISTS (SELECT 1 FROM PERIOD_COHORT pc WHERE pc.PeriodID = p.PeriodID)
                           OR EXISTS (SELECT 1 FROM PERIOD_COHORT pc WHERE pc.PeriodID = p.PeriodID AND pc.CohortID = ?))
                      AND (NOT EXISTS (SELECT 1 FROM PERIOD_MAJOR pm WHERE pm.PeriodID = p.PeriodID)
                           OR EXISTS (SELECT 1 FROM PERIOD_MAJOR pm WHERE pm.PeriodID = p.PeriodID AND pm.MajorID = ?))
                      AND (p.PhaseType <> 'PRIORITY'
                           OR EXISTS(SELECT 1 FROM PERIOD_COHORT pc WHERE pc.PeriodID = p.PeriodID AND pc.CohortID = ?)
                           OR EXISTS(SELECT 1 FROM PERIOD_MAJOR pm WHERE pm.PeriodID = p.PeriodID AND pm.MajorID = ?))
                """;

                try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
                    ps.setInt(1, sectionId);
                    ps.setInt(2, periodId);
                    ps.setInt(3, majorId);
                    ps.setInt(4, cohortId);
                    ps.setInt(5, majorId);
                    ps.setInt(6, cohortId);
                    ps.setInt(7, majorId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            auditRejected(conn, actorUserId, studentId, sectionId, "REGISTER", "Đợt đóng/hết hiệu lực hoặc lớp không áp dụng cho đợt/khóa/ngành");
                            throw new AppException("Đợt đăng ký đã đóng, không còn hiệu lực, hoặc lớp học phần không áp dụng cho đợt/khóa/ngành bạn đã chọn.", HttpStatus.BAD_REQUEST);
                        }
                        periodID = rs.getInt("PeriodID");
                        maxCredits = rs.getInt("MaxCredits");
                        semesterID = rs.getInt("SemesterID");
                        subjectID = rs.getInt("SubjectID");
                        credits = rs.getDouble("Credit");
                    }
                }

                // 3. Kiểm tra không đăng ký 2 lớp cùng 1 môn trong 1 học kỳ
                if (exists(conn, "SELECT 1 FROM ENROLLMENT WHERE StudentID = ? AND SubjectID = ? AND SemesterID = ? AND IsCurrent = 1", studentId, subjectID, semesterID)) {
                    conn.rollback();
                    auditRejected(conn, actorUserId, studentId, sectionId, "REGISTER", "Đã đăng ký môn này trong kỳ hiện tại");
                    throw new AppException("Bạn đã đăng ký học phần này trong học kỳ hiện tại.", HttpStatus.BAD_REQUEST);
                }

                // 4. Kiểm tra môn tiên quyết (chi tiết tên môn bị thiếu)
                String prereqSql = """
                    SELECT pre.SubjectCode, pre.SubjectName
                    FROM PREREQUISITE_SUBJECT p
                    JOIN SUBJECT pre ON pre.SubjectID = p.PrerequisiteSubjectID
                    WHERE p.SubjectID = ? AND p.ConditionType IN ('PREREQUISITE', 'PREVIOUS')
                      AND NOT EXISTS (
                          SELECT 1 FROM STUDENT_COURSE_HISTORY h
                          WHERE h.StudentID = ? AND h.SubjectID = p.PrerequisiteSubjectID AND h.IsPassed = 1
                      )
                """;
                List<String> missingPrereqs = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(prereqSql)) {
                    ps.setInt(1, subjectID);
                    ps.setInt(2, studentId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            missingPrereqs.add(rs.getString("SubjectCode") + " - " + rs.getString("SubjectName"));
                        }
                    }
                }
                if (!missingPrereqs.isEmpty()) {
                    conn.rollback();
                    auditRejected(conn, actorUserId, studentId, sectionId, "REGISTER", "Thiếu tiên quyết: " + String.join(", ", missingPrereqs));
                    throw new AppException("Bạn chưa hoàn thành học phần tiên quyết bắt buộc: " + String.join(", ", missingPrereqs) + ".", HttpStatus.BAD_REQUEST);
                }

                // 5. Kiểm tra môn song hành (Corequisite)
                String coreqSql = """
                    SELECT pre.SubjectCode, pre.SubjectName
                    FROM PREREQUISITE_SUBJECT p
                    JOIN SUBJECT pre ON pre.SubjectID = p.PrerequisiteSubjectID
                    WHERE p.SubjectID = ? AND p.ConditionType = 'COREQUISITE'
                      AND NOT EXISTS (
                          SELECT 1 FROM ENROLLMENT e
                          WHERE e.StudentID = ? AND e.SubjectID = p.PrerequisiteSubjectID AND e.SemesterID = ? AND e.IsCurrent = 1
                      )
                """;
                List<String> missingCoreqs = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(coreqSql)) {
                    ps.setInt(1, subjectID);
                    ps.setInt(2, studentId);
                    ps.setInt(3, semesterID);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            missingCoreqs.add(rs.getString("SubjectCode") + " - " + rs.getString("SubjectName"));
                        }
                    }
                }
                if (!missingCoreqs.isEmpty()) {
                    conn.rollback();
                    auditRejected(conn, actorUserId, studentId, sectionId, "REGISTER", "Thiếu môn song hành: " + String.join(", ", missingCoreqs));
                    throw new AppException("Bạn cần đăng ký đồng thời học phần song hành: " + String.join(", ", missingCoreqs) + ".", HttpStatus.BAD_REQUEST);
                }

                // 6. Kiểm tra hạn mức tín chỉ tối đa
                String creditsSql = "SELECT COALESCE(SUM(su.Credit), 0) FROM ENROLLMENT e JOIN SUBJECT su ON su.SubjectID = e.SubjectID WHERE e.StudentID = ? AND e.SemesterID = ? AND e.IsCurrent = 1";
                try (PreparedStatement ps = conn.prepareStatement(creditsSql)) {
                    ps.setInt(1, studentId);
                    ps.setInt(2, semesterID);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        double currentCredits = rs.getDouble(1);
                        if (currentCredits + credits > maxCredits) {
                            conn.rollback();
                            auditRejected(conn, actorUserId, studentId, sectionId, "REGISTER", String.format("Vượt trần tín chỉ đợt (%d): có %.1f + thêm %.1f TC", maxCredits, currentCredits, credits));
                            throw new AppException(String.format("Vượt quá hạn mức tín chỉ tối đa của đợt đăng ký (%d tín chỉ). Hiện bạn đã đăng ký %.1f TC, thêm môn này (%.1f TC) là %.1f TC.", maxCredits, currentCredits, credits, currentCredits + credits), HttpStatus.BAD_REQUEST);
                        }
                    }
                }

                // 7. Kiểm tra trùng lịch học chi tiết
                String conflictSql = """
                    SELECT su.SubjectCode, su.SubjectName, a.DayOfWeek, a.StartPeriod, a.EndPeriod
                    FROM ENROLLMENT e
                    JOIN SUBJECT su ON su.SubjectID = e.SubjectID
                    JOIN CLASS_SCHEDULE a ON a.SectionID = e.SectionID
                    JOIN CLASS_SCHEDULE b ON b.SectionID = ?
                    WHERE e.StudentID = ? AND e.SemesterID = ? AND e.IsCurrent = 1
                      AND a.DayOfWeek = b.DayOfWeek AND a.StartPeriod <= b.EndPeriod AND b.StartPeriod <= a.EndPeriod
                      AND a.StartWeek <= b.EndWeek AND b.StartWeek <= a.EndWeek
                      AND (a.WeekPattern = 'ALL' OR b.WeekPattern = 'ALL' OR a.WeekPattern = b.WeekPattern)
                """;
                try (PreparedStatement ps = conn.prepareStatement(conflictSql)) {
                    ps.setInt(1, sectionId);
                    ps.setInt(2, studentId);
                    ps.setInt(3, semesterID);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            String confCode = rs.getString("SubjectCode");
                            String confName = rs.getString("SubjectName");
                            int day = rs.getInt("DayOfWeek");
                            int start = rs.getInt("StartPeriod");
                            int end = rs.getInt("EndPeriod");
                            conn.rollback();
                            auditRejected(conn, actorUserId, studentId, sectionId, "REGISTER", String.format("Trùng lịch với %s (Thứ %d, tiết %d-%d)", confCode, day, start, end));
                            throw new AppException(String.format("Lịch học của lớp này bị trùng với môn đã đăng ký: %s - %s (Thứ %d, Tiết %d-%d).", confCode, confName, day, start, end), HttpStatus.BAD_REQUEST);
                        }
                    }
                }

                // 8. Khóa bi quan (Pessimistic Row Lock) và Cập nhật sĩ số lớp học phần
                String lockSeatsSql = "SELECT CurrentStudents, MaxStudents FROM COURSE_SECTION WITH (UPDLOCK, ROWLOCK) WHERE SectionID = ? AND SectionStatus = 'OPEN'";
                try (PreparedStatement ps = conn.prepareStatement(lockSeatsSql)) {
                    ps.setInt(1, sectionId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            auditRejected(conn, actorUserId, studentId, sectionId, "REGISTER", "Lớp không tồn tại/đã đóng");
                            throw new AppException("Lớp học phần không tồn tại hoặc đã đóng đăng ký.", HttpStatus.BAD_REQUEST);
                        }
                        int cur = rs.getInt("CurrentStudents");
                        int max = rs.getInt("MaxStudents");
                        if (cur >= max) {
                            conn.rollback();
                            auditRejected(conn, actorUserId, studentId, sectionId, "REGISTER", String.format("Hết chỗ (%d/%d)", cur, max));
                            throw new AppException(String.format("Lớp học phần đã hết chỗ (%d/%d). Vui lòng chọn lớp khác.", cur, max), HttpStatus.CONFLICT);
                        }
                    }
                }

                String updateSeatsSql = "UPDATE COURSE_SECTION SET CurrentStudents = CurrentStudents + 1 WHERE SectionID = ? AND SectionStatus = 'OPEN' AND CurrentStudents < MaxStudents";
                try (PreparedStatement ps = conn.prepareStatement(updateSeatsSql)) {
                    ps.setInt(1, sectionId);
                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        throw new AppException("Lớp học phần vừa hết chỗ do có người khác đăng ký trước.", HttpStatus.CONFLICT);
                    }
                }

                // 9. Xác định loại đăng ký (học lại nếu đã có kết quả học phần ở học kỳ trước)
                String registrationType = "FIRST_TIME";
                String historySql = "SELECT TOP 1 h.SemesterID FROM STUDENT_COURSE_HISTORY h WHERE h.StudentID = ? AND h.SubjectID = ? AND h.SemesterID <> ? ORDER BY h.SemesterID DESC";
                try (PreparedStatement ps = conn.prepareStatement(historySql)) {
                    ps.setInt(1, studentId);
                    ps.setInt(2, subjectID);
                    ps.setInt(3, semesterID);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) registrationType = "RETAKE";
                    }
                }

                // 10. Tạo bản ghi đăng ký ENROLLMENT
                long enrollmentID;
                String insertEnrSql = "INSERT INTO ENROLLMENT(StudentID, SubjectID, SectionID, SemesterID, RegistrationPeriodID, RegistrationType, Source) VALUES(?, ?, ?, ?, ?, ?, 'ONLINE')";
                try (PreparedStatement ps = conn.prepareStatement(insertEnrSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, studentId);
                    ps.setInt(2, subjectID);
                    ps.setInt(3, sectionId);
                    ps.setInt(4, semesterID);
                    ps.setInt(5, periodID);
                    ps.setString(6, registrationType);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            conn.rollback();
                            throw new AppException("Không thể khởi tạo mã đăng ký học phần.", HttpStatus.INTERNAL_SERVER_ERROR);
                        }
                        enrollmentID = keys.getLong(1);
                    }
                }

                // 11. Tính toán và cập nhật biểu phí học phí tự động
                addTuitionCharge(conn, studentId, semesterID, subjectID, enrollmentID, credits, registrationType);

                // 12. Ghi nhật ký hệ thống (Audit log)
                audit(conn, actorUserId, studentId, sectionId, "REGISTER", "SUCCESS", "Đăng ký thành công lớp " + sectionId);

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                if (isDuplicateKey(e)) {
                    throw new AppException("Bạn đã đăng ký học phần này trong học kỳ hiện tại.", HttpStatus.CONFLICT);
                }
                log.error("Lỗi SQL khi đăng ký học phần: {}", e.getMessage(), e);
                throw new AppException("Không thể hoàn tất đăng ký học phần do lỗi cơ sở dữ liệu. Vui lòng thử lại sau.", HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (SQLException e) {
            log.error("Lỗi kết nối cơ sở dữ liệu: {}", e.getMessage(), e);
            throw new AppException("Lỗi kết nối cơ sở dữ liệu", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Hủy đăng ký học phần: Hoàn trả số chỗ, hủy khoản phí học phí tương ứng và ghi nhận nhật ký.
     */
    public void cancel(Integer studentId, Long enrollmentId, Integer actorUserId, String reason) {
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int sectionID, semesterID, tuitionID = 0;
                String checkSql = """
                    SELECT e.SectionID, e.SemesterID, t.TuitionID, t.LockedAt, t.PaidAmount, cs.SectionStatus,
                           t.NetAmount,
                           COALESCE((SELECT SUM(tc.Amount) FROM TUITION_CHARGE tc
                                     WHERE tc.EnrollmentID = e.EnrollmentID AND tc.ChargeStatus = 'ACTIVE'), 0) AS OwnCharge
                    FROM ENROLLMENT e
                    JOIN COURSE_SECTION cs ON cs.SectionID = e.SectionID
                    JOIN REGISTRATION_PERIOD p ON p.SemesterID = e.SemesterID
                    JOIN STUDENT st ON st.StudentID = e.StudentID
                    LEFT JOIN STUDENT_TUITION t ON t.StudentID = e.StudentID AND t.SemesterID = e.SemesterID
                    WHERE e.EnrollmentID = ? AND e.StudentID = ? AND e.IsCurrent = 1
                      AND p.Status = 'OPEN' AND p.PhaseType <> 'ADD_ONLY'
                      AND GETDATE() BETWEEN p.StartTime AND p.EndTime
                      AND st.AcademicStatus = 'ACTIVE' AND st.IsTuitionBlocked = 0
                      AND cs.IsGradeLocked = 0
                """;

                try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
                    ps.setLong(1, enrollmentId);
                    ps.setInt(2, studentId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            throw new AppException("Không tìm thấy học phần đăng ký hợp lệ hoặc đợt hủy môn đã kết thúc.", HttpStatus.BAD_REQUEST);
                        }
                        sectionID = rs.getInt(1);
                        semesterID = rs.getInt(2);
                        tuitionID = rs.getInt(3);
                        if (rs.getTimestamp(4) != null) {
                            conn.rollback();
                            throw new AppException("Học phí học kỳ này đã bị chốt sổ kế toán; không thể hủy môn.", HttpStatus.FORBIDDEN);
                        }
                        java.math.BigDecimal paidAmount = rs.getBigDecimal(5);
                        java.math.BigDecimal netAmount = rs.getBigDecimal(7);
                        java.math.BigDecimal ownCharge = rs.getBigDecimal(8);
                        // Chi chan khi TIEN DA NUNG bao tron den hoc phan huy (huy se sinh hon thu -> can hoan/cong bo).
                        // Neu tien moi boi dap cac hoc phan khac chua nop, van cho huy va cong no tu dong dieu chinh.
                        if (paidAmount != null && netAmount != null && ownCharge != null
                                && paidAmount.compareTo(netAmount.subtract(ownCharge)) > 0) {
                            conn.rollback();
                            throw new AppException("Tiền đã nộp của học kỳ đang bao trùm học phần này; cần Phòng Tài vụ hoàn/bù trừ (chức năng 'Điều chỉnh giảm tiền đã thu') rồi mới hủy được.", HttpStatus.FORBIDDEN);
                        }
                        String sectionStatus = rs.getString(6);
                        if (!"OPEN".equalsIgnoreCase(sectionStatus)) {
                            conn.rollback();
                            throw new AppException("Lớp học phần đã đóng hoặc đã khóa sổ điểm; không thể hủy học phần.", HttpStatus.BAD_REQUEST);
                        }
                    }
                }

                // 1. Cập nhật ENROLLMENT thành hủy
                try (PreparedStatement ps = conn.prepareStatement("UPDATE ENROLLMENT SET IsCurrent = 0, EnrollmentStatus = 'CANCELLED', CancelledAt = SYSUTCDATETIME(), CancelledBy = ?, CancelReason = ? WHERE EnrollmentID = ? AND IsCurrent = 1")) {
                    ps.setInt(1, actorUserId);
                    ps.setString(2, reason == null || reason.isBlank() ? null : reason.trim());
                    ps.setLong(3, enrollmentId);
                    ps.executeUpdate();
                }

                // 2. Hoàn lại 1 chỗ cho lớp học phần
                try (PreparedStatement ps = conn.prepareStatement("UPDATE COURSE_SECTION SET CurrentStudents = CASE WHEN CurrentStudents > 0 THEN CurrentStudents - 1 ELSE 0 END WHERE SectionID = ?")) {
                    ps.setInt(1, sectionID);
                    ps.executeUpdate();
                }

                // 3. Hoàn hủy khoản học phí
                if (tuitionID > 0) {
                    try (PreparedStatement ps = conn.prepareStatement("UPDATE TUITION_CHARGE SET ChargeStatus = 'REVERSED' WHERE EnrollmentID = ? AND ChargeStatus = 'ACTIVE'")) {
                        ps.setLong(1, enrollmentId);
                        ps.executeUpdate();
                    }
                    refreshTuition(conn, tuitionID);
                }

                // 4. Ghi Audit Log
                audit(conn, actorUserId, studentId, sectionID, "CANCEL", "SUCCESS", reason != null ? reason : "Hủy đăng ký học phần");

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                log.error("Lỗi SQL khi hủy học phần: {}", e.getMessage(), e);
                throw new AppException("Không thể hủy học phần do lỗi cơ sở dữ liệu. Vui lòng thử lại sau.", HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (SQLException e) {
            log.error("Lỗi kết nối cơ sở dữ liệu: {}", e.getMessage(), e);
            throw new AppException("Lỗi kết nối cơ sở dữ liệu", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Tra cứu các lớp học phần thay thế khả dụng (cùng môn học) cho một enrollment hiện tại.
     */
    public List<CourseSectionDto> getAlternativeSections(Integer studentId, Long enrollmentId) {
        List<CourseSectionDto> list = new ArrayList<>();
        String sql = """
            SELECT cs.SectionID, cs.SectionCode, su.SubjectCode, su.SubjectName, su.Credit,
                   COALESCE(t.TeacherName, N'Chưa phân công') AS TeacherName,
                   (cs.MaxStudents - cs.CurrentStudents) AS Seats,
                   COALESCE((
                       SELECT STRING_AGG(CONCAT(N'Thứ ', s.DayOfWeek, N' (Tiết ', s.StartPeriod, N'-', s.EndPeriod, N') ', COALESCE(r.RoomCode, N'')), N'; ')
                       FROM CLASS_SCHEDULE s LEFT JOIN ROOM r ON r.RoomID = s.RoomID WHERE s.SectionID = cs.SectionID
                   ), N'Chưa xếp lịch') AS Schedule
             FROM ENROLLMENT e
             JOIN STUDENT st ON st.StudentID = e.StudentID
             LEFT JOIN CLASS cl ON cl.ClassID = st.ClassID
             JOIN COURSE_SECTION current_cs ON current_cs.SectionID = e.SectionID
             JOIN COURSE_SECTION cs ON cs.SubjectID = current_cs.SubjectID AND cs.SemesterID = current_cs.SemesterID AND cs.SectionID <> current_cs.SectionID
             JOIN SUBJECT su ON su.SubjectID = cs.SubjectID
             LEFT JOIN TEACHER t ON t.TeacherID = cs.TeacherID
             WHERE e.EnrollmentID = ? AND e.StudentID = ? AND e.IsCurrent = 1
               AND cs.SectionStatus = 'OPEN'
               AND (cs.RestrictedMajorID IS NULL OR cs.RestrictedMajorID = cl.MajorID)
             ORDER BY cs.SectionCode
        """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, enrollmentId);
            ps.setInt(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CourseSectionDto dto = new CourseSectionDto(
                            rs.getInt("SectionID"),
                            rs.getString("SectionCode"),
                            rs.getString("SubjectCode"),
                            rs.getString("SubjectName"),
                            rs.getBigDecimal("Credit"),
                            rs.getString("TeacherName"),
                            rs.getInt("Seats"),
                            rs.getString("Schedule")
                    );
                    list.add(dto);
                }
            }
        } catch (SQLException e) {
            log.error("Lỗi truy vấn danh sách lớp thay thế: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tải danh sách lớp thay thế", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return list;
    }

    /**
     * Nghiệp vụ Đổi lớp học phần (Change Section): Nguyên tử, giữ nguyên lớp cũ nếu đổi thất bại.
     */
    public void changeSection(Integer studentId, Long enrollmentId, Integer newSectionId, Integer actorUserId) {
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int oldSectionId, semesterID, subjectID;
                Integer studentMajorId;

                // 1. Kiểm tra enrollment cũ và điều kiện sinh viên/đợt
                String checkSql = """
                     SELECT e.SectionID, e.SemesterID, e.SubjectID, st.AcademicStatus, st.IsTuitionBlocked,
                            t.LockedAt, p.Status AS PeriodStatus, p.PhaseType, cl.MajorID, cs.SectionStatus, cs.IsGradeLocked
                    FROM ENROLLMENT e
                    JOIN COURSE_SECTION cs ON cs.SectionID = e.SectionID
                    JOIN REGISTRATION_PERIOD p ON p.SemesterID = e.SemesterID
                    JOIN STUDENT st ON st.StudentID = e.StudentID
                    LEFT JOIN CLASS cl ON cl.ClassID = st.ClassID
                    LEFT JOIN STUDENT_TUITION t ON t.StudentID = e.StudentID AND t.SemesterID = e.SemesterID
                    WHERE e.EnrollmentID = ? AND e.StudentID = ? AND e.IsCurrent = 1
                      AND p.Status = 'OPEN'
                      AND GETDATE() BETWEEN p.StartTime AND p.EndTime
                """;

                try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
                    ps.setLong(1, enrollmentId);
                    ps.setInt(2, studentId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            throw new AppException("Không tìm thấy học phần đã đăng ký hoặc đợt thay đổi lớp học phần đã kết thúc.", HttpStatus.BAD_REQUEST);
                        }
                        if (rs.getInt("IsTuitionBlocked") == 1) {
                            conn.rollback();
                            throw new AppException("Tài khoản của bạn đang bị chặn thao tác do chưa hoàn thành học phí.", HttpStatus.FORBIDDEN);
                        }
                        if (!"ACTIVE".equalsIgnoreCase(rs.getString("AcademicStatus"))) {
                            conn.rollback();
                            throw new AppException("Trạng thái học vụ của bạn không hợp lệ để thao tác đổi lớp.", HttpStatus.BAD_REQUEST);
                        }
                        if (rs.getTimestamp("LockedAt") != null) {
                            conn.rollback();
                            throw new AppException("Công nợ học kỳ này đã bị chốt; không thể thay đổi lớp học phần.", HttpStatus.FORBIDDEN);
                        }
                        String phaseType = rs.getString("PhaseType");
                        if ("WITHDRAW_ONLY".equalsIgnoreCase(phaseType)) {
                            conn.rollback();
                            throw new AppException("Đợt hiện tại chỉ cho phép rút môn, không được đổi lớp học phần.", HttpStatus.BAD_REQUEST);
                        }
                        if (!"OPEN".equalsIgnoreCase(rs.getString("SectionStatus"))) {
                            conn.rollback();
                            throw new AppException("Lớp hiện tại đã đóng hoặc đã khóa sổ điểm; không thể đổi lớp học phần.", HttpStatus.BAD_REQUEST);
                        }
                        if (rs.getInt("IsGradeLocked") == 1) {
                            conn.rollback();
                            throw new AppException("Sổ điểm lớp hiện tại đã khóa; không thể đổi lớp học phần.", HttpStatus.BAD_REQUEST);
                        }
                        oldSectionId = rs.getInt("SectionID");
                        semesterID = rs.getInt("SemesterID");
                        subjectID = rs.getInt("SubjectID");
                        studentMajorId = rs.getObject("MajorID") != null ? rs.getInt("MajorID") : null;
                    }
                }

                if (oldSectionId == newSectionId) {
                    conn.rollback();
                    throw new AppException("Bạn đang học lớp học phần này rồi, không cần đổi.", HttpStatus.BAD_REQUEST);
                }

                // 2. Kiểm tra lớp mới có hợp lệ, cùng môn học và cùng học kỳ không
                String targetSql = """
                    SELECT cs.SectionID, cs.SectionCode, cs.CurrentStudents, cs.MaxStudents
                    FROM COURSE_SECTION cs WITH (UPDLOCK, ROWLOCK)
                    WHERE cs.SectionID = ? AND cs.SubjectID = ? AND cs.SemesterID = ? AND cs.SectionStatus = 'OPEN' AND cs.IsGradeLocked = 0
                      AND (cs.RestrictedMajorID IS NULL OR cs.RestrictedMajorID = ?)
                """;
                try (PreparedStatement ps = conn.prepareStatement(targetSql)) {
                    ps.setInt(1, newSectionId);
                    ps.setInt(2, subjectID);
                    ps.setInt(3, semesterID);
                    if (studentMajorId != null) ps.setInt(4, studentMajorId); else ps.setNull(4, java.sql.Types.INTEGER);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            throw new AppException("Lớp học phần mới không hợp lệ, không cùng môn học hoặc không mở đăng ký.", HttpStatus.BAD_REQUEST);
                        }
                        int cur = rs.getInt("CurrentStudents");
                        int max = rs.getInt("MaxStudents");
                        if (cur >= max) {
                            conn.rollback();
                            throw new AppException(String.format("Lớp học phần mới đã hết chỗ (%d/%d). Vui lòng chọn lớp khác.", cur, max), HttpStatus.CONFLICT);
                        }
                    }
                }

                // 3. Kiểm tra trùng lịch của lớp mới với các môn học khác (ngoại trừ enrollment đang đổi)
                String conflictSql = """
                    SELECT su.SubjectCode, su.SubjectName, a.DayOfWeek, a.StartPeriod, a.EndPeriod
                    FROM ENROLLMENT e
                    JOIN SUBJECT su ON su.SubjectID = e.SubjectID
                    JOIN CLASS_SCHEDULE a ON a.SectionID = e.SectionID
                    JOIN CLASS_SCHEDULE b ON b.SectionID = ?
                    WHERE e.StudentID = ? AND e.SemesterID = ? AND e.IsCurrent = 1 AND e.EnrollmentID <> ?
                      AND a.DayOfWeek = b.DayOfWeek AND a.StartPeriod <= b.EndPeriod AND b.StartPeriod <= a.EndPeriod
                      AND a.StartWeek <= b.EndWeek AND b.StartWeek <= a.EndWeek
                      AND (a.WeekPattern = 'ALL' OR b.WeekPattern = 'ALL' OR a.WeekPattern = b.WeekPattern)
                """;
                try (PreparedStatement ps = conn.prepareStatement(conflictSql)) {
                    ps.setInt(1, newSectionId);
                    ps.setInt(2, studentId);
                    ps.setInt(3, semesterID);
                    ps.setLong(4, enrollmentId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            String confCode = rs.getString("SubjectCode");
                            String confName = rs.getString("SubjectName");
                            int day = rs.getInt("DayOfWeek");
                            int start = rs.getInt("StartPeriod");
                            int end = rs.getInt("EndPeriod");
                            conn.rollback();
                            throw new AppException(String.format("Lớp mới bị trùng lịch với môn %s - %s (Thứ %d, Tiết %d-%d).", confCode, confName, day, start, end), HttpStatus.BAD_REQUEST);
                        }
                    }
                }

                // 4. Atomic giảm sĩ số lớp cũ
                try (PreparedStatement ps = conn.prepareStatement("UPDATE COURSE_SECTION SET CurrentStudents = CASE WHEN CurrentStudents > 0 THEN CurrentStudents - 1 ELSE 0 END WHERE SectionID = ?")) {
                    ps.setInt(1, oldSectionId);
                    ps.executeUpdate();
                }

                // 5. Atomic tăng sĩ số lớp mới
                try (PreparedStatement ps = conn.prepareStatement("UPDATE COURSE_SECTION SET CurrentStudents = CurrentStudents + 1 WHERE SectionID = ? AND SectionStatus = 'OPEN' AND CurrentStudents < MaxStudents")) {
                    ps.setInt(1, newSectionId);
                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        throw new AppException("Lớp học phần mới vừa hết chỗ. Đã hủy giao dịch đổi lớp, giữ nguyên lớp cũ.", HttpStatus.CONFLICT);
                    }
                }

                // 6. Cập nhật ENROLLMENT sang lớp mới
                try (PreparedStatement ps = conn.prepareStatement("UPDATE ENROLLMENT SET SectionID = ? WHERE EnrollmentID = ?")) {
                    ps.setInt(1, newSectionId);
                    ps.setLong(2, enrollmentId);
                    ps.executeUpdate();
                }

                // 7. Ghi Audit Log
                audit(conn, actorUserId, studentId, newSectionId, "CHANGE_SECTION", "SUCCESS", "Đổi từ lớp " + oldSectionId + " sang lớp " + newSectionId);

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                if (isDuplicateKey(e)) {
                    throw new AppException("Bạn đã có đăng ký đang hoạt động ở lớp học phần này.", HttpStatus.CONFLICT);
                }
                log.error("Lỗi SQL khi đổi lớp học phần: {}", e.getMessage(), e);
                throw new AppException("Không thể đổi lớp học phần do lỗi cơ sở dữ liệu. Vui lòng thử lại sau.", HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (SQLException e) {
            log.error("Lỗi kết nối cơ sở dữ liệu: {}", e.getMessage(), e);
            throw new AppException("Lỗi kết nối cơ sở dữ liệu", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Danh sách các học phần sinh viên đã đăng ký.
     */
    public List<EnrollmentDto> getRegistrations(Integer studentId, Integer semesterId) {
        List<EnrollmentDto> list = new ArrayList<>();
        String sql = """
            SELECT e.EnrollmentID, e.SectionID, su.SubjectCode, su.SubjectName, su.Credit,
                   cs.SectionCode, t.TeacherName, sem.SemesterName, sem.AcademicYear,
                   e.EnrollmentStatus, e.RegistrationPeriodID, e.SemesterID
            FROM ENROLLMENT e
            JOIN SUBJECT su ON su.SubjectID = e.SubjectID
            JOIN COURSE_SECTION cs ON cs.SectionID = e.SectionID
            JOIN SEMESTER sem ON sem.SemesterID = e.SemesterID
            LEFT JOIN TEACHER t ON t.TeacherID = cs.TeacherID
            WHERE e.StudentID = ? AND e.IsCurrent = 1
        """ + (semesterId != null ? " AND e.SemesterID = ? " : "") + """
            ORDER BY sem.AcademicYear DESC, sem.SemesterID DESC, su.SubjectCode
        """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            if (semesterId != null) {
                ps.setInt(2, semesterId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String semLabel = rs.getString("SemesterName") + " (" + rs.getString("AcademicYear") + ")";
                    list.add(new EnrollmentDto(
                            rs.getLong("EnrollmentID"),
                            rs.getInt("SectionID"),
                            rs.getString("SubjectCode"),
                            rs.getString("SubjectName"),
                            rs.getBigDecimal("Credit"),
                            rs.getString("SectionCode"),
                            rs.getString("TeacherName"),
                            semLabel,
                            rs.getString("EnrollmentStatus"),
                            rs.getInt("RegistrationPeriodID"),
                            rs.getInt("SemesterID")
                    ));
                }
            }
        } catch (SQLException e) {
            log.error("Lỗi truy vấn học phần đã đăng ký: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tải danh sách môn đã đăng ký", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return list;
    }

    /**
     * Thời khóa biểu của sinh viên.
     */
    public List<ScheduleItemDto> getTimetable(Integer studentId, Integer semesterId) {
        List<ScheduleItemDto> list = new ArrayList<>();
        String sql = """
            SELECT su.SubjectCode, su.SubjectName, cs.SectionCode,
                   sch.DayOfWeek, sch.StartPeriod, sch.EndPeriod,
                   sch.StartWeek, sch.EndWeek, sch.WeekPattern,
                   COALESCE(r.RoomCode, N'—') AS RoomCode,
                   COALESCE(t.TeacherName, N'Chưa phân công') AS TeacherName
            FROM ENROLLMENT e
            JOIN COURSE_SECTION cs ON cs.SectionID = e.SectionID
            JOIN SUBJECT su ON su.SubjectID = e.SubjectID
            JOIN CLASS_SCHEDULE sch ON sch.SectionID = cs.SectionID
            LEFT JOIN ROOM r ON r.RoomID = sch.RoomID
            LEFT JOIN TEACHER t ON t.TeacherID = cs.TeacherID
            WHERE e.StudentID = ? AND e.IsCurrent = 1
        """ + (semesterId != null ? " AND e.SemesterID = ? " : "") + """
            ORDER BY sch.DayOfWeek, sch.StartPeriod
        """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            if (semesterId != null) {
                ps.setInt(2, semesterId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new ScheduleItemDto(
                            rs.getString("SubjectCode"),
                            rs.getString("SubjectName"),
                            rs.getString("SectionCode"),
                            rs.getInt("DayOfWeek"),
                            rs.getInt("StartPeriod"),
                            rs.getInt("EndPeriod"),
                            rs.getInt("StartWeek"),
                            rs.getInt("EndWeek"),
                            rs.getString("WeekPattern"),
                            rs.getString("RoomCode"),
                            rs.getString("TeacherName")
                    ));
                }
            }
        } catch (SQLException e) {
            log.error("Lỗi truy vấn thời khóa biểu: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tải thời khóa biểu", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return list;
    }

    /**
     * Chương trình đào tạo chuẩn của sinh viên.
     */
    public List<CurriculumItemDto> getCurriculum(Integer studentId) {
        List<CurriculumItemDto> list = new ArrayList<>();
        String sql = """
            SELECT su.SubjectID, su.SubjectCode, su.SubjectName, su.Credit,
                   cd.CourseCategory, cd.RecommendedSemester,
                   CASE WHEN EXISTS(
                       SELECT 1 FROM STUDENT_COURSE_HISTORY h
                       WHERE h.StudentID = st.StudentID AND h.SubjectID = su.SubjectID AND h.IsPassed = 1
                   ) THEN N'Đã hoàn thành' ELSE N'Chưa tích lũy' END AS Completion
            FROM STUDENT st
            JOIN CLASS cl ON cl.ClassID = st.ClassID
            JOIN CURRICULUM cur ON cur.MajorID = cl.MajorID AND cur.CohortID = cl.CohortID AND cur.Status = 'APPROVED'
            JOIN CURRICULUM_DETAIL cd ON cd.CurriculumID = cur.CurriculumID
            JOIN SUBJECT su ON su.SubjectID = cd.SubjectID
            WHERE st.StudentID = ?
              AND cur.VersionNo = (
                  SELECT MAX(c2.VersionNo) FROM CURRICULUM c2
                  WHERE c2.MajorID = cur.MajorID AND c2.CohortID = cur.CohortID AND c2.Status = 'APPROVED'
              )
            ORDER BY cd.RecommendedSemester, su.SubjectCode
        """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new CurriculumItemDto(
                            rs.getInt("SubjectID"),
                            rs.getString("SubjectCode"),
                            rs.getString("SubjectName"),
                            rs.getBigDecimal("Credit"),
                            rs.getInt("RecommendedSemester"),
                            rs.getString("CourseCategory"),
                            null,
                            rs.getString("Completion")
                    ));
                }
            }
        } catch (SQLException e) {
            log.error("Lỗi truy vấn chương trình học: {}", e.getMessage(), e);
            throw new AppException("Lỗi cơ sở dữ liệu khi tải chương trình đào tạo", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return list;
    }

    // --- Helper Methods ---

    private boolean exists(Connection conn, String sql, Object... values) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                ps.setObject(i + 1, values[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private void addTuitionCharge(Connection c, int studentID, int semesterID, int subjectID, long enrollmentID, double credits, String registrationType) throws SQLException {
        int tuitionID = 0;
        try (PreparedStatement p = c.prepareStatement("SELECT TuitionID, LockedAt FROM STUDENT_TUITION WITH(UPDLOCK,ROWLOCK) WHERE StudentID = ? AND SemesterID = ?")) {
            p.setInt(1, studentID);
            p.setInt(2, semesterID);
            try (ResultSet r = p.executeQuery()) {
                if (r.next()) {
                    tuitionID = r.getInt(1);
                    if (r.getTimestamp(2) != null) {
                        throw new AppException("Học phí học kỳ này đã bị chốt; không thể thay đổi đăng ký.", HttpStatus.FORBIDDEN);
                    }
                }
            }
        }

        if (tuitionID == 0) {
            try (PreparedStatement insert = c.prepareStatement("INSERT INTO STUDENT_TUITION(StudentID, SemesterID) VALUES(?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                insert.setInt(1, studentID);
                insert.setInt(2, semesterID);
                insert.executeUpdate();
                try (ResultSet keys = insert.getGeneratedKeys()) {
                    keys.next();
                    tuitionID = keys.getInt(1);
                }
            }
        }

        String rateSql = """
            SELECT TOP 1 su.SubjectCode, su.SubjectName,
                   COALESCE(r.PricePerCredit, su.PricePerCredit) AS UnitPrice,
                   CASE WHEN ? IN ('RETAKE','IMPROVE') THEN COALESCE(r.RetakeMultiplier, 1) ELSE CAST(1 AS DECIMAL(6,3)) END AS Multiplier,
                   sem.AcademicYear, st.TrainingSystem
            FROM SUBJECT su
            JOIN SEMESTER sem ON sem.SemesterID = ?
            JOIN STUDENT st ON st.StudentID = ?
            LEFT JOIN CLASS cl ON cl.ClassID = st.ClassID
            LEFT JOIN TUITION_RATE r ON r.AcademicYear = sem.AcademicYear AND r.TrainingSystem = st.TrainingSystem
                 AND (r.CohortID IS NULL OR r.CohortID = cl.CohortID)
                 AND (r.FacultyID IS NULL OR r.FacultyID = su.FacultyID)
                 AND r.IsActive = 1
                 AND r.EffectiveFrom <= COALESCE(sem.StartDate, CAST(GETDATE() AS DATE))
                 AND (r.EffectiveTo IS NULL OR r.EffectiveTo >= COALESCE(sem.StartDate, CAST(GETDATE() AS DATE)))
            WHERE su.SubjectID = ?
            ORDER BY CASE WHEN r.RateID IS NULL THEN 1 ELSE 0 END,
                     CASE WHEN r.CohortID IS NOT NULL THEN 0 ELSE 1 END,
                     CASE WHEN r.FacultyID IS NOT NULL THEN 0 ELSE 1 END,
                     r.EffectiveFrom DESC
        """;

        String code, name, year, system;
        double price, multiplier;
        try (PreparedStatement p = c.prepareStatement(rateSql)) {
            p.setString(1, registrationType);
            p.setInt(2, semesterID);
            p.setInt(3, studentID);
            p.setInt(4, subjectID);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next() || r.getBigDecimal("UnitPrice") == null) {
                    throw new AppException("Chưa cấu hình đơn giá tín chỉ cho học phần này.", HttpStatus.BAD_REQUEST);
                }
                code = r.getString("SubjectCode");
                name = r.getString("SubjectName");
                price = r.getDouble("UnitPrice");
                multiplier = r.getDouble("Multiplier");
                year = r.getString("AcademicYear");
                system = r.getString("TrainingSystem");
            }
        }

        BigDecimal amount = BigDecimal.valueOf(credits)
                .multiply(BigDecimal.valueOf(price))
                .multiply(BigDecimal.valueOf(multiplier))
                .setScale(2, RoundingMode.HALF_UP);

        try (PreparedStatement p = c.prepareStatement("INSERT INTO TUITION_CHARGE(TuitionID, EnrollmentID, SubjectCodeSnapshot, SubjectNameSnapshot, Credits, UnitPrice, Multiplier, Amount) VALUES(?, ?, ?, ?, ?, ?, ?, ?)")) {
            p.setInt(1, tuitionID);
            p.setLong(2, enrollmentID);
            p.setString(3, code);
            p.setString(4, name);
            p.setDouble(5, credits);
            p.setDouble(6, price);
            p.setDouble(7, multiplier);
            p.setBigDecimal(8, amount);
            p.executeUpdate();
        }

        try (PreparedStatement p = c.prepareStatement("UPDATE STUDENT_TUITION SET RateSnapshot = ?, CalculatedAt = SYSUTCDATETIME() WHERE TuitionID = ?")) {
            p.setString(1, year + " / " + system + " / " + price + " VND/tín chỉ");
            p.setInt(2, tuitionID);
            p.executeUpdate();
        }

        refreshTuition(c, tuitionID);
    }

    private void refreshTuition(Connection c, long tuitionID) throws SQLException {
        // CK_TUITION_Amounts: NetAmount = GrossAmount và NetAmount >= 0.
        String sql = """
            UPDATE t
            SET TotalCredits = x.Credits,
                GrossAmount  = x.Gross,
                NetAmount = x.Gross,
                TuitionStatus = CASE
                    WHEN t.PaidAmount = 0 THEN 'UNPAID'
                    WHEN t.PaidAmount >= x.Gross THEN 'PAID'
                    ELSE 'PARTIAL' END,
                CalculatedAt = SYSUTCDATETIME()
            FROM STUDENT_TUITION t
            CROSS APPLY (
                SELECT COALESCE((SELECT SUM(tc.Credits) FROM TUITION_CHARGE tc WHERE tc.TuitionID = t.TuitionID AND tc.ChargeStatus = 'ACTIVE'), 0) AS Credits,
                       COALESCE((SELECT SUM(tc.Amount) FROM TUITION_CHARGE tc WHERE tc.TuitionID = t.TuitionID AND tc.ChargeStatus = 'ACTIVE'), 0) AS Gross
            ) x
            WHERE t.TuitionID = ?
        """;
        try (PreparedStatement p = c.prepareStatement(sql)) {
            p.setLong(1, tuitionID);
            p.executeUpdate();
        }
    }

    private void audit(Connection c, int actor, int student, int section, String action, String status, String reason) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO REGISTRATION_AUDIT_LOG(ActorUserID, ActorRole, ActionType, StudentID, SectionID, ResultStatus, Reason) VALUES(?, N'STUDENT', ?, ?, ?, ?, ?)")) {
            ps.setInt(1, actor);
            ps.setString(2, action);
            ps.setInt(3, student);
            ps.setInt(4, section);
            ps.setString(5, status);
            ps.setString(6, reason);
            ps.executeUpdate();
        }
    }

    /**
     * Ghi audit REJECTED sau khi giao dịch chính đã rollback.
     * Loi ghi audit KHONG duoc che lan loi nghiep vu goc nen toan bo exception o day bi ngam bo qua.
     */
    private void auditRejected(Connection c, int actor, int student, int section, String action, String reason) {
        try {
            String clipped = reason != null && reason.length() > 500 ? reason.substring(0, 497) + "..." : reason;
            audit(c, actor, student, section, action, "REJECTED", clipped);
            c.commit();
        } catch (SQLException ignore) {
            try { c.rollback(); } catch (SQLException rollbackIgnored) {}
        }
    }

    /**
     * SQL Server trả 2627 (vi phạm UNIQUE constraint) hoặc 2601 (trùng khóa UNIQUE index)
     * khi hai yêu cầu đăng ký cùng lúc vượt qua bước kiểm tra trùng.
     */
    private static boolean isDuplicateKey(SQLException e) {
        int code = e.getErrorCode();
        return code == 2627 || code == 2601;
    }
}
