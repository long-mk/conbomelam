package com.qlhp.teacher.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class TeacherDtos {
    private TeacherDtos() {}

    public record SemesterOption(int semesterId, String label, String status) {}
    public record ScheduleItem(int sectionId, String sectionCode, String subjectCode, String subjectName,
                               int dayOfWeek, int startPeriod, int endPeriod, int startWeek, int endWeek,
                               String weekPattern, String roomCode, String building, String semesterLabel) {}
    public record SectionItem(int sectionId, String sectionCode, String subjectCode, String subjectName,
                              BigDecimal credits, int semesterId, String semesterLabel, String sectionType,
                              int currentStudents, int maxStudents, String sectionStatus,
                              String schedule, boolean gradeLocked) {}
    public record RosterItem(int studentId, String studentCode, String studentName, String className,
                             String enrollmentStatus, String registrationType) {}
    public record GradeItem(int studentId, String studentCode, String studentName, String className,
                            int attemptNo, BigDecimal processGrade, BigDecimal examGrade,
                            BigDecimal grade10, BigDecimal grade4, String letterGrade,
                            Boolean passed, String recordedBy, LocalDateTime recordedAt,
                            boolean sectionLocked) {}
    public record GradeSave(@NotNull Integer studentId,
                            @DecimalMin("0.00") @DecimalMax("10.00") BigDecimal processGrade,
                            @DecimalMin("0.00") @DecimalMax("10.00") BigDecimal examGrade) {}
    public record AdvisedClass(int classId, String className, String majorName, String cohortCode,
                               String academicYear, int studentCount) {}
    public record Advisee(int studentId, String studentCode, String studentName, LocalDate dateOfBirth,
                          String gender, String email, String academicStatus, boolean tuitionBlocked,
                          BigDecimal accumulatedCredits, BigDecimal cpa10, BigDecimal cpa4,
                          String classification, int failedSubjectsCount) {}
    public record GradeHistory(String subjectCode, String subjectName, BigDecimal credits, String semesterLabel,
                               int attemptNo, BigDecimal processGrade, BigDecimal examGrade,
                               BigDecimal grade10, BigDecimal grade4, String letterGrade, boolean passed) {}
    public record LockedSection(int sectionId, String sectionCode, String subjectCode, String subjectName,
                                String teacherName, String semesterLabel) {}
    /* totalMatched la tong so dong THOA MAN DIEU KIEN (khong phai so da tra ve),
       do COUNT(*) OVER() tinh truoc khi TOP cat. Frontend dung de bao "dang hien thi M/T". */
    public record LockedSectionResult(List<LockedSection> sections, int totalMatched, int limit) {}
    public record AcademicSummary(BigDecimal accumulatedCredits, BigDecimal cpa10, BigDecimal cpa4,
                                  String classification, int failedSubjectsCount) {}
    public record TeacherProfile(int teacherId, String teacherCode, String teacherName, String email, String phone,
                                 String degree, BigDecimal maxTeachingHours, boolean active, String facultyCode,
                                 String facultyName, String username) {}
    public record ProfileUpdate(@NotBlank @Size(max=150) String teacherName,
                                @NotBlank @Email @Size(max=150) String email,
                                @Size(max=30) String phone) {}
    public record DashboardStats(int assignedSectionsCount, int totalActiveStudents, int gradedStudentsCount,
                                 int totalMaxCapacity, int unreadNotificationsCount, int advisedClassesCount,
                                 int advisedStudentsCount) {}
    public record NotificationItem(long notificationId, String title, String message, String channel,
                                   String status, java.time.LocalDateTime createdAt,
                                   java.time.LocalDateTime readAt) {}
}
