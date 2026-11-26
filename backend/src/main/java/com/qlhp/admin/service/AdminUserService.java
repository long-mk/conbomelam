package com.qlhp.admin.service;

import com.qlhp.admin.dto.AdminUserDtos.Person;
import com.qlhp.admin.dto.AdminUserDtos.StudentProfile;
import com.qlhp.admin.dto.AdminUserDtos.StudentStatus;
import com.qlhp.admin.dto.AdminUserDtos.TeacherProfile;
import com.qlhp.admin.dto.AdminUserDtos.TeacherCreate;
import com.qlhp.common.AppException;
import com.qlhp.auth.security.Pbkdf2PasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class AdminUserService {
    private final DataSource dataSource;
    private final Pbkdf2PasswordEncoder passwordEncoder;

    public AdminUserService(DataSource dataSource, Pbkdf2PasswordEncoder passwordEncoder) {
        this.dataSource=dataSource; this.passwordEncoder=passwordEncoder;
    }

    public List<Person> students(String keyword) {
        String sql="SELECT s.StudentID,u.UserID,s.StudentCode,s.StudentName,s.Email,CAST(NULL AS nvarchar(30)) Phone,c.ClassName,u.UserName,u.AccountStatus,s.AcademicStatus,s.IsTuitionBlocked,s.DateOfBirth,u.CreatedAt,s.TrainingSystem,s.ClassID,s.Gender,s.Address,CAST(NULL AS nvarchar(150)) FacultyName FROM STUDENT s LEFT JOIN CLASS c ON c.ClassID=s.ClassID LEFT JOIN APP_USER u ON u.StudentID=s.StudentID WHERE (? IS NULL OR s.StudentCode LIKE ? OR s.StudentName LIKE ? OR s.Email LIKE ?) ORDER BY s.StudentCode";
        return query(sql,keyword);
    }
    public List<Person> teachers(String keyword) {
        String sql="SELECT t.TeacherID,u.UserID,t.TeacherCode,t.TeacherName,t.Email,t.Phone,CAST(NULL AS nvarchar(100)) ClassName,u.UserName,u.AccountStatus,CASE WHEN t.IsActive=1 THEN 'ACTIVE' ELSE 'INACTIVE' END AcademicStatus,CAST(0 AS bit) TuitionBlocked,CAST(NULL AS date) DateOfBirth,u.CreatedAt,CAST(NULL AS nvarchar(50)) TrainingSystem,CAST(NULL AS int) ClassID,CAST(NULL AS nvarchar(10)) Gender,CAST(NULL AS nvarchar(300)) Address,f.FacultyName FROM TEACHER t LEFT JOIN FACULTY f ON f.FacultyID=t.FacultyID LEFT JOIN APP_USER u ON u.TeacherID=t.TeacherID WHERE (? IS NULL OR t.TeacherCode LIKE ? OR t.TeacherName LIKE ? OR t.Email LIKE ?) ORDER BY t.TeacherCode";
        return query(sql,keyword);
    }
    public List<com.qlhp.academic.dto.AcademicDtos.Choice> classes(){
        String sql="SELECT ClassID,ClassName FROM CLASS WHERE Status='ACTIVE' ORDER BY ClassName";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql);ResultSet r=p.executeQuery()){List<com.qlhp.academic.dto.AcademicDtos.Choice> out=new ArrayList<>();while(r.next())out.add(new com.qlhp.academic.dto.AcademicDtos.Choice(r.getInt(1),r.getString(2)));return out;}catch(SQLException e){throw new AppException("Không tải được danh sách lớp.",HttpStatus.INTERNAL_SERVER_ERROR);}
    }
    public void createStudent(StudentProfile x){
        String sql="INSERT INTO STUDENT(StudentCode,StudentName,Email,ClassID,TrainingSystem,DateOfBirth,Gender,Address) VALUES(?,?,?,?,?,?,?,?)";
        try(Connection c=dataSource.getConnection()){
            c.setAutoCommit(false);
            boolean done=false;
            try{
            int studentId;            try(PreparedStatement p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){studentFields(p,x);p.executeUpdate();try(ResultSet k=p.getGeneratedKeys()){if(!k.next())throw new SQLException("Missing StudentID");studentId=k.getInt(1);}}
            if(x.dateOfBirth()!=null){String initial=x.dateOfBirth().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));byte[] salt=passwordEncoder.generateSalt();char[] chars=initial.toCharArray();byte[] hash;try{hash=passwordEncoder.derivePasswordHash(chars,salt,Pbkdf2PasswordEncoder.DEFAULT_ITERATIONS);}finally{java.util.Arrays.fill(chars,'\0');}
                try(PreparedStatement u=c.prepareStatement("INSERT INTO APP_USER(UserName,PasswordHash,PasswordSalt,HashIterations,StudentID,AccountStatus) VALUES(?,?,?,?,?,1)",Statement.RETURN_GENERATED_KEYS)){u.setString(1,x.code().trim().toUpperCase(Locale.ROOT));u.setBytes(2,hash);u.setBytes(3,salt);u.setInt(4,Pbkdf2PasswordEncoder.DEFAULT_ITERATIONS);u.setInt(5,studentId);u.executeUpdate();try(ResultSet k=u.getGeneratedKeys()){if(!k.next())throw new SQLException("Missing UserID");try(PreparedStatement role=c.prepareStatement("INSERT INTO USER_ROLE(UserID,RoleID) SELECT ?,RoleID FROM ROLE WHERE RoleCode='STUDENT'")){role.setInt(1,k.getInt(1));if(role.executeUpdate()!=1)throw new AppException("Bảng ROLE chưa được seed vai trò STUDENT - không tạo tài khoản được.",HttpStatus.INTERNAL_SERVER_ERROR);}}}
            }
            c.commit(); done=true;
        }finally{if(!done)try{c.rollback();}catch(SQLException ignored){}}
        }catch(SQLException e){throw new AppException("Không lưu được hồ sơ/tài khoản sinh viên. Mã sinh viên hoặc tên đăng nhập có thể đã tồn tại.",HttpStatus.CONFLICT);}
    }
    public void updateStudent(int studentId,StudentProfile x){
        String sql="UPDATE STUDENT SET StudentCode=?,StudentName=?,Email=?,ClassID=?,TrainingSystem=?,DateOfBirth=?,Gender=?,Address=? WHERE StudentID=?";
        String syncLogin="UPDATE APP_USER SET UserName=?,UpdatedAt=SYSUTCDATETIME() WHERE StudentID=?";
        String code=x.code().trim().toUpperCase(Locale.ROOT);
        try(Connection c=dataSource.getConnection()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement(sql);PreparedStatement u=c.prepareStatement(syncLogin)){
                studentFields(p,x);p.setInt(9,studentId);
                if(p.executeUpdate()!=1){c.rollback();throw new AppException("Không tìm thấy sinh viên.",HttpStatus.NOT_FOUND);}
                // Đồng bộ tên đăng nhập khi mã sinh viên thay đổi, tránh mất tài khoản đăng nhập
                u.setString(1,code);u.setInt(2,studentId);u.executeUpdate();
                c.commit();
            }catch(SQLException|RuntimeException e){try{c.rollback();}catch(SQLException ignored){}throw e;}
        }catch(SQLException e){throw new AppException("Không lưu được hồ sơ sinh viên. Mã sinh viên có thể đã tồn tại.",HttpStatus.CONFLICT);}
    }
    private static void studentFields(PreparedStatement p,StudentProfile x)throws SQLException{p.setString(1,x.code().trim().toUpperCase(Locale.ROOT));p.setString(2,x.fullName().trim());p.setString(3,blankNull(x.email()));if(x.classId()==null)p.setNull(4,Types.INTEGER);else p.setInt(4,x.classId());p.setString(5,x.trainingSystem().trim());if(x.dateOfBirth()==null)p.setNull(6,Types.DATE);else p.setDate(6,java.sql.Date.valueOf(x.dateOfBirth()));p.setString(7,blankNull(x.gender()));p.setString(8,blankNull(x.address()));}
    public void setStudentStatus(int id,StudentStatus x){try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement("UPDATE STUDENT SET AcademicStatus=?,IsTuitionBlocked=? WHERE StudentID=?")){p.setString(1,x.academicStatus());p.setBoolean(2,x.tuitionBlocked());p.setInt(3,id);if(p.executeUpdate()!=1)throw new AppException("Không tìm thấy sinh viên.",HttpStatus.NOT_FOUND);}catch(SQLException e){throw new AppException("Không cập nhật được trạng thái sinh viên.",HttpStatus.INTERNAL_SERVER_ERROR);}}
    public void updateTeacher(int id,TeacherProfile x){try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement("UPDATE TEACHER SET TeacherName=?,Email=?,Phone=? WHERE TeacherID=?")){p.setString(1,x.fullName().trim());p.setString(2,x.email().trim());p.setString(3,blankNull(x.phone()));p.setInt(4,id);if(p.executeUpdate()!=1)throw new AppException("Không tìm thấy giảng viên.",HttpStatus.NOT_FOUND);}catch(SQLException e){throw new AppException("Không cập nhật được hồ sơ giảng viên.",HttpStatus.CONFLICT);}}
    public void createTeacher(TeacherCreate x){
        byte[] salt=passwordEncoder.generateSalt();char[] pass=x.password().toCharArray();byte[] hash;try{hash=passwordEncoder.derivePasswordHash(pass,salt,Pbkdf2PasswordEncoder.DEFAULT_ITERATIONS);}finally{java.util.Arrays.fill(pass,'\0');}
        String teacherSql="INSERT INTO TEACHER(TeacherCode,TeacherName,Email,Phone,IsActive) VALUES(?,?,?,?,1)";
        try(Connection c=dataSource.getConnection()){
            c.setAutoCommit(false);
            boolean done=false;
            try{
            try(PreparedStatement t=c.prepareStatement(teacherSql,Statement.RETURN_GENERATED_KEYS)){
                t.setString(1,x.username().trim());t.setString(2,x.fullName().trim());t.setString(3,x.email().trim());t.setString(4,blankNull(x.phone()));t.executeUpdate();int teacherId;try(ResultSet k=t.getGeneratedKeys()){if(!k.next())throw new SQLException("Missing TeacherID");teacherId=k.getInt(1);}
                try(PreparedStatement u=c.prepareStatement("INSERT INTO APP_USER(UserName,PasswordHash,PasswordSalt,HashIterations,TeacherID,AccountStatus) VALUES(?,?,?,?,?,1)",Statement.RETURN_GENERATED_KEYS)){u.setString(1,x.username().trim());u.setBytes(2,hash);u.setBytes(3,salt);u.setInt(4,Pbkdf2PasswordEncoder.DEFAULT_ITERATIONS);u.setInt(5,teacherId);u.executeUpdate();try(ResultSet k=u.getGeneratedKeys()){if(!k.next())throw new SQLException("Missing UserID");try(PreparedStatement role=c.prepareStatement("INSERT INTO USER_ROLE(UserID,RoleID) SELECT ?,RoleID FROM ROLE WHERE RoleCode='TEACHER'")){role.setInt(1,k.getInt(1));if(role.executeUpdate()!=1)throw new AppException("Bảng ROLE chưa được seed vai trò TEACHER - không tạo tài khoản được.",HttpStatus.INTERNAL_SERVER_ERROR);}}}
            }
            c.commit(); done=true;
        }finally{if(!done)try{c.rollback();}catch(SQLException ignored){}}
        }catch(SQLException e){throw new AppException("Không tạo được giảng viên/tài khoản. Tên đăng nhập hoặc email có thể đã tồn tại.",HttpStatus.CONFLICT);}
    }
    public void deactivateTeacher(int teacherId){
        try(Connection c=dataSource.getConnection()){
            c.setAutoCommit(false);
            boolean done=false;
            try{
                try(PreparedStatement t=c.prepareStatement("UPDATE TEACHER SET IsActive=0 WHERE TeacherID=?");PreparedStatement u=c.prepareStatement("UPDATE APP_USER SET AccountStatus=0,UpdatedAt=SYSUTCDATETIME() WHERE TeacherID=?")){
                    t.setInt(1,teacherId);if(t.executeUpdate()!=1)throw new AppException("Không tìm thấy giảng viên.",HttpStatus.NOT_FOUND);
                    u.setInt(1,teacherId);u.executeUpdate();
                }
                c.commit();done=true;
            }finally{if(!done)try{c.rollback();}catch(SQLException ignored){}}
        }catch(SQLException e){throw new AppException("Không thể ngừng hoạt động giảng viên.",HttpStatus.INTERNAL_SERVER_ERROR);}
    }
    private List<Person> query(String sql,String keyword) {
        String q=keyword==null||keyword.isBlank()?null:"%"+keyword.trim()+"%";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setString(1,q);p.setString(2,q);p.setString(3,q);p.setString(4,q);
            try(ResultSet r=p.executeQuery()) { List<Person> out=new ArrayList<>();while(r.next())out.add(new Person(r.getInt(1),(Integer)r.getObject(2),r.getString(3),r.getString(4),r.getString(5),r.getString(6),r.getString(7),r.getString(8),(Boolean)r.getObject(9),r.getString(10),(Boolean)r.getObject(11),date(r,12),dateTime(r,13),r.getString(14),(Integer)r.getObject(15),r.getString(16),r.getString(17),r.getString(18)));return out; }
        }catch(SQLException e){throw new AppException("Không tải được danh sách người dùng.",HttpStatus.INTERNAL_SERVER_ERROR);}
    }
    public void setStatus(int userId,boolean active) {
        String sql="UPDATE APP_USER SET AccountStatus=?,UpdatedAt=SYSUTCDATETIME() WHERE UserID=? AND (StudentID IS NOT NULL OR TeacherID IS NOT NULL)";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){p.setBoolean(1,active);p.setInt(2,userId);if(p.executeUpdate()!=1)throw new AppException("Không tìm thấy tài khoản sinh viên/giảng viên.",HttpStatus.NOT_FOUND);}catch(SQLException e){throw new AppException("Không cập nhật được trạng thái tài khoản.",HttpStatus.INTERNAL_SERVER_ERROR);}
    }
    public void resetPassword(int userId,String password) {
        if(password==null||password.length()<8||password.length()>128)throw new AppException("Mật khẩu mới phải có từ 8 đến 128 ký tự.",HttpStatus.BAD_REQUEST);
        byte[] salt=passwordEncoder.generateSalt();char[] chars=password.toCharArray();byte[] hash;
        try{hash=passwordEncoder.derivePasswordHash(chars,salt,Pbkdf2PasswordEncoder.DEFAULT_ITERATIONS);}finally{java.util.Arrays.fill(chars,'\0');}
        String sql="UPDATE APP_USER SET PasswordHash=?,PasswordSalt=?,HashIterations=?,UpdatedAt=SYSUTCDATETIME() WHERE UserID=? AND (StudentID IS NOT NULL OR TeacherID IS NOT NULL)";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){p.setBytes(1,hash);p.setBytes(2,salt);p.setInt(3,Pbkdf2PasswordEncoder.DEFAULT_ITERATIONS);p.setInt(4,userId);if(p.executeUpdate()!=1)throw new AppException("Không tìm thấy tài khoản sinh viên/giảng viên.",HttpStatus.NOT_FOUND);}catch(SQLException e){throw new AppException("Không đặt lại được mật khẩu.",HttpStatus.INTERNAL_SERVER_ERROR);}
    }
    public void resetStudentPasswordToBirthDate(int userId){
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement("SELECT s.DateOfBirth FROM APP_USER u JOIN STUDENT s ON s.StudentID=u.StudentID WHERE u.UserID=?")){p.setInt(1,userId);try(ResultSet r=p.executeQuery()){if(!r.next()||r.getDate(1)==null)throw new AppException("Sinh viên chưa có ngày sinh để khôi phục mật khẩu.",HttpStatus.CONFLICT);resetPassword(userId,r.getDate(1).toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));}}catch(SQLException e){throw new AppException("Không khôi phục được mật khẩu ban đầu.",HttpStatus.INTERNAL_SERVER_ERROR);}
    }
    public int provisionMissingStudentAccounts(){
        String sql="SELECT s.StudentID,s.StudentCode,s.DateOfBirth FROM STUDENT s WHERE s.DateOfBirth IS NOT NULL AND NOT EXISTS(SELECT 1 FROM APP_USER u WHERE u.StudentID=s.StudentID)";
        try(Connection c=dataSource.getConnection()){
            c.setAutoCommit(false);boolean done=false;try{List<Object[]> missing=new ArrayList<>();try(PreparedStatement p=c.prepareStatement(sql);ResultSet r=p.executeQuery()){while(r.next())missing.add(new Object[]{r.getInt(1),r.getString(2),r.getDate(3)});}
            int count=0;try(PreparedStatement user=c.prepareStatement("INSERT INTO APP_USER(UserName,PasswordHash,PasswordSalt,HashIterations,StudentID,AccountStatus) VALUES(?,?,?,?,?,1)",Statement.RETURN_GENERATED_KEYS)){
                for(Object[] row:missing){byte[] salt=passwordEncoder.generateSalt();String initial=((java.sql.Date)row[2]).toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));char[] chars=initial.toCharArray();byte[] hash;try{hash=passwordEncoder.derivePasswordHash(chars,salt,Pbkdf2PasswordEncoder.DEFAULT_ITERATIONS);}finally{java.util.Arrays.fill(chars,'\0');}user.setString(1,((String)row[1]).trim().toUpperCase(Locale.ROOT));user.setBytes(2,hash);user.setBytes(3,salt);user.setInt(4,Pbkdf2PasswordEncoder.DEFAULT_ITERATIONS);user.setInt(5,(Integer)row[0]);user.executeUpdate();try(ResultSet keys=user.getGeneratedKeys()){if(!keys.next())throw new SQLException("Missing UserID");try(PreparedStatement role=c.prepareStatement("INSERT INTO USER_ROLE(UserID,RoleID) SELECT ?,RoleID FROM ROLE WHERE RoleCode='STUDENT'")){role.setInt(1,keys.getInt(1));if(role.executeUpdate()!=1)throw new SQLException("Missing STUDENT role");}}count++;}
            }
            c.commit();done=true;return count;
            }finally{if(!done)try{c.rollback();}catch(SQLException ignored){}}
        }catch(SQLException e){throw new AppException("Không cấp được tài khoản cho sinh viên còn thiếu; thao tác đã được hoàn tác.",HttpStatus.CONFLICT);}
    }
    private static LocalDate date(ResultSet r,int col)throws SQLException{Date v=r.getDate(col);return v==null?null:v.toLocalDate();}
    private static LocalDateTime dateTime(ResultSet r,int col)throws SQLException{Timestamp v=r.getTimestamp(col);return v==null?null:v.toLocalDateTime();}
    private static String blankNull(String value){return value==null||value.isBlank()?null:value.trim();}
}
