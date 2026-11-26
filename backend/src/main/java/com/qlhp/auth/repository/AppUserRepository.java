package com.qlhp.auth.repository;

import com.qlhp.auth.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AppUserRepository extends JpaRepository<AppUser, Integer> {

    Optional<AppUser> findByUserNameIgnoreCase(String userName);

    @Query(value = """
        SELECT r.RoleCode 
        FROM USER_ROLE ur 
        JOIN ROLE r ON r.RoleID = ur.RoleID 
        WHERE ur.UserID = :userId 
        ORDER BY CASE r.RoleCode 
            WHEN 'ADMIN' THEN 1 
            WHEN 'FINANCE' THEN 2 
            WHEN 'TEACHER' THEN 3 
            WHEN 'STUDENT' THEN 4 
            ELSE 5 END
    """, nativeQuery = true)
    List<String> findRoleCodesByUserId(@Param("userId") Integer userId);

    @Query(value = """
        SELECT COALESCE(s.StudentName, t.TeacherName, u.UserName) 
        FROM APP_USER u 
        LEFT JOIN STUDENT s ON s.StudentID = u.StudentID 
        LEFT JOIN TEACHER t ON t.TeacherID = u.TeacherID 
        WHERE u.UserID = :userId
    """, nativeQuery = true)
    String findDisplayNameByUserId(@Param("userId") Integer userId);
}
