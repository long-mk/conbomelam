package com.qlhp.teacher.service;

import com.qlhp.auth.model.AppUser;
import com.qlhp.auth.repository.AppUserRepository;
import com.qlhp.common.AppException;
import com.qlhp.student.service.StudentAcademicService;
import com.qlhp.teacher.dto.TeacherDtos.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.util.*;

@Service
public class TeacherService {
    private static final Logger log = LoggerFactory.getLogger(TeacherService.class);
    private final DataSource dataSource;
    private final AppUserRepository users;
    private final StudentAcademicService academic;
    /* Tran so dong tra ve cho danh sach so diem da khoa. Khong co tran thi mot truong
       da dung 40 hoc ky se keo toan bo ve browser; DashboardPage lai render khong phan trang. */
    @Value("${app.teacher.locked-sections-limit:500}")
    private int lockedSectionsLimit;

    public TeacherService(DataSource dataSource, AppUserRepository users, StudentAcademicService academic) {
        this.dataSource = dataSource;
        this.users = users;
        this.academic = academic;
    }

    private AppUser requireTeacher(String username) {
        AppUser user = users.findByUserNameIgnoreCase(username)
                .orElseThrow(() -> new AppException("Không tìm thấy tài khoản giảng viên.", HttpStatus.UNAUTHORIZED));
        if (user.getTeacherId() == null) throw new AppException("Tài khoản chưa liên kết hồ sơ giảng viên.", HttpStatus.FORBIDDEN);
        return user;
    }

    public List<SemesterOption> getSemesters(String username) {
        requireTeacher(username);
        String sql = "SELECT SemesterID, SemesterName + N' (' + AcademicYear + N')' AS Label, Status FROM SEMESTER ORDER BY AcademicYear DESC, SemesterID DESC";
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql); ResultSet r = p.executeQuery()) {
            List<SemesterOption> out = new ArrayList<>();
            while (r.next()) out.add(new SemesterOption(r.getInt("SemesterID"), r.getString("Label"), r.getString("Status")));
            return out;
        } catch (SQLException e) { throw failure("tải danh sách học kỳ", e); }
    }

    public TeacherProfile getProfile(String username) {
        int teacherId = requireTeacher(username).getTeacherId();
        String sql = "SELECT t.TeacherID,t.TeacherCode,t.TeacherName,t.Email,t.Phone,t.Degree,t.MaxTeachingHours,t.IsActive,f.FacultyCode,f.FacultyName,u.UserName FROM TEACHER t LEFT JOIN FACULTY f ON f.FacultyID=t.FacultyID LEFT JOIN APP_USER u ON u.TeacherID=t.TeacherID WHERE t.TeacherID=?";
        try (Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)) {
            p.setInt(1,teacherId);try(ResultSet r=p.executeQuery()){if(!r.next())throw new AppException("Không tìm thấy hồ sơ giảng viên.",HttpStatus.NOT_FOUND);return new TeacherProfile(r.getInt("TeacherID"),r.getString("TeacherCode"),r.getString("TeacherName"),r.getString("Email"),r.getString("Phone"),r.getString("Degree"),r.getBigDecimal("MaxTeachingHours"),r.getBoolean("IsActive"),r.getString("FacultyCode"),r.getString("FacultyName"),r.getString("UserName"));}
        } catch(SQLException e){throw failure("tải hồ sơ giảng viên",e);}
    }

    public void updateProfile(String username, ProfileUpdate update) {
        AppUser actor=requireTeacher(username);
        try(Connection c=dataSource.getConnection()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("UPDATE TEACHER SET TeacherName=?,Email=?,Phone=? WHERE TeacherID=? AND NOT EXISTS(SELECT 1 FROM TEACHER WHERE UPPER(Email)=UPPER(?) AND TeacherID<>?)")){
                p.setString(1,update.teacherName().trim());p.setString(2,update.email().trim());p.setString(3,update.phone()==null||update.phone().isBlank()?null:update.phone().trim());p.setInt(4,actor.getTeacherId());p.setString(5,update.email().trim());p.setInt(6,actor.getTeacherId());
                if(p.executeUpdate()!=1){c.rollback();throw new AppException("Email đã được sử dụng hoặc không tìm thấy hồ sơ giảng viên.",HttpStatus.CONFLICT);}
                try(PreparedStatement u=c.prepareStatement("UPDATE APP_USER SET UpdatedAt=SYSUTCDATETIME() WHERE UserID=?")){u.setInt(1,actor.getUserId());u.executeUpdate();}
                c.commit();
            }catch(SQLException|RuntimeException e){c.rollback();throw e;}
        }catch(SQLException e){throw failure("cập nhật hồ sơ giảng viên",e);}
    }

    public DashboardStats getDashboardStats(String username,Integer semesterId){
        AppUser actor=requireTeacher(username);
        String sql="""
            SELECT
              (SELECT COUNT(*) FROM COURSE_SECTION WHERE TeacherID=? AND (? IS NULL OR SemesterID=?)) SectionsCount,
              (SELECT COUNT(DISTINCT e.StudentID) FROM ENROLLMENT e JOIN COURSE_SECTION cs ON cs.SectionID=e.SectionID WHERE cs.TeacherID=? AND e.IsCurrent=1 AND (? IS NULL OR cs.SemesterID=?)) ActiveStudents,
              (SELECT COUNT(DISTINCT e.StudentID) FROM ENROLLMENT e JOIN COURSE_SECTION cs ON cs.SectionID=e.SectionID JOIN STUDENT_COURSE_HISTORY h ON h.StudentID=e.StudentID AND h.SubjectID=cs.SubjectID AND h.SemesterID=cs.SemesterID WHERE cs.TeacherID=? AND e.IsCurrent=1 AND h.Grade10 IS NOT NULL AND (? IS NULL OR cs.SemesterID=?)) GradedStudents,
              (SELECT COALESCE(SUM(MaxStudents),0) FROM COURSE_SECTION WHERE TeacherID=? AND (? IS NULL OR SemesterID=?)) MaxCapacity,
              (SELECT COUNT(*) FROM NOTIFICATION WHERE UserID=? AND Status='UNREAD') Unread,
              (SELECT COUNT(DISTINCT ClassID) FROM CLASS WHERE AdvisorTeacherID=?) AdvisedClasses,
              (SELECT COUNT(*) FROM STUDENT s JOIN CLASS cl ON cl.ClassID=s.ClassID WHERE cl.AdvisorTeacherID=?) AdvisedStudents
            """;
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            int i=1;
            for(int group=0;group<4;group++){
                p.setInt(i++,actor.getTeacherId());
                if(semesterId==null){p.setNull(i++,Types.INTEGER);p.setNull(i++,Types.INTEGER);}else{p.setInt(i++,semesterId);p.setInt(i++,semesterId);}
            }
            p.setInt(i++,actor.getUserId());p.setInt(i++,actor.getTeacherId());p.setInt(i,actor.getTeacherId());
            try(ResultSet r=p.executeQuery()){r.next();return new DashboardStats(r.getInt("SectionsCount"),r.getInt("ActiveStudents"),r.getInt("GradedStudents"),r.getInt("MaxCapacity"),r.getInt("Unread"),r.getInt("AdvisedClasses"),r.getInt("AdvisedStudents"));}
        }catch(SQLException e){throw failure("tải thống kê giảng dạy",e);}
    }

    public List<NotificationItem> getNotifications(String username,String status){
        int userId=requireTeacher(username).getUserId();
        String filter=status==null||status.isBlank()||"ALL".equalsIgnoreCase(status)?null:status.toUpperCase(Locale.ROOT);
        if(filter!=null&&!List.of("READ","UNREAD").contains(filter))throw new AppException("Bộ lọc thông báo không hợp lệ.",HttpStatus.BAD_REQUEST);
        String sql="SELECT NotificationID,Title,Message,Channel,Status,CreatedAt,ReadAt FROM NOTIFICATION WHERE UserID=? AND (? IS NULL OR Status=?) ORDER BY CreatedAt DESC";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setInt(1,userId);p.setString(2,filter);p.setString(3,filter);
            try(ResultSet r=p.executeQuery()){List<NotificationItem> out=new ArrayList<>();while(r.next())out.add(new NotificationItem(r.getLong("NotificationID"),r.getString("Title"),r.getString("Message"),r.getString("Channel"),r.getString("Status"),r.getTimestamp("CreatedAt")==null?null:r.getTimestamp("CreatedAt").toLocalDateTime(),r.getTimestamp("ReadAt")==null?null:r.getTimestamp("ReadAt").toLocalDateTime()));return out;}
        }catch(SQLException e){throw failure("tải thông báo giảng viên",e);}
    }

    public void markNotificationRead(String username,long notificationId){
        int userId=requireTeacher(username).getUserId();
        try(Connection c=dataSource.getConnection()){
            try(PreparedStatement p=c.prepareStatement("UPDATE NOTIFICATION SET Status='READ',ReadAt=SYSUTCDATETIME() WHERE NotificationID=? AND UserID=? AND Status='UNREAD'")){
                p.setLong(1,notificationId);p.setInt(2,userId);if(p.executeUpdate()==1)return;
            }
            try(PreparedStatement p=c.prepareStatement("SELECT 1 FROM NOTIFICATION WHERE NotificationID=? AND UserID=?")){
                p.setLong(1,notificationId);p.setInt(2,userId);try(ResultSet r=p.executeQuery()){if(!r.next())throw new AppException("Không tìm thấy thông báo của tài khoản.",HttpStatus.NOT_FOUND);}}
            } catch(SQLException e){throw failure("đánh dấu thông báo đã đọc",e);}
    }

    public int markAllNotificationsRead(String username){
        int userId=requireTeacher(username).getUserId();
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement("UPDATE NOTIFICATION SET Status='READ',ReadAt=SYSUTCDATETIME() WHERE UserID=? AND Status='UNREAD'")){p.setInt(1,userId);return p.executeUpdate();}
        catch(SQLException e){throw failure("đánh dấu toàn bộ thông báo đã đọc",e);}
    }

    public List<ScheduleItem> getSchedule(String username, Integer semesterId) {
        int teacherId = requireTeacher(username).getTeacherId();
        String sql = """
            SELECT cs.SectionID, cs.SectionCode, su.SubjectCode, su.SubjectName,
                   sc.DayOfWeek, sc.StartPeriod, sc.EndPeriod, sc.StartWeek, sc.EndWeek, sc.WeekPattern,
                   COALESCE(r.RoomCode, N'—') AS RoomCode, COALESCE(r.Building, N'') AS Building,
                   se.SemesterName + N' ' + se.AcademicYear AS SemesterLabel
            FROM CLASS_SCHEDULE sc
            JOIN COURSE_SECTION cs ON cs.SectionID = sc.SectionID
            JOIN SUBJECT su ON su.SubjectID = cs.SubjectID
            JOIN SEMESTER se ON se.SemesterID = cs.SemesterID
            LEFT JOIN ROOM r ON r.RoomID = sc.RoomID
            WHERE cs.TeacherID = ? AND (? IS NULL OR cs.SemesterID = ?)
            ORDER BY sc.DayOfWeek, sc.StartPeriod, cs.SectionCode
            """;
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, teacherId);
            if (semesterId == null) { p.setNull(2, Types.INTEGER); p.setNull(3, Types.INTEGER); }
            else { p.setInt(2, semesterId); p.setInt(3, semesterId); }
            try (ResultSet r = p.executeQuery()) {
                List<ScheduleItem> out = new ArrayList<>();
                while (r.next()) out.add(new ScheduleItem(r.getInt("SectionID"), r.getString("SectionCode"), r.getString("SubjectCode"), r.getString("SubjectName"),
                        r.getInt("DayOfWeek"), r.getInt("StartPeriod"), r.getInt("EndPeriod"), r.getInt("StartWeek"), r.getInt("EndWeek"),
                        r.getString("WeekPattern"), r.getString("RoomCode"), r.getString("Building"), r.getString("SemesterLabel")));
                return out;
            }
        } catch (SQLException e) { throw failure("tải thời khóa biểu giảng dạy", e); }
    }

    public List<SectionItem> getSections(String username, Integer semesterId, String status, String keyword) {
        int teacherId = requireTeacher(username).getTeacherId();
        String sql = """
            SELECT cs.SectionID, cs.SectionCode, su.SubjectCode, su.SubjectName, su.Credit,
                   se.SemesterID, se.SemesterName + N' ' + se.AcademicYear AS SemesterLabel,
                   cs.SectionType, cs.CurrentStudents, cs.MaxStudents, cs.SectionStatus,
                   COALESCE((SELECT STRING_AGG(CONCAT(N'T', sc.DayOfWeek, N' (tiết ', sc.StartPeriod, N'-', sc.EndPeriod, N', ', COALESCE(r.RoomCode, N'—'), N')'), N'; ')
                             FROM CLASS_SCHEDULE sc LEFT JOIN ROOM r ON r.RoomID = sc.RoomID WHERE sc.SectionID = cs.SectionID), N'Chưa xếp lịch') AS Schedule,
                   CASE WHEN cs.IsGradeLocked = 1 OR cs.SectionStatus = 'LOCKED' THEN 1 ELSE 0 END AS GradeLocked
            FROM COURSE_SECTION cs JOIN SUBJECT su ON su.SubjectID = cs.SubjectID JOIN SEMESTER se ON se.SemesterID = cs.SemesterID
            WHERE cs.TeacherID = ? AND (? IS NULL OR cs.SemesterID = ?)
              AND (? IS NULL OR ? = '' OR ? = 'ALL' OR cs.SectionStatus = ?)
              AND (? IS NULL OR ? = '' OR cs.SectionCode LIKE ? OR su.SubjectCode LIKE ? OR su.SubjectName LIKE ?)
            ORDER BY se.AcademicYear DESC, se.SemesterID DESC, cs.SectionCode
            """;
        String kw = keyword == null || keyword.isBlank() ? null : "%" + keyword.trim() + "%";
        String st = status == null || status.isBlank() ? null : status.trim();
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            int i = 1; p.setInt(i++, teacherId);
            if (semesterId == null) { p.setNull(i++, Types.INTEGER); p.setNull(i++, Types.INTEGER); }
            else { p.setInt(i++, semesterId); p.setInt(i++, semesterId); }
            p.setString(i++, st); p.setString(i++, st); p.setString(i++, st); p.setString(i++, st);
            p.setString(i++, kw); p.setString(i++, kw); p.setString(i++, kw); p.setString(i++, kw); p.setString(i, kw);
            try (ResultSet r = p.executeQuery()) {
                List<SectionItem> out = new ArrayList<>();
                while (r.next()) out.add(new SectionItem(r.getInt("SectionID"), r.getString("SectionCode"), r.getString("SubjectCode"), r.getString("SubjectName"), r.getBigDecimal("Credit"),
                        r.getInt("SemesterID"), r.getString("SemesterLabel"), r.getString("SectionType"), r.getInt("CurrentStudents"), r.getInt("MaxStudents"),
                        r.getString("SectionStatus"), r.getString("Schedule"), r.getBoolean("GradeLocked")));
                return out;
            }
        } catch (SQLException e) { throw failure("tải danh sách lớp được phân công", e); }
    }

    public List<RosterItem> getRoster(String username, int sectionId) {
        int teacherId = requireTeacher(username).getTeacherId();
        String sql = """
            SELECT s.StudentID, s.StudentCode, s.StudentName, COALESCE(c.ClassName, N'—') AS ClassName, e.EnrollmentStatus, e.RegistrationType
            FROM ENROLLMENT e JOIN COURSE_SECTION cs ON cs.SectionID = e.SectionID JOIN STUDENT s ON s.StudentID = e.StudentID
            LEFT JOIN CLASS c ON c.ClassID = s.ClassID
            WHERE e.SectionID = ? AND cs.TeacherID = ? AND e.IsCurrent = 1
            ORDER BY s.StudentCode
            """;
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, sectionId); p.setInt(2, teacherId);
            try (ResultSet r = p.executeQuery()) {
                List<RosterItem> out = new ArrayList<>();
                while (r.next()) out.add(new RosterItem(r.getInt("StudentID"), r.getString("StudentCode"), r.getString("StudentName"), r.getString("ClassName"), r.getString("EnrollmentStatus"), r.getString("RegistrationType")));
                return out;
            }
        } catch (SQLException e) { throw failure("tải danh sách sinh viên lớp học phần", e); }
    }

    public List<GradeItem> getGrades(String username, int sectionId) {
        int teacherId = requireTeacher(username).getTeacherId();
        String sql = """
            SELECT s.StudentID, s.StudentCode, s.StudentName, COALESCE(c.ClassName, N'—') AS ClassName,
                   COALESCE(h.AttemptNo, 1) AS AttemptNo, h.ProcessGrade, h.ExamGrade, h.Grade10, h.Grade4,
                   h.LetterGrade, h.IsPassed, u.UserName AS RecordedBy, h.RecordedAt,
                   CASE WHEN cs.IsGradeLocked = 1 OR cs.SectionStatus = 'LOCKED' THEN 1 ELSE 0 END AS SectionLocked
            FROM ENROLLMENT e JOIN COURSE_SECTION cs ON cs.SectionID = e.SectionID JOIN STUDENT s ON s.StudentID = e.StudentID
            LEFT JOIN CLASS c ON c.ClassID = s.ClassID
            OUTER APPLY (SELECT TOP 1 * FROM STUDENT_COURSE_HISTORY x WHERE x.StudentID = s.StudentID AND x.SubjectID = cs.SubjectID AND x.SemesterID = cs.SemesterID ORDER BY x.AttemptNo DESC) h
            LEFT JOIN APP_USER u ON u.UserID = h.RecordedBy
            WHERE e.SectionID = ? AND cs.TeacherID = ? AND e.IsCurrent = 1 ORDER BY s.StudentCode
            """;
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, sectionId); p.setInt(2, teacherId);
            try (ResultSet r = p.executeQuery()) {
                List<GradeItem> out = new ArrayList<>();
                while (r.next()) out.add(new GradeItem(r.getInt("StudentID"), r.getString("StudentCode"), r.getString("StudentName"), r.getString("ClassName"),
                        r.getInt("AttemptNo"), r.getBigDecimal("ProcessGrade"), r.getBigDecimal("ExamGrade"), r.getBigDecimal("Grade10"), r.getBigDecimal("Grade4"),
                        r.getString("LetterGrade"), (Boolean) r.getObject("IsPassed"), r.getString("RecordedBy"), r.getTimestamp("RecordedAt") == null ? null : r.getTimestamp("RecordedAt").toLocalDateTime(), r.getBoolean("SectionLocked")));
                return out;
            }
        } catch (SQLException e) { throw failure("tải bảng điểm lớp học phần", e); }
    }

    public int saveGrades(String username, int sectionId, List<GradeSave> grades) {
        AppUser actor = requireTeacher(username);
        if (grades == null || grades.isEmpty()) throw new AppException("Chưa có điểm để lưu.", HttpStatus.BAD_REQUEST);
        Set<Integer> seen = new HashSet<>();
        for (GradeSave g : grades) {
            if (g.studentId() == null || !seen.add(g.studentId())) throw new AppException("Danh sách điểm có mã sinh viên trống hoặc bị lặp.", HttpStatus.BAD_REQUEST);
            if (g.processGrade() == null && g.examGrade() == null) throw new AppException("Nhập ít nhất một cột điểm cho mỗi sinh viên được gửi.", HttpStatus.BAD_REQUEST);
        }
        try (Connection c = dataSource.getConnection()) {
            c.setAutoCommit(false);
            try {
                int subjectId, semesterId;
                try (PreparedStatement p = c.prepareStatement("SELECT SubjectID, SemesterID, IsGradeLocked, SectionStatus FROM COURSE_SECTION WITH (UPDLOCK, HOLDLOCK) WHERE SectionID = ? AND TeacherID = ?")) {
                    p.setInt(1, sectionId); p.setInt(2, actor.getTeacherId());
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next()) throw new AppException("Không tìm thấy lớp hoặc bạn không được phân công lớp này.", HttpStatus.NOT_FOUND);
                        if (r.getBoolean("IsGradeLocked") || "LOCKED".equalsIgnoreCase(r.getString("SectionStatus"))) throw new AppException("Sổ điểm đã khóa; không thể chỉnh sửa.", HttpStatus.CONFLICT);
                        subjectId = r.getInt("SubjectID"); semesterId = r.getInt("SemesterID");
                    }
                }
                String enrolledSql = "SELECT 1 FROM ENROLLMENT WHERE SectionID = ? AND StudentID = ? AND IsCurrent = 1";
                String existingSql = "SELECT TOP 1 HistoryID FROM STUDENT_COURSE_HISTORY WITH (UPDLOCK, HOLDLOCK) WHERE StudentID = ? AND SubjectID = ? AND SemesterID = ? ORDER BY AttemptNo DESC";
                String updateSql = "UPDATE STUDENT_COURSE_HISTORY SET ProcessGrade=?, ExamGrade=?, Grade10=?, Grade4=?, LetterGrade=?, IsPassed=?, Source='MANUAL', RecordedAt=SYSUTCDATETIME(), RecordedBy=? WHERE HistoryID=?";
                String insertSql = "INSERT INTO STUDENT_COURSE_HISTORY(StudentID,SubjectID,SemesterID,AttemptNo,ProcessGrade,ExamGrade,Grade10,Grade4,LetterGrade,IsPassed,Source,RecordedAt,RecordedBy) VALUES(?,?,?,(SELECT COALESCE(MAX(AttemptNo),0)+1 FROM STUDENT_COURSE_HISTORY WHERE StudentID=? AND SubjectID=?),?,?,?,?,?,?,'MANUAL',SYSUTCDATETIME(),?)";
                int saved = 0;
                try (PreparedStatement enrolled = c.prepareStatement(enrolledSql); PreparedStatement existing = c.prepareStatement(existingSql);
                     PreparedStatement update = c.prepareStatement(updateSql); PreparedStatement insert = c.prepareStatement(insertSql)) {
                    for (GradeSave g : grades) {
                        enrolled.setInt(1, sectionId); enrolled.setInt(2, g.studentId());
                        try (ResultSet r = enrolled.executeQuery()) { if (!r.next()) throw new AppException("Sinh viên " + g.studentId() + " không còn đăng ký lớp này.", HttpStatus.BAD_REQUEST); }
                        BigDecimal total = grade10(g.processGrade(), g.examGrade());
                        BigDecimal grade4 = grade4(total);
                        String letter = letter(total);
                        boolean passed = total.compareTo(new BigDecimal("4.0")) >= 0;
                        existing.setInt(1, g.studentId()); existing.setInt(2, subjectId); existing.setInt(3, semesterId);
                        Long historyId;
                        try (ResultSet r = existing.executeQuery()) { historyId = r.next() ? r.getLong(1) : null; }
                        if (historyId == null) {
                            insert.setInt(1, g.studentId()); insert.setInt(2, subjectId); insert.setInt(3, semesterId); insert.setInt(4, g.studentId()); insert.setInt(5, subjectId);
                            insert.setBigDecimal(6, g.processGrade()); insert.setBigDecimal(7, g.examGrade()); insert.setBigDecimal(8, total); insert.setBigDecimal(9, grade4);
                            insert.setString(10, letter); insert.setBoolean(11, passed); insert.setInt(12, actor.getUserId()); insert.executeUpdate();
                        } else {
                            update.setBigDecimal(1, g.processGrade()); update.setBigDecimal(2, g.examGrade()); update.setBigDecimal(3, total); update.setBigDecimal(4, grade4);
                            update.setString(5, letter); update.setBoolean(6, passed); update.setInt(7, actor.getUserId()); update.setLong(8, historyId); update.executeUpdate();
                        }
                        saved++;
                    }
                }
                audit(c, actor.getUserId(), "TEACHER", "SAVE_SECTION_GRADES", sectionId, saved + " bảng điểm được cập nhật.");
                c.commit(); return saved;
            } catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        } catch (SQLException e) { throw failure("lưu bảng điểm", e); }
    }

    public void lockGrades(String username, int sectionId) {
        AppUser actor = requireTeacher(username);
        try (Connection c = dataSource.getConnection()) {
            c.setAutoCommit(false);
            try {
                String label;
                try (PreparedStatement p = c.prepareStatement("SELECT cs.SectionCode, su.SubjectName FROM COURSE_SECTION cs WITH (UPDLOCK, HOLDLOCK) JOIN SUBJECT su ON su.SubjectID=cs.SubjectID WHERE cs.SectionID=? AND cs.TeacherID=?")) {
                    p.setInt(1, sectionId); p.setInt(2, actor.getTeacherId());
                    try (ResultSet r = p.executeQuery()) { if (!r.next()) throw new AppException("Không tìm thấy lớp hoặc bạn không được phân công.", HttpStatus.NOT_FOUND); label = r.getString(1) + " (" + r.getString(2) + ")"; }
                }
                try (PreparedStatement p = c.prepareStatement("UPDATE COURSE_SECTION SET IsGradeLocked=1, SectionStatus='LOCKED' WHERE SectionID=? AND IsGradeLocked=0")) {
                    p.setInt(1, sectionId); if (p.executeUpdate() != 1) throw new AppException("Sổ điểm đã được khóa trước đó.", HttpStatus.CONFLICT);
                }
                audit(c, actor.getUserId(), "TEACHER", "LOCK_SECTION_GRADES", sectionId, "Khóa sổ điểm " + label);
                try (PreparedStatement p = c.prepareStatement("INSERT INTO NOTIFICATION(UserID,Title,Message,Channel,Status) SELECT DISTINCT ur.UserID,N'Giảng viên đã khóa sổ điểm',?,'IN_APP','UNREAD' FROM USER_ROLE ur JOIN ROLE r ON r.RoleID=ur.RoleID WHERE r.RoleCode = 'ADMIN'")) {
                    p.setString(1, "Lớp " + label + " đã được khóa sổ điểm."); p.executeUpdate();
                }
                c.commit();
            } catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        } catch (SQLException e) { throw failure("khóa sổ điểm", e); }
    }

    public List<AdvisedClass> getAdvisedClasses(String username) {
        int teacherId = requireTeacher(username).getTeacherId();
        String sql = "SELECT c.ClassID,c.ClassName,COALESCE(m.MajorName,N'—') MajorName,COALESCE(h.CohortCode,N'—') CohortCode,c.AcademicYear,(SELECT COUNT(*) FROM STUDENT s WHERE s.ClassID=c.ClassID) StudentCount FROM CLASS c LEFT JOIN MAJOR m ON m.MajorID=c.MajorID LEFT JOIN COHORT h ON h.CohortID=c.CohortID WHERE c.AdvisorTeacherID=? ORDER BY c.ClassName";
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, teacherId); try (ResultSet r=p.executeQuery()) { List<AdvisedClass> out=new ArrayList<>(); while(r.next()) out.add(new AdvisedClass(r.getInt("ClassID"),r.getString("ClassName"),r.getString("MajorName"),r.getString("CohortCode"),r.getString("AcademicYear"),r.getInt("StudentCount"))); return out; }
        } catch(SQLException e) { throw failure("tải lớp cố vấn", e); }
    }

    public List<Advisee> getAdvisees(String username, int classId) {
        int teacherId = requireTeacher(username).getTeacherId();
        String sql = """
            WITH Latest AS (
                SELECT h.StudentID,h.SubjectID,h.Grade10,h.Grade4,h.IsPassed,
                       ROW_NUMBER() OVER(PARTITION BY h.StudentID,h.SubjectID ORDER BY h.AttemptNo DESC,h.SemesterID DESC,h.HistoryID DESC) rn
                FROM STUDENT_COURSE_HISTORY h
            ), Aggregated AS (
                SELECT l.StudentID,
                       SUM(CASE WHEN l.IsPassed=1 THEN su.Credit ELSE 0 END) AS AccumulatedCredits,
                       SUM(CASE WHEN l.Grade10 IS NOT NULL THEN CAST(COALESCE(l.Grade4,CASE WHEN l.Grade10>=8.5 THEN 4.0 WHEN l.Grade10>=7.0 THEN 3.0 WHEN l.Grade10>=5.5 THEN 2.0 WHEN l.Grade10>=4.0 THEN 1.0 ELSE 0.0 END) AS DECIMAL(10,2))*su.Credit ELSE 0 END) / NULLIF(SUM(CASE WHEN l.Grade10 IS NOT NULL THEN su.Credit ELSE 0 END),0) AS Cpa4,
                       SUM(CASE WHEN l.Grade10 IS NOT NULL THEN CAST(l.Grade10 AS DECIMAL(10,2))*su.Credit ELSE 0 END) / NULLIF(SUM(CASE WHEN l.Grade10 IS NOT NULL THEN su.Credit ELSE 0 END),0) AS Cpa10,
                       SUM(CASE WHEN l.Grade10 IS NOT NULL THEN su.Credit ELSE 0 END) AS AttemptedCredits,
                       SUM(CASE WHEN l.IsPassed=0 THEN 1 ELSE 0 END) AS FailedCount
                FROM Latest l JOIN SUBJECT su ON su.SubjectID=l.SubjectID WHERE l.rn=1 GROUP BY l.StudentID
            )
            SELECT s.StudentID,s.StudentCode,s.StudentName,s.DateOfBirth,COALESCE(s.Gender,N'—') Gender,COALESCE(s.Email,N'—') Email,
                   s.AcademicStatus,s.IsTuitionBlocked,COALESCE(a.AccumulatedCredits,0) AccumulatedCredits,a.Cpa10,a.Cpa4,
                   COALESCE(a.FailedCount,0) FailedCount,COALESCE(a.AttemptedCredits,0) AttemptedCredits
            FROM CLASS cl JOIN STUDENT s ON s.ClassID=cl.ClassID LEFT JOIN Aggregated a ON a.StudentID=s.StudentID
            WHERE cl.ClassID=? AND cl.AdvisorTeacherID=? ORDER BY s.StudentCode
            """;
        try(Connection c=dataSource.getConnection(); PreparedStatement p=c.prepareStatement(sql)) {
            p.setInt(1,classId); p.setInt(2,teacherId);
            try(ResultSet r=p.executeQuery()) {
                List<Advisee> out=new ArrayList<>();
                while(r.next()) {
                    BigDecimal cpa4=r.getBigDecimal("Cpa4");
                    out.add(new Advisee(r.getInt("StudentID"),r.getString("StudentCode"),r.getString("StudentName"),r.getDate("DateOfBirth")==null?null:r.getDate("DateOfBirth").toLocalDate(),r.getString("Gender"),r.getString("Email"),r.getString("AcademicStatus"),r.getBoolean("IsTuitionBlocked"),r.getBigDecimal("AccumulatedCredits"),round(r.getBigDecimal("Cpa10")),round(cpa4),StudentAcademicService.classifyCpa(cpa4),r.getInt("FailedCount")));
                }
                if(out.isEmpty() && !ownsClass(teacherId,classId)) throw new AppException("Lớp này không thuộc danh sách cố vấn của bạn.",HttpStatus.FORBIDDEN);
                return out;
            }
        } catch(SQLException e) { throw failure("tải danh sách sinh viên cố vấn",e); }
    }

    public List<GradeHistory> getStudentHistory(String username, int classId, int studentId) {
        int teacherId=requireTeacher(username).getTeacherId();
        if(!ownsStudent(teacherId,classId,studentId)) throw new AppException("Sinh viên không thuộc lớp bạn phụ trách.",HttpStatus.FORBIDDEN);
        return academic.getHistoryByStudentId(studentId);
    }

    public LockedSectionResult getLockedSections(Integer semesterId) {
        int lim = lockedSectionsLimit > 0 ? lockedSectionsLimit : 500;
        /* Phai dong ngoac (A OR B): them AND SemesterID ma khong ngoac se thanh A OR (B AND C).
           COUNT(*) OVER() tinh sau WHERE, truoc TOP -> giu duoc tong that du TOP da cat. */
        String sql="SELECT TOP (?) cs.SectionID,cs.SectionCode,su.SubjectCode,su.SubjectName,t.TeacherName,se.SemesterName+N' '+se.AcademicYear SemesterLabel,COUNT(*) OVER() TotalMatched FROM COURSE_SECTION cs JOIN SUBJECT su ON su.SubjectID=cs.SubjectID LEFT JOIN TEACHER t ON t.TeacherID=cs.TeacherID JOIN SEMESTER se ON se.SemesterID=cs.SemesterID WHERE (cs.IsGradeLocked=1 OR cs.SectionStatus='LOCKED')"+(semesterId!=null?" AND cs.SemesterID=?":"")+" ORDER BY se.AcademicYear DESC,se.SemesterID DESC,cs.SectionCode";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setInt(1,lim);
            if(semesterId!=null) p.setInt(2,semesterId);
            try(ResultSet r=p.executeQuery()){
                List<LockedSection> out=new ArrayList<>();
                int total=0;
                while(r.next()){
                    if(out.isEmpty()) total=r.getInt("TotalMatched");
                    out.add(new LockedSection(r.getInt("SectionID"),r.getString("SectionCode"),r.getString("SubjectCode"),r.getString("SubjectName"),r.getString("TeacherName"),r.getString("SemesterLabel")));
                }
                return new LockedSectionResult(out,total,lim);
            }
        }
        catch(SQLException e){throw failure("tải sổ điểm đã khóa",e);}
    }

    public void unlockGrades(int sectionId, String adminUsername, String reason) {
        if (reason == null || reason.isBlank()) throw new AppException("Cần nhập lý do mở khóa sổ điểm.", HttpStatus.BAD_REQUEST);
        String note = reason.trim();
        if (note.length() > 500) throw new AppException("Lý do mở khóa tối đa 500 ký tự.", HttpStatus.BAD_REQUEST);
        AppUser admin=users.findByUserNameIgnoreCase(adminUsername).orElseThrow(()->new AppException("Không tìm thấy tài khoản quản trị.",HttpStatus.UNAUTHORIZED));
        try(Connection c=dataSource.getConnection()) {
            c.setAutoCommit(false);
            try {
                try(PreparedStatement p=c.prepareStatement("UPDATE COURSE_SECTION SET IsGradeLocked=0, SectionStatus=CASE WHEN SectionStatus='LOCKED' THEN 'COMPLETED' ELSE SectionStatus END WHERE SectionID=? AND (IsGradeLocked=1 OR SectionStatus='LOCKED')")) {
                    p.setInt(1,sectionId); if(p.executeUpdate()!=1) throw new AppException("Không tìm thấy sổ điểm đang khóa.",HttpStatus.NOT_FOUND);
                }
                audit(c,admin.getUserId(),"ADMIN","UNLOCK_SECTION_GRADES",sectionId,note);
                c.commit();
            } catch(SQLException|RuntimeException e){c.rollback();throw e;}
        } catch(SQLException e){throw failure("mở khóa sổ điểm",e);}
    }

    private boolean ownsClass(int teacherId,int classId) throws SQLException {
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement("SELECT 1 FROM CLASS WHERE ClassID=? AND AdvisorTeacherID=?")){p.setInt(1,classId);p.setInt(2,teacherId);try(ResultSet r=p.executeQuery()){return r.next();}}
    }
    private boolean ownsStudent(int teacherId,int classId,int studentId) {
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement("SELECT 1 FROM CLASS cl JOIN STUDENT s ON s.ClassID=cl.ClassID WHERE cl.ClassID=? AND cl.AdvisorTeacherID=? AND s.StudentID=?")){p.setInt(1,classId);p.setInt(2,teacherId);p.setInt(3,studentId);try(ResultSet r=p.executeQuery()){return r.next();}}
        catch(SQLException e){throw failure("kiểm tra quyền xem hồ sơ sinh viên",e);}
    }
    private void audit(Connection c,int userId,String role,String action,int sectionId,String reason)throws SQLException {
        try(PreparedStatement p=c.prepareStatement("INSERT INTO REGISTRATION_AUDIT_LOG(ActorUserID,ActorRole,ActionType,SectionID,ResultStatus,Reason) VALUES(?,?,?,?,'SUCCESS',?)")){p.setInt(1,userId);p.setString(2,role);p.setString(3,action);p.setInt(4,sectionId);p.setString(5,reason);p.executeUpdate();}
    }
    private BigDecimal grade10(BigDecimal process,BigDecimal exam){
        if(process==null)return exam;if(exam==null)return process;
        return process.multiply(new BigDecimal("0.4")).add(exam.multiply(new BigDecimal("0.6"))).setScale(1,RoundingMode.HALF_UP);
    }
    private BigDecimal grade4(BigDecimal g){if(g.compareTo(new BigDecimal("8.5"))>=0)return new BigDecimal("4.00");if(g.compareTo(new BigDecimal("7.0"))>=0)return new BigDecimal("3.00");if(g.compareTo(new BigDecimal("5.5"))>=0)return new BigDecimal("2.00");if(g.compareTo(new BigDecimal("4.0"))>=0)return new BigDecimal("1.00");return BigDecimal.ZERO.setScale(2);}
    private String letter(BigDecimal g){if(g.compareTo(new BigDecimal("8.5"))>=0)return "A";if(g.compareTo(new BigDecimal("7.0"))>=0)return "B";if(g.compareTo(new BigDecimal("5.5"))>=0)return "C";if(g.compareTo(new BigDecimal("4.0"))>=0)return "D";return "F";}
    private BigDecimal round(BigDecimal v){return v==null?null:v.setScale(2,RoundingMode.HALF_UP);}
    private AppException failure(String action,SQLException e){log.error("Lỗi khi {}: {}",action,e.getMessage(),e);return new AppException("Lỗi cơ sở dữ liệu khi "+action+".",HttpStatus.INTERNAL_SERVER_ERROR);}
}
