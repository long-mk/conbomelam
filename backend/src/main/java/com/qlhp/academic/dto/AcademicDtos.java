package com.qlhp.academic.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public final class AcademicDtos {
    private AcademicDtos() {}

    public record Choice(int id, String label) {}
    public record Semester(int semesterId, String academicYear, String semesterName, String semesterType,
                           LocalDate startDate, LocalDate endDate, int minCredits, int maxCredits, String status) {}
    public record RegistrationPeriod(int periodId, int semesterId, String semesterLabel, String periodName,
                                     String phaseType, OffsetDateTime startTime, OffsetDateTime endTime,
                                     int minCredits, int maxCredits, String status) {}
    public record CourseSection(int sectionId, String sectionCode, int semesterId, String semesterLabel,
                                String subjectCode, String subjectName, String teacherName,
                                int currentStudents, int minStudents, int maxStudents,
                                String sectionStatus, int scheduleCount) {}
    public record SectionSchedule(int scheduleId,int sectionId,int dayOfWeek,int startPeriod,int endPeriod,int startWeek,int endWeek,String weekPattern,Integer roomId,String roomCode) {}
    public record TuitionRate(int rateId, String academicYear, String trainingSystem, Integer cohortId,
                              Integer facultyId, BigDecimal pricePerCredit, BigDecimal retakeMultiplier,
                              LocalDate effectiveFrom, LocalDate effectiveTo, boolean active,
                              String cohortLabel, String facultyLabel) {}
    public record SemesterCreate(@NotBlank @Pattern(regexp="\\d{4}-\\d{4}") String academicYear,
                                 @NotBlank @Size(max=30) String semesterName,
                                 @NotBlank @Pattern(regexp="MAIN_1|MAIN_2|SUMMER") String semesterType,
                                 @NotNull LocalDate startDate, @NotNull LocalDate endDate,
                                 @Min(0) @Max(30) int minCredits, @Min(1) @Max(40) int maxCredits) {}
    public record PeriodCreate(@Positive int semesterId, @NotBlank @Size(max=120) String periodName,
                               @NotBlank @Pattern(regexp="PRIORITY|OPEN_ALL|WITHDRAW_ONLY") String phaseType,
                               @NotNull OffsetDateTime startTime, @NotNull OffsetDateTime endTime,
                               @Min(0) @Max(30) int minCredits, @Min(1) @Max(40) int maxCredits) {}
    public record SectionCreate(@Positive int semesterId, @Positive int subjectId,
                                @NotBlank @Pattern(regexp="[A-Za-z0-9._-]{1,40}") String sectionCode,
                                @Positive Integer teacherId, @Min(0) @Max(500) int minStudents,
                                @Min(1) @Max(500) int maxStudents, @Positive Integer restrictedMajorId,
                                @Valid ScheduleCreate schedule) {}
    public record ScheduleCreate(@Min(2) @Max(8) int dayOfWeek, @Min(1) @Max(12) int startPeriod,
                                 @Min(1) @Max(12) int endPeriod, @Min(1) @Max(52) int startWeek,
                                 @Min(1) @Max(52) int endWeek, @NotBlank @Pattern(regexp="ALL|ODD|EVEN") String weekPattern,
                                 @Positive Integer roomId) {}
    public record TuitionRateCreate(@NotBlank @Pattern(regexp="\\d{4}-\\d{4}") String academicYear,
                                    @NotBlank @Size(max=50) String trainingSystem,
                                    Integer cohortId, Integer facultyId,
                                    @NotNull @DecimalMin("0.01") @Digits(integer=16,fraction=2) BigDecimal pricePerCredit,
                                    @NotNull @DecimalMin("0.001") @Digits(integer=3,fraction=3) BigDecimal retakeMultiplier,
                                    @NotNull LocalDate effectiveFrom, LocalDate effectiveTo) {}
    public record FacultyCreate(@NotBlank @Size(max=20) @Pattern(regexp="[A-Za-z0-9._-]+") String code,@NotBlank @Size(max=150) String name,@Email @Size(max=150) String email,@Size(max=30) String phone) {}
    public record MajorCreate(@NotBlank @Size(max=20) @Pattern(regexp="[A-Za-z0-9._-]+") String code,@NotBlank @Size(max=150) String name,@Positive int facultyId,@Min(1) @Max(300) int totalCredits) {}
    public record CohortCreate(@NotBlank @Size(max=20) @Pattern(regexp="[A-Za-z0-9._-]+") String code,@Min(1900) @Max(2200) int startYear,@Min(1900) @Max(2200) int endYear) {}
    public record ClassCreate(@NotBlank @Size(max=50) @Pattern(regexp="[A-Za-z0-9._-]+") String name,@Positive Integer majorId,@Positive Integer cohortId,@Pattern(regexp="\\d{4}-\\d{4}") String academicYear,@Positive Integer advisorTeacherId) {}
    public record RoomCreate(@NotBlank @Size(max=30) @Pattern(regexp="[A-Za-z0-9._-]+") String code,@Size(max=80) String building,@Min(1) @Max(1000) int capacity,@NotBlank @Pattern(regexp="CLASSROOM|LAB|LECTURE_HALL|OTHER") String roomType) {}
    public record SubjectCreate(@NotBlank @Size(max=20) @Pattern(regexp="[A-Za-z0-9._-]+") String code,@NotBlank @Size(max=200) String name,@NotNull @DecimalMin("0.5") @DecimalMax("30.0") @Digits(integer=2,fraction=1) BigDecimal credits,@Min(0) @Max(500) int theoryHours,@Min(0) @Max(500) int practiceHours,@Positive int facultyId,@Positive @Digits(integer=16,fraction=2) BigDecimal pricePerCredit) {}
    public record PrerequisiteCreate(@Positive int subjectId,@Positive int prerequisiteSubjectId,@NotBlank @Pattern(regexp="PREREQUISITE|PREVIOUS|COREQUISITE") String conditionType) {}
    public record CurriculumCreate(@NotBlank @Size(max=30) String curriculumCode,@Positive int majorId,@Positive int cohortId) {}
    public record CurriculumDetailCreate(@Positive int subjectId,@NotBlank @Pattern(regexp="COMPULSORY|ELECTIVE") String courseCategory,@Min(1) @Max(20) Integer recommendedSemester) {}
}
