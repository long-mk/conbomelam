package com.qlhp.student.service;

import com.qlhp.auth.model.AppUser;
import com.qlhp.auth.repository.AppUserRepository;
import com.qlhp.common.AppException;
import com.qlhp.teacher.dto.TeacherDtos.AcademicSummary;
import com.qlhp.teacher.dto.TeacherDtos.GradeHistory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@Service
public class StudentAcademicService {
    private final DataSource dataSource;
    private final AppUserRepository users;
    public StudentAcademicService(DataSource dataSource, AppUserRepository users) { this.dataSource=dataSource; this.users=users; }

    private Integer studentId(String username) {
        AppUser user=users.findByUserNameIgnoreCase(username).orElseThrow(()->new AppException("Không tìm thấy tài khoản sinh viên.",HttpStatus.UNAUTHORIZED));
        if(user.getStudentId()==null) throw new AppException("Tài khoản chưa liên kết hồ sơ sinh viên.",HttpStatus.FORBIDDEN);
        return user.getStudentId();
    }

    public AcademicSummary getSummary(String username) {
        String sql="""
            WITH Latest AS (
                SELECT h.*, ROW_NUMBER() OVER(PARTITION BY h.StudentID,h.SubjectID ORDER BY h.AttemptNo DESC,h.SemesterID DESC,h.HistoryID DESC) rn
                FROM STUDENT_COURSE_HISTORY h WHERE h.StudentID=?
            ), Scores AS (
                SELECT l.IsPassed,su.Credit,
                       l.Grade10 AS Grade10,
                       COALESCE(l.Grade4,CASE WHEN l.Grade10>=8.5 THEN 4.0 WHEN l.Grade10>=7.0 THEN 3.0 WHEN l.Grade10>=5.5 THEN 2.0 WHEN l.Grade10>=4.0 THEN 1.0 ELSE 0.0 END) AS Grade4
                FROM Latest l JOIN SUBJECT su ON su.SubjectID=l.SubjectID WHERE l.rn=1
            )
            SELECT COALESCE(SUM(CASE WHEN IsPassed=1 THEN Credit ELSE 0 END),0) AccumulatedCredits,
                   CAST(ROUND(SUM(CASE WHEN Grade10 IS NOT NULL THEN Grade10*Credit ELSE 0 END)/NULLIF(SUM(CASE WHEN Grade10 IS NOT NULL THEN Credit ELSE 0 END),0),2) AS DECIMAL(5,2)) Cpa10,
                   CAST(ROUND(SUM(CASE WHEN Grade10 IS NOT NULL THEN Grade4*Credit ELSE 0 END)/NULLIF(SUM(CASE WHEN Grade10 IS NOT NULL THEN Credit ELSE 0 END),0),2) AS DECIMAL(5,2)) Cpa4,
                   COALESCE(SUM(CASE WHEN IsPassed=0 THEN 1 ELSE 0 END),0) FailedCount
            FROM Scores
            """;
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setInt(1,studentId(username));try(ResultSet r=p.executeQuery()){r.next();BigDecimal cpa4=r.getBigDecimal("Cpa4");return new AcademicSummary(r.getBigDecimal("AccumulatedCredits"),r.getBigDecimal("Cpa10"),cpa4,classifyCpa(cpa4),r.getInt("FailedCount"));}
        }catch(SQLException e){throw new AppException("Lỗi cơ sở dữ liệu khi tải kết quả học tập.",HttpStatus.INTERNAL_SERVER_ERROR);}
    }

    public List<GradeHistory> getHistory(String username) {
        return getHistoryByStudentId(studentId(username));
    }

    /** Một bản duy nhất cho toàn hệ thống: SV xem của mình, GV cố vấn xem của SV trong lớp mình phụ trách. */
    public List<GradeHistory> getHistoryByStudentId(int studentId) {
        String sql="SELECT su.SubjectCode,su.SubjectName,su.Credit,se.SemesterName+N' '+se.AcademicYear SemesterLabel,h.AttemptNo,h.ProcessGrade,h.ExamGrade,h.Grade10,h.Grade4,h.LetterGrade,h.IsPassed FROM STUDENT_COURSE_HISTORY h JOIN SUBJECT su ON su.SubjectID=h.SubjectID JOIN SEMESTER se ON se.SemesterID=h.SemesterID WHERE h.StudentID=? ORDER BY se.AcademicYear DESC,se.SemesterID DESC,su.SubjectCode,h.AttemptNo";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setInt(1,studentId);try(ResultSet r=p.executeQuery()){List<GradeHistory> out=new ArrayList<>();while(r.next())out.add(new GradeHistory(r.getString("SubjectCode"),r.getString("SubjectName"),r.getBigDecimal("Credit"),r.getString("SemesterLabel"),r.getInt("AttemptNo"),r.getBigDecimal("ProcessGrade"),r.getBigDecimal("ExamGrade"),r.getBigDecimal("Grade10"),r.getBigDecimal("Grade4"),r.getString("LetterGrade"),r.getBoolean("IsPassed")));return out;}
        }catch(SQLException e){throw new AppException("Lỗi cơ sở dữ liệu khi tải lịch sử học tập.",HttpStatus.INTERNAL_SERVER_ERROR);}
    }
    public static String classifyCpa(BigDecimal cpa){if(cpa==null)return "Chưa có";if(cpa.compareTo(new BigDecimal("3.6"))>=0)return "Xuất sắc";if(cpa.compareTo(new BigDecimal("3.2"))>=0)return "Giỏi";if(cpa.compareTo(new BigDecimal("2.5"))>=0)return "Khá";if(cpa.compareTo(new BigDecimal("2.0"))>=0)return "Trung bình";if(cpa.compareTo(BigDecimal.ONE)>=0)return "Yếu";return "Kém";}
}
