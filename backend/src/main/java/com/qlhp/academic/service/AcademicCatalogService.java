package com.qlhp.academic.service;

import com.qlhp.academic.dto.AcademicDtos.*;
import com.qlhp.common.AppException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

@Service
public class AcademicCatalogService {
    private final DataSource dataSource;
    public AcademicCatalogService(DataSource dataSource){this.dataSource=dataSource;}

    public List<Map<String,Object>> list(String entity){
        String sql=switch(entity){
            case "faculties"->"SELECT FacultyID id,FacultyCode code,FacultyName name,Email email,Phone phone,CASE WHEN IsActive=1 THEN N'Đang dùng' ELSE N'Ngừng' END status,IsActive active FROM FACULTY ORDER BY FacultyCode";
            case "majors"->"SELECT m.MajorID id,m.MajorCode code,m.MajorName name,f.FacultyName faculty,m.TotalCredits totalCredits,CASE WHEN m.IsActive=1 THEN N'Đang dùng' ELSE N'Ngừng' END status,m.IsActive active FROM MAJOR m JOIN FACULTY f ON f.FacultyID=m.FacultyID ORDER BY m.MajorCode";
            case "cohorts"->"SELECT CohortID id,CohortCode code,StartYear startYear,EndYear endYear,Status status FROM COHORT ORDER BY StartYear DESC";
            case "classes"->"SELECT c.ClassID id,c.ClassName name,COALESCE(m.MajorName,N'—') major,COALESCE(h.CohortCode,N'—') cohort,c.AcademicYear academicYear,COALESCE(t.TeacherName,N'—') advisor,c.Status status FROM CLASS c LEFT JOIN MAJOR m ON m.MajorID=c.MajorID LEFT JOIN COHORT h ON h.CohortID=c.CohortID LEFT JOIN TEACHER t ON t.TeacherID=c.AdvisorTeacherID ORDER BY c.ClassName";
            case "rooms"->"SELECT RoomID id,RoomCode code,Building building,Capacity capacity,RoomType roomType,CASE WHEN IsActive=1 THEN N'Đang dùng' ELSE N'Ngừng' END status,IsActive active FROM ROOM ORDER BY RoomCode";
            case "subjects"->"SELECT s.SubjectID id,s.SubjectCode code,s.SubjectName name,s.Credit credits,s.TheoryHours theoryHours,s.PracticeHours practiceHours,f.FacultyName faculty,s.PricePerCredit pricePerCredit,CASE WHEN s.IsActive=1 THEN N'Đang dùng' ELSE N'Ngừng' END status,s.IsActive active FROM SUBJECT s JOIN FACULTY f ON f.FacultyID=s.FacultyID ORDER BY s.SubjectCode";
            default->throw new AppException("Loại danh mục không hợp lệ.",HttpStatus.BAD_REQUEST);
        };
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql);ResultSet r=p.executeQuery()){
            List<Map<String,Object>> rows=new ArrayList<>();ResultSetMetaData md=r.getMetaData();while(r.next()){Map<String,Object> row=new LinkedHashMap<>();for(int i=1;i<=md.getColumnCount();i++)row.put(md.getColumnLabel(i),r.getObject(i));rows.add(row);}return rows;
        }catch(SQLException e){throw new AppException("Không tải được danh mục đào tạo.",HttpStatus.INTERNAL_SERVER_ERROR);}
    }
    public List<Choice> choices(String entity){String sql=switch(entity){case "faculties"->"SELECT FacultyID,FacultyCode+N' — '+FacultyName FROM FACULTY WHERE IsActive=1 ORDER BY FacultyCode";case "majors"->"SELECT MajorID,MajorCode+N' — '+MajorName FROM MAJOR WHERE IsActive=1 ORDER BY MajorCode";case "cohorts"->"SELECT CohortID,CohortCode FROM COHORT WHERE Status='ACTIVE' ORDER BY StartYear DESC";case "teachers"->"SELECT TeacherID,TeacherCode+N' — '+TeacherName FROM TEACHER WHERE IsActive=1 ORDER BY TeacherCode";case "subjects"->"SELECT SubjectID,SubjectCode+N' — '+SubjectName FROM SUBJECT WHERE IsActive=1 ORDER BY SubjectCode";default->throw new AppException("Loại danh mục lựa chọn không hợp lệ.",HttpStatus.BAD_REQUEST);};try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql);ResultSet r=p.executeQuery()){List<Choice> out=new ArrayList<>();while(r.next())out.add(new Choice(r.getInt(1),r.getString(2)));return out;}catch(SQLException e){throw new AppException("Không tải được danh sách lựa chọn.",HttpStatus.INTERNAL_SERVER_ERROR);}}
    public void createFaculty(FacultyCreate x){execute("INSERT INTO FACULTY(FacultyCode,FacultyName,Email,Phone) VALUES(?,?,?,?)",p->{p.setString(1,x.code().trim());p.setString(2,x.name().trim());p.setString(3,blank(x.email()));p.setString(4,blank(x.phone()));});}
    public void createMajor(MajorCreate x){execute("INSERT INTO MAJOR(MajorCode,MajorName,FacultyID,TotalCredits) VALUES(?,?,?,?)",p->{p.setString(1,x.code().trim());p.setString(2,x.name().trim());p.setInt(3,x.facultyId());p.setInt(4,x.totalCredits());});}
    public void createCohort(CohortCreate x){if(x.endYear()<x.startYear())throw new AppException("Năm kết thúc phải lớn hơn hoặc bằng năm bắt đầu.",HttpStatus.BAD_REQUEST);execute("INSERT INTO COHORT(CohortCode,StartYear,EndYear) VALUES(?,?,?)",p->{p.setString(1,x.code().trim());p.setInt(2,x.startYear());p.setInt(3,x.endYear());});}
    public void createClass(ClassCreate x){execute("INSERT INTO CLASS(ClassName,MajorID,CohortID,AcademicYear,AdvisorTeacherID) VALUES(?,?,?,?,?)",p->{p.setString(1,x.name().trim());nullable(p,2,x.majorId());nullable(p,3,x.cohortId());p.setString(4,blank(x.academicYear()));nullable(p,5,x.advisorTeacherId());});}
    public void createRoom(RoomCreate x){execute("INSERT INTO ROOM(RoomCode,Building,Capacity,RoomType) VALUES(?,?,?,?)",p->{p.setString(1,x.code().trim());p.setString(2,blank(x.building()));p.setInt(3,x.capacity());p.setString(4,x.roomType());});}
    public void createSubject(SubjectCreate x){execute("INSERT INTO SUBJECT(SubjectCode,SubjectName,Credit,TheoryHours,PracticeHours,FacultyID,PricePerCredit) VALUES(?,?,?,?,?,?,?)",p->{p.setString(1,x.code().trim());p.setString(2,x.name().trim());p.setBigDecimal(3,x.credits());p.setInt(4,x.theoryHours());p.setInt(5,x.practiceHours());p.setInt(6,x.facultyId());p.setBigDecimal(7,x.pricePerCredit());});}
    public void changeStatus(String entity,int id,String status){
        String sql;String normalized=status==null?"":status.toUpperCase(Locale.ROOT);
        switch(entity){
            case "faculties"->sql="UPDATE FACULTY SET IsActive=? WHERE FacultyID=?";
            case "majors"->sql="UPDATE MAJOR SET IsActive=? WHERE MajorID=?";
            case "rooms"->sql="UPDATE ROOM SET IsActive=? WHERE RoomID=?";
            case "subjects"->sql="UPDATE SUBJECT SET IsActive=? WHERE SubjectID=?";
            case "cohorts"->{if(!Set.of("ACTIVE","COMPLETED","ARCHIVED").contains(normalized))throw new AppException("Trạng thái khóa không hợp lệ.",HttpStatus.BAD_REQUEST);sql="UPDATE COHORT SET Status=? WHERE CohortID=?";}
            case "classes"->{if(!Set.of("ACTIVE","INACTIVE","ARCHIVED").contains(normalized))throw new AppException("Trạng thái lớp không hợp lệ.",HttpStatus.BAD_REQUEST);sql="UPDATE CLASS SET Status=? WHERE ClassID=?";}
            default->throw new AppException("Loại danh mục không hợp lệ.",HttpStatus.BAD_REQUEST);
        }
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            if(Set.of("faculties","majors","rooms","subjects").contains(entity))p.setBoolean(1,Boolean.parseBoolean(status));else p.setString(1,normalized);p.setInt(2,id);if(p.executeUpdate()!=1)throw new AppException("Không tìm thấy bản ghi cần đổi trạng thái.",HttpStatus.NOT_FOUND);
        }catch(SQLException e){throw new AppException("Không cập nhật được trạng thái danh mục.",HttpStatus.CONFLICT);}
    }
    private void execute(String sql,SqlBind bind){try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){bind.set(p);p.executeUpdate();}catch(SQLException e){throw new AppException("Không lưu được danh mục. Mã có thể đã tồn tại hoặc dữ liệu liên quan chưa hợp lệ.",HttpStatus.CONFLICT);}}
    private static String blank(String s){return s==null||s.isBlank()?null:s.trim();}
    private static void nullable(PreparedStatement p,int i,Integer v)throws SQLException{if(v==null)p.setNull(i,Types.INTEGER);else p.setInt(i,v);}
    @FunctionalInterface private interface SqlBind{void set(PreparedStatement p)throws SQLException;}
}
