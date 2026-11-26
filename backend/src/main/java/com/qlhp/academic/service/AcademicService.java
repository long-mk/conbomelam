package com.qlhp.academic.service;

import com.qlhp.academic.dto.AcademicDtos.*;
import com.qlhp.auth.repository.AppUserRepository;
import com.qlhp.common.AppException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.*;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AcademicService {
    private static final Logger log = LoggerFactory.getLogger(AcademicService.class);
    private final DataSource dataSource;
    private final AppUserRepository users;

    public AcademicService(DataSource dataSource, AppUserRepository users) {
        this.dataSource = dataSource;
        this.users = users;
    }

    public List<Semester> getSemesters() {
        String sql = "SELECT SemesterID,AcademicYear,SemesterName,SemesterType,StartDate,EndDate,MinCredits,MaxCredits,Status FROM SEMESTER ORDER BY AcademicYear DESC,SemesterID DESC";
        try (Connection c=dataSource.getConnection(); PreparedStatement p=c.prepareStatement(sql); ResultSet r=p.executeQuery()) {
            List<Semester> out=new ArrayList<>();
            while(r.next()) out.add(new Semester(r.getInt("SemesterID"),r.getString("AcademicYear"),r.getString("SemesterName"),r.getString("SemesterType"),localDate(r,"StartDate"),localDate(r,"EndDate"),r.getInt("MinCredits"),r.getInt("MaxCredits"),r.getString("Status")));
            return out;
        } catch(SQLException e) { throw failure("tải học kỳ",e); }
    }

    public int createSemester(SemesterCreate request) {
        int startYear=Integer.parseInt(request.academicYear().substring(0,4));
        int endYear=Integer.parseInt(request.academicYear().substring(5));
        if(endYear!=startYear+1 || request.endDate().isBefore(request.startDate()) || request.maxCredits()<request.minCredits())
            throw new AppException("Năm học, ngày hoặc giới hạn tín chỉ không hợp lệ.",HttpStatus.BAD_REQUEST);
        String sql="INSERT INTO SEMESTER(AcademicYear,SemesterName,SemesterType,StartDate,EndDate,MinCredits,MaxCredits,Status) VALUES(?,?,?,?,?,?,?,'PLANNED')";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){
            p.setString(1,request.academicYear());p.setString(2,request.semesterName().trim());p.setString(3,request.semesterType());p.setDate(4,Date.valueOf(request.startDate()));p.setDate(5,Date.valueOf(request.endDate()));p.setInt(6,request.minCredits());p.setInt(7,request.maxCredits());
            p.executeUpdate();try(ResultSet keys=p.getGeneratedKeys()){if(keys.next())return keys.getInt(1);throw new SQLException("Không trả về SemesterID.");}
        }catch(SQLException e){throw failure("tạo học kỳ; có thể năm học/loại kỳ đã tồn tại",e);}
    }

    public void changeSemesterStatus(int semesterId,String next) {
        String value=next==null?"":next.toUpperCase(Locale.ROOT);
        if(!Set.of("OPEN","IN_PROGRESS","COMPLETED","ARCHIVED","RESTORE").contains(value)) throw new AppException("Trạng thái học kỳ không hợp lệ.",HttpStatus.BAD_REQUEST);
        String sql=value.equals("RESTORE")
                ? "UPDATE SEMESTER SET Status=CASE WHEN EndDate<CAST(GETDATE() AS DATE) THEN 'COMPLETED' ELSE 'PLANNED' END WHERE SemesterID=? AND Status='ARCHIVED'"
                : value.equals("ARCHIVED")
                ? "UPDATE SEMESTER SET Status='ARCHIVED' WHERE SemesterID=? AND Status IN('PLANNED','COMPLETED')"
                : "UPDATE SEMESTER SET Status=? WHERE SemesterID=? AND ((Status='PLANNED' AND ?='OPEN') OR (Status='OPEN' AND ?='IN_PROGRESS') OR (Status='IN_PROGRESS' AND ?='COMPLETED'))";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            if(value.equals("RESTORE")||value.equals("ARCHIVED"))p.setInt(1,semesterId);else{p.setString(1,value);p.setInt(2,semesterId);p.setString(3,value);p.setString(4,value);p.setString(5,value);}
            if(p.executeUpdate()!=1) throw new AppException("Không tìm thấy học kỳ hoặc không thể chuyển từ trạng thái hiện tại.",HttpStatus.CONFLICT);
        }catch(SQLException e){throw failure("cập nhật trạng thái học kỳ",e);}
    }

    public List<RegistrationPeriod> getPeriods() {
        String sql="SELECT p.PeriodID,p.SemesterID,s.SemesterName+N' ('+s.AcademicYear+N')' SemesterLabel,p.PeriodName,p.PhaseType,p.StartTime,p.EndTime,p.MinCredits,p.MaxCredits,p.Status FROM REGISTRATION_PERIOD p JOIN SEMESTER s ON s.SemesterID=p.SemesterID ORDER BY p.StartTime DESC,p.PeriodID DESC";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql);ResultSet r=p.executeQuery()){
            List<RegistrationPeriod> out=new ArrayList<>();while(r.next())out.add(new RegistrationPeriod(r.getInt("PeriodID"),r.getInt("SemesterID"),r.getString("SemesterLabel"),r.getString("PeriodName"),r.getString("PhaseType"),utc(r.getTimestamp("StartTime")),utc(r.getTimestamp("EndTime")),r.getInt("MinCredits"),r.getInt("MaxCredits"),r.getString("Status")));return out;
        }catch(SQLException e){throw failure("tải đợt đăng ký",e);}
    }

    public int createPeriod(PeriodCreate request,String username) {
        if(!request.endTime().isAfter(request.startTime()) || request.maxCredits()<request.minCredits()) throw new AppException("Thời gian kết thúc phải sau thời gian bắt đầu và giới hạn tín chỉ phải hợp lệ.",HttpStatus.BAD_REQUEST);
        int actor=users.findByUserNameIgnoreCase(username).map(u->u.getUserId()).orElseThrow(()->new AppException("Không tìm thấy tài khoản thao tác.",HttpStatus.UNAUTHORIZED));
        String sql="INSERT INTO REGISTRATION_PERIOD(SemesterID,PeriodName,PhaseType,StartTime,EndTime,MinCredits,MaxCredits,Status,CreatedBy) SELECT ?,?,?,?,?,?,?, 'PLANNED',? WHERE EXISTS(SELECT 1 FROM SEMESTER WHERE SemesterID=? AND Status IN('PLANNED','OPEN','IN_PROGRESS'))";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){
            p.setInt(1,request.semesterId());p.setString(2,request.periodName().trim());p.setString(3,request.phaseType());p.setTimestamp(4,Timestamp.from(request.startTime().toInstant()));p.setTimestamp(5,Timestamp.from(request.endTime().toInstant()));p.setInt(6,request.minCredits());p.setInt(7,request.maxCredits());p.setInt(8,actor);p.setInt(9,request.semesterId());
            if(p.executeUpdate()!=1)throw new AppException("Không tìm thấy học kỳ đang khả dụng.",HttpStatus.CONFLICT);try(ResultSet keys=p.getGeneratedKeys()){if(keys.next())return keys.getInt(1);throw new SQLException("Không trả về PeriodID.");}
        }catch(SQLException e){throw failure("tạo đợt đăng ký",e);}
    }

    public void changePeriodStatus(int periodId,String next) {
        String value=next==null?"":next.toUpperCase(Locale.ROOT);
        if(!Set.of("OPEN","CLOSED").contains(value))throw new AppException("Chỉ có thể mở hoặc đóng đợt đăng ký.",HttpStatus.BAD_REQUEST);
        String sql="UPDATE REGISTRATION_PERIOD SET Status=? WHERE PeriodID=? AND ((?='OPEN' AND Status IN('PLANNED','CLOSED')) OR (?='CLOSED' AND Status='OPEN'))";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){p.setString(1,value);p.setInt(2,periodId);p.setString(3,value);p.setString(4,value);if(p.executeUpdate()!=1)throw new AppException("Không tìm thấy đợt hoặc không thể chuyển trạng thái.",HttpStatus.CONFLICT);}catch(SQLException e){throw failure("đổi trạng thái đợt đăng ký",e);}
    }

    public List<Choice> getSubjects() { return choices("SELECT SubjectID,SubjectCode+N' — '+SubjectName FROM SUBJECT WHERE IsActive=1 ORDER BY SubjectCode"); }
    public List<Choice> getTeachers() { return choices("SELECT TeacherID,TeacherCode+N' — '+TeacherName FROM TEACHER WHERE IsActive=1 ORDER BY TeacherCode"); }
    public List<Choice> getRooms() { return choices("SELECT RoomID,RoomCode+N' — '+COALESCE(Building,N'')+N' ('+CONVERT(nvarchar(10),Capacity)+N' chỗ)' FROM ROOM WHERE IsActive=1 ORDER BY RoomCode"); }
    public List<Choice> getMajors() { return choices("SELECT MajorID,MajorCode+N' — '+MajorName FROM MAJOR WHERE IsActive=1 ORDER BY MajorCode"); }

    public List<CourseSection> getSections(Integer semesterId,String status,String keyword) {
        String sql="SELECT cs.SectionID,cs.SectionCode,cs.SemesterID,se.SemesterName+N' ('+se.AcademicYear+N')' SemesterLabel,su.SubjectCode,su.SubjectName,COALESCE(t.TeacherName,N'Chưa phân công') TeacherName,cs.CurrentStudents,cs.MinStudents,cs.MaxStudents,cs.SectionStatus,(SELECT COUNT(*) FROM CLASS_SCHEDULE x WHERE x.SectionID=cs.SectionID) ScheduleCount FROM COURSE_SECTION cs JOIN SEMESTER se ON se.SemesterID=cs.SemesterID JOIN SUBJECT su ON su.SubjectID=cs.SubjectID LEFT JOIN TEACHER t ON t.TeacherID=cs.TeacherID WHERE (? IS NULL OR cs.SemesterID=?) AND (? IS NULL OR cs.SectionStatus=?) AND (? IS NULL OR cs.SectionCode LIKE ? OR su.SubjectCode LIKE ? OR su.SubjectName LIKE ?) ORDER BY se.AcademicYear DESC,cs.SectionCode";
        String q=keyword==null||keyword.isBlank()?null:"%"+keyword.trim()+"%";String st=status==null||status.isBlank()||"ALL".equalsIgnoreCase(status)?null:status.toUpperCase(Locale.ROOT);
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){if(semesterId==null){p.setNull(1,Types.INTEGER);p.setNull(2,Types.INTEGER);}else{p.setInt(1,semesterId);p.setInt(2,semesterId);}p.setString(3,st);p.setString(4,st);for(int i=5;i<=8;i++)p.setString(i,q);try(ResultSet r=p.executeQuery()){List<CourseSection> out=new ArrayList<>();while(r.next())out.add(new CourseSection(r.getInt("SectionID"),r.getString("SectionCode"),r.getInt("SemesterID"),r.getString("SemesterLabel"),r.getString("SubjectCode"),r.getString("SubjectName"),r.getString("TeacherName"),r.getInt("CurrentStudents"),r.getInt("MinStudents"),r.getInt("MaxStudents"),r.getString("SectionStatus"),r.getInt("ScheduleCount")));return out;}}catch(SQLException e){throw failure("tải lớp học phần",e);}
    }

    public int createSection(SectionCreate request) {
        ScheduleCreate s=request.schedule();
        if(request.minStudents()>request.maxStudents()||(s!=null&&(s.endPeriod()<s.startPeriod()||s.endWeek()<s.startWeek())))throw new AppException("Sĩ số hoặc lịch học không hợp lệ.",HttpStatus.BAD_REQUEST);
        String conflict="SELECT TOP 1 1 FROM COURSE_SECTION old JOIN CLASS_SCHEDULE x ON x.SectionID=old.SectionID WHERE old.SemesterID=? AND x.DayOfWeek=? AND x.StartPeriod<=? AND ?<=x.EndPeriod AND x.StartWeek<=? AND ?<=x.EndWeek AND (x.WeekPattern='ALL' OR ?='ALL' OR x.WeekPattern=?) AND ((? IS NOT NULL AND x.RoomID=?) OR (? IS NOT NULL AND old.TeacherID=?))";
        String insert="INSERT INTO COURSE_SECTION(SectionCode,SubjectID,SemesterID,TeacherID,MinStudents,MaxStudents,RestrictedMajorID,SectionStatus) SELECT ?,?,?,?,?,?,?,'DRAFT' WHERE EXISTS(SELECT 1 FROM SEMESTER WHERE SemesterID=? AND Status IN('PLANNED','OPEN','IN_PROGRESS'))";
        Connection c=null;
        try{
            c=dataSource.getConnection();
            c.setAutoCommit(false);
            if(s!=null) try(PreparedStatement p=c.prepareStatement(conflict)){
                p.setInt(1,request.semesterId());p.setInt(2,s.dayOfWeek());p.setInt(3,s.endPeriod());p.setInt(4,s.startPeriod());p.setInt(5,s.endWeek());p.setInt(6,s.startWeek());p.setString(7,s.weekPattern());p.setString(8,s.weekPattern());if(s.roomId()==null)p.setNull(9,Types.INTEGER);else p.setInt(9,s.roomId());if(s.roomId()==null)p.setNull(10,Types.INTEGER);else p.setInt(10,s.roomId());if(request.teacherId()==null)p.setNull(11,Types.INTEGER);else p.setInt(11,request.teacherId());if(request.teacherId()==null)p.setNull(12,Types.INTEGER);else p.setInt(12,request.teacherId());
                try(ResultSet r=p.executeQuery()){if(r.next())throw new AppException("Lịch bị trùng với phòng hoặc giảng viên trong cùng học kỳ.",HttpStatus.CONFLICT);}
            }
            int id;
            try(PreparedStatement p=c.prepareStatement(insert,Statement.RETURN_GENERATED_KEYS)){p.setString(1,request.sectionCode().trim());p.setInt(2,request.subjectId());p.setInt(3,request.semesterId());if(request.teacherId()==null)p.setNull(4,Types.INTEGER);else p.setInt(4,request.teacherId());p.setInt(5,request.minStudents());p.setInt(6,request.maxStudents());if(request.restrictedMajorId()==null)p.setNull(7,Types.INTEGER);else p.setInt(7,request.restrictedMajorId());p.setInt(8,request.semesterId());if(p.executeUpdate()!=1)throw new AppException("Không thể tạo lớp cho học kỳ đã kết thúc hoặc không tồn tại.",HttpStatus.CONFLICT);try(ResultSet r=p.getGeneratedKeys()){if(!r.next())throw new SQLException("Không trả về SectionID.");id=r.getInt(1);}}
            if(s!=null)try(PreparedStatement p=c.prepareStatement("INSERT INTO CLASS_SCHEDULE(SectionID,RoomID,DayOfWeek,StartPeriod,EndPeriod,StartWeek,EndWeek,WeekPattern) VALUES(?,?,?,?,?,?,?,?)")){p.setInt(1,id);if(s.roomId()==null)p.setNull(2,Types.INTEGER);else p.setInt(2,s.roomId());p.setInt(3,s.dayOfWeek());p.setInt(4,s.startPeriod());p.setInt(5,s.endPeriod());p.setInt(6,s.startWeek());p.setInt(7,s.endWeek());p.setString(8,s.weekPattern());p.executeUpdate();}
            c.commit();return id;
        }catch(AppException e){rollback(c);throw e;}catch(SQLException e){rollback(c);throw failure("tạo lớp học phần và lịch học",e);}finally{resetAutoCommit(c);if(c!=null)try{c.close();}catch(SQLException ignored){}}
    }

    public void openSection(int sectionId) {
        String sql="UPDATE cs SET SectionStatus='OPEN' FROM COURSE_SECTION cs JOIN SEMESTER sem ON sem.SemesterID=cs.SemesterID AND sem.Status IN('OPEN','IN_PROGRESS') WHERE cs.SectionID=? AND cs.SectionStatus IN('DRAFT','LOCKED') AND EXISTS(SELECT 1 FROM CLASS_SCHEDULE x WHERE x.SectionID=cs.SectionID) AND NOT EXISTS(SELECT 1 FROM CLASS_SCHEDULE x JOIN ROOM r ON r.RoomID=x.RoomID WHERE x.SectionID=cs.SectionID AND r.Capacity<cs.MaxStudents)";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){p.setInt(1,sectionId);if(p.executeUpdate()!=1)throw new AppException("Chỉ mở được lớp nháp/đã khóa có lịch và phòng đủ sức chứa.",HttpStatus.CONFLICT);}catch(SQLException e){throw failure("mở lớp học phần",e);}
    }

    public List<SectionSchedule> getSchedules(int sectionId){String sql="SELECT sc.ScheduleID,sc.SectionID,sc.DayOfWeek,sc.StartPeriod,sc.EndPeriod,sc.StartWeek,sc.EndWeek,sc.WeekPattern,sc.RoomID,r.RoomCode FROM CLASS_SCHEDULE sc LEFT JOIN ROOM r ON r.RoomID=sc.RoomID WHERE sc.SectionID=? ORDER BY sc.DayOfWeek,sc.StartPeriod";try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){p.setInt(1,sectionId);try(ResultSet r=p.executeQuery()){List<SectionSchedule> out=new ArrayList<>();while(r.next())out.add(new SectionSchedule(r.getInt(1),r.getInt(2),r.getInt(3),r.getInt(4),r.getInt(5),r.getInt(6),r.getInt(7),r.getString(8),(Integer)r.getObject(9),r.getString(10)));return out;}}catch(SQLException e){throw failure("tải lịch lớp học phần",e);}}

    public void addSchedule(int sectionId,ScheduleCreate s){if(s.endPeriod()<s.startPeriod()||s.endWeek()<s.startWeek())throw new AppException("Tiết/tuần kết thúc không hợp lệ.",HttpStatus.BAD_REQUEST);String conflict="SELECT TOP 1 1 FROM COURSE_SECTION target JOIN COURSE_SECTION old ON old.SemesterID=target.SemesterID JOIN CLASS_SCHEDULE sc ON sc.SectionID=old.SectionID WHERE target.SectionID=? AND sc.DayOfWeek=? AND sc.StartPeriod<=? AND ?<=sc.EndPeriod AND sc.StartWeek<=? AND ?<=sc.EndWeek AND (sc.WeekPattern='ALL' OR ?='ALL' OR sc.WeekPattern=?) AND ((? IS NOT NULL AND sc.RoomID=?) OR (target.TeacherID IS NOT NULL AND old.TeacherID=target.TeacherID))";
        try(Connection c=dataSource.getConnection()){
            try(PreparedStatement p=c.prepareStatement("SELECT SectionStatus FROM COURSE_SECTION WHERE SectionID=?")){p.setInt(1,sectionId);try(ResultSet r=p.executeQuery()){if(!r.next())throw new AppException("Không tìm thấy lớp.",HttpStatus.NOT_FOUND);if(!"DRAFT".equals(r.getString(1)))throw new AppException("Chỉ thêm lịch khi lớp còn ở trạng thái DRAFT.",HttpStatus.CONFLICT);}}
            try(PreparedStatement p=c.prepareStatement(conflict)){p.setInt(1,sectionId);p.setInt(2,s.dayOfWeek());p.setInt(3,s.endPeriod());p.setInt(4,s.startPeriod());p.setInt(5,s.endWeek());p.setInt(6,s.startWeek());p.setString(7,s.weekPattern());p.setString(8,s.weekPattern());nullableInt(p,9,s.roomId());nullableInt(p,10,s.roomId());try(ResultSet r=p.executeQuery()){if(r.next())throw new AppException("Trùng lịch phòng học hoặc giảng viên.",HttpStatus.CONFLICT);}}
            try(PreparedStatement p=c.prepareStatement("INSERT INTO CLASS_SCHEDULE(SectionID,RoomID,DayOfWeek,StartPeriod,EndPeriod,StartWeek,EndWeek,WeekPattern) SELECT ?,RoomID,?,?,?,?,?,? FROM ROOM WHERE RoomID=? UNION ALL SELECT ?,NULL,?,?,?,?,?,? WHERE ? IS NULL")){p.setInt(1,sectionId);p.setInt(2,s.dayOfWeek());p.setInt(3,s.startPeriod());p.setInt(4,s.endPeriod());p.setInt(5,s.startWeek());p.setInt(6,s.endWeek());p.setString(7,s.weekPattern());nullableInt(p,8,s.roomId());p.setInt(9,sectionId);p.setInt(10,s.dayOfWeek());p.setInt(11,s.startPeriod());p.setInt(12,s.endPeriod());p.setInt(13,s.startWeek());p.setInt(14,s.endWeek());p.setString(15,s.weekPattern());nullableInt(p,16,s.roomId());if(p.executeUpdate()!=1)throw new AppException("Mã phòng không tồn tại hoặc không hoạt động.",HttpStatus.BAD_REQUEST);}
        }catch(SQLException e){throw failure("thêm lịch lớp học phần",e);}}

    public void removeSchedule(int sectionId,int scheduleId){String sql="DELETE sc FROM CLASS_SCHEDULE sc JOIN COURSE_SECTION cs ON cs.SectionID=sc.SectionID WHERE sc.ScheduleID=? AND sc.SectionID=? AND cs.SectionStatus='DRAFT'";try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){p.setInt(1,scheduleId);p.setInt(2,sectionId);if(p.executeUpdate()!=1)throw new AppException("Chỉ xóa lịch của lớp DRAFT.",HttpStatus.CONFLICT);}catch(SQLException e){throw failure("xóa lịch lớp học phần",e);}}

    public void lockSection(int sectionId){try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement("UPDATE COURSE_SECTION SET SectionStatus='LOCKED' WHERE SectionID=? AND SectionStatus='OPEN'")){p.setInt(1,sectionId);if(p.executeUpdate()!=1)throw new AppException("Chỉ khóa được lớp đang mở.",HttpStatus.CONFLICT);}catch(SQLException e){throw failure("khóa lớp học phần",e);}}

    public int cancelSection(int sectionId,String reason,String username){if(reason==null||reason.isBlank())throw new AppException("Cần nhập lý do hủy lớp.",HttpStatus.BAD_REQUEST);reason=clip(reason.trim(),500);int actor=users.findByUserNameIgnoreCase(username).map(u->u.getUserId()).orElseThrow(()->new AppException("Không tìm thấy tài khoản thao tác.",HttpStatus.UNAUTHORIZED));Connection c=null;try{c=dataSource.getConnection();c.setAutoCommit(false);String code;try(PreparedStatement p=c.prepareStatement("SELECT SectionCode FROM COURSE_SECTION WHERE SectionID=? AND SectionStatus<>'CANCELLED'")){p.setInt(1,sectionId);try(ResultSet r=p.executeQuery()){if(!r.next())throw new AppException("Không tìm thấy lớp hoặc lớp đã hủy.",HttpStatus.CONFLICT);code=r.getString(1);}}try(PreparedStatement p=c.prepareStatement("SELECT COUNT(*) FROM ENROLLMENT e JOIN STUDENT_TUITION t ON t.StudentID=e.StudentID AND t.SemesterID=e.SemesterID WHERE e.SectionID=? AND e.IsCurrent=1 AND t.LockedAt IS NOT NULL")){p.setInt(1,sectionId);try(ResultSet r=p.executeQuery()){if(r.next()&&r.getInt(1)>0)throw new AppException("Học phí của lớp đã bị chốt sổ kế toán; không thể hủy lớp.",HttpStatus.CONFLICT);}}try(PreparedStatement p=c.prepareStatement("SELECT COUNT(*) FROM ENROLLMENT e JOIN STUDENT_TUITION t ON t.StudentID=e.StudentID AND t.SemesterID=e.SemesterID WHERE e.SectionID=? AND e.IsCurrent=1 AND t.PaidAmount>0")){p.setInt(1,sectionId);try(ResultSet r=p.executeQuery()){if(r.next()&&r.getInt(1)>0)throw new AppException("Lớp có sinh viên đã nộp học phí; không thể hủy. Vui lòng để phòng Tài chính xử lý hoàn/điều chỉnh học phí trước khi hủy lớp.",HttpStatus.FORBIDDEN);}}try(PreparedStatement p=c.prepareStatement("UPDATE COURSE_SECTION SET SectionStatus='CANCELLED',CurrentStudents=0 WHERE SectionID=?")){p.setInt(1,sectionId);p.executeUpdate();}int cancelled;try(PreparedStatement p=c.prepareStatement("UPDATE ENROLLMENT SET EnrollmentStatus='CANCELLED',IsCurrent=0,CancelledAt=SYSUTCDATETIME(),CancelledBy=?,CancelReason=? WHERE SectionID=? AND IsCurrent=1")){p.setInt(1,actor);p.setString(2,reason.trim());p.setInt(3,sectionId);cancelled=p.executeUpdate();}try(PreparedStatement p=c.prepareStatement("UPDATE TUITION_CHARGE SET ChargeStatus='REVERSED' WHERE EnrollmentID IN (SELECT EnrollmentID FROM ENROLLMENT WHERE SectionID=?)")){p.setInt(1,sectionId);p.executeUpdate();}String refresh="UPDATE t SET TotalCredits=x.Credits,GrossAmount=x.Gross,NetAmount=x.Gross,TuitionStatus=CASE WHEN t.PaidAmount=0 THEN 'UNPAID' WHEN t.PaidAmount>=x.Gross THEN 'PAID' ELSE 'PARTIAL' END,CalculatedAt=SYSUTCDATETIME() FROM STUDENT_TUITION t CROSS APPLY (SELECT COALESCE((SELECT SUM(tc2.Credits) FROM TUITION_CHARGE tc2 WHERE tc2.TuitionID=t.TuitionID AND tc2.ChargeStatus='ACTIVE'),0) AS Credits,COALESCE((SELECT SUM(tc2.Amount) FROM TUITION_CHARGE tc2 WHERE tc2.TuitionID=t.TuitionID AND tc2.ChargeStatus='ACTIVE'),0) AS Gross) x WHERE t.TuitionID IN(SELECT DISTINCT tc.TuitionID FROM TUITION_CHARGE tc JOIN ENROLLMENT e ON e.EnrollmentID=tc.EnrollmentID WHERE e.SectionID=?)";try(PreparedStatement p=c.prepareStatement(refresh)){p.setInt(1,sectionId);p.executeUpdate();}String notif="INSERT INTO NOTIFICATION(UserID,Title,Message,Channel,Status) SELECT u.UserID,N'Lớp học phần đã bị hủy',CONCAT(N'Lớp học phần ',cs.SectionCode,N' (',su.SubjectName,N') đã bị hủy do: ',?,N'. Học phí phát sinh của lớp đã được điều chỉnh. Vui lòng đăng ký lớp khác nếu cần.'),'IN_APP','UNREAD' FROM ENROLLMENT e JOIN COURSE_SECTION cs ON cs.SectionID=e.SectionID JOIN SUBJECT su ON su.SubjectID=cs.SubjectID JOIN APP_USER u ON u.StudentID=e.StudentID WHERE e.SectionID=? AND e.EnrollmentStatus='CANCELLED' AND e.CancelledBy=?";try(PreparedStatement p=c.prepareStatement(notif)){p.setString(1,reason.trim());p.setInt(2,sectionId);p.setInt(3,actor);p.executeUpdate();}try(PreparedStatement p=c.prepareStatement("INSERT INTO REGISTRATION_AUDIT_LOG(ActorUserID,ActorRole,ActionType,SectionID,ResultStatus,Reason) VALUES(?,'ADMIN','CANCEL_SECTION',?,'SUCCESS',?)")){p.setInt(1,actor);p.setInt(2,sectionId);p.setString(3,clip("Hủy lớp "+code+": "+reason.trim(),500));p.executeUpdate();}c.commit();return cancelled;}catch(AppException e){rollback(c);throw e;}catch(SQLException e){rollback(c);throw failure("hủy lớp học phần",e);}finally{resetAutoCommit(c);if(c!=null)try{c.close();}catch(SQLException ignored){}}}

    public List<TuitionRate> getTuitionRates(){
        String sql="SELECT r.RateID,r.AcademicYear,r.TrainingSystem,r.CohortID,r.FacultyID,r.PricePerCredit,r.RetakeMultiplier,r.EffectiveFrom,r.EffectiveTo,r.IsActive,hc.CohortCode,fa.FacultyName FROM TUITION_RATE r LEFT JOIN dbo.COHORT hc ON hc.CohortID=r.CohortID LEFT JOIN dbo.FACULTY fa ON fa.FacultyID=r.FacultyID ORDER BY r.AcademicYear DESC,r.EffectiveFrom DESC";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql);ResultSet r=p.executeQuery()){List<TuitionRate> out=new ArrayList<>();while(r.next())out.add(new TuitionRate(r.getInt("RateID"),r.getString("AcademicYear"),r.getString("TrainingSystem"),(Integer)r.getObject("CohortID"),(Integer)r.getObject("FacultyID"),r.getBigDecimal("PricePerCredit"),r.getBigDecimal("RetakeMultiplier"),localDate(r,"EffectiveFrom"),localDate(r,"EffectiveTo"),r.getBoolean("IsActive"),r.getString("CohortCode"),r.getString("FacultyName")));return out;}catch(SQLException e){throw failure("tải biểu giá tín chỉ",e);}
    }

    public void createTuitionRate(TuitionRateCreate r){
        int y1=Integer.parseInt(r.academicYear().substring(0,4)),y2=Integer.parseInt(r.academicYear().substring(5));if(y2!=y1+1||r.effectiveTo()!=null&&r.effectiveTo().isBefore(r.effectiveFrom()))throw new AppException("Năm học hoặc thời hạn biểu giá không hợp lệ.",HttpStatus.BAD_REQUEST);
        String sql="INSERT INTO TUITION_RATE(AcademicYear,TrainingSystem,CohortID,FacultyID,PricePerCredit,RetakeMultiplier,EffectiveFrom,EffectiveTo,IsActive) VALUES(?,?,?,?,?,?,?,?,1)";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){p.setString(1,r.academicYear());p.setString(2,r.trainingSystem().trim());nullableInt(p,3,r.cohortId());nullableInt(p,4,r.facultyId());p.setBigDecimal(5,r.pricePerCredit());p.setBigDecimal(6,r.retakeMultiplier());p.setDate(7,Date.valueOf(r.effectiveFrom()));if(r.effectiveTo()==null)p.setNull(8,Types.DATE);else p.setDate(8,Date.valueOf(r.effectiveTo()));p.executeUpdate();}catch(SQLException e){throw failure("tạo biểu giá tín chỉ",e);}
    }

    private List<Choice> choices(String sql){try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql);ResultSet r=p.executeQuery()){List<Choice> out=new ArrayList<>();while(r.next())out.add(new Choice(r.getInt(1),r.getString(2)));return out;}catch(SQLException e){throw failure("tải danh mục đào tạo",e);}}
    private static java.time.LocalDate localDate(ResultSet r,String col)throws SQLException{Date d=r.getDate(col);return d==null?null:d.toLocalDate();}
    private static OffsetDateTime utc(Timestamp timestamp){return timestamp==null?null:timestamp.toInstant().atOffset(ZoneOffset.UTC);}
    private static void nullableInt(PreparedStatement p,int i,Integer value)throws SQLException{if(value==null)p.setNull(i,Types.INTEGER);else p.setInt(i,value);}
    /** Cắt chuỗi theo số ký tự tối đa của cột NVARCHAR để INSERT không báo "String or binary data would be truncated" (làm rollback cả giao dịch). */
    private static String clip(String value,int maxChars){return value==null?null:value.length()<=maxChars?value:value.substring(0,maxChars);}
    private static void rollback(Connection c){if(c!=null)try{c.rollback();}catch(SQLException ignored){}}
    private static void resetAutoCommit(Connection c){if(c!=null)try{c.setAutoCommit(true);}catch(SQLException ignored){}}
    private AppException failure(String action,SQLException e){log.error("Lỗi khi {}: {}",action,e.getMessage(),e);return new AppException("Không thể "+action+".",HttpStatus.INTERNAL_SERVER_ERROR);}
}
