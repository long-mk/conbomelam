-- Migration V4_1: Seed standard curriculum for CNTT Cohort 22 (MajorID = 8, CohortID = 7)
IF NOT EXISTS (SELECT 1 FROM dbo.CURRICULUM WHERE MajorID = 8 AND CohortID = 7 AND VersionNo = 1)
BEGIN
    INSERT INTO dbo.CURRICULUM (CurriculumCode, MajorID, CohortID, VersionNo, Status, ApprovedAt, ApprovedBy)
    VALUES ('CTDT_CNTT_K22', 8, 7, 1, 'APPROVED', SYSUTCDATETIME(), 3);

    DECLARE @CurriculumID INT = SCOPE_IDENTITY();

    INSERT INTO dbo.CURRICULUM_DETAIL (CurriculumID, SubjectID, CourseCategory, RecommendedSemester)
    VALUES
        (@CurriculumID, 3, 'COMPULSORY', 1), -- MATH101 (Giải tích 1)
        (@CurriculumID, 4, 'COMPULSORY', 1), -- MATH102 (Đại số tuyến tính)
        (@CurriculumID, 6, 'COMPULSORY', 1), -- IT101 (Nhập môn lập trình)
        (@CurriculumID, 5, 'COMPULSORY', 2), -- MATH103 (Xác suất thống kê)
        (@CurriculumID, 7, 'COMPULSORY', 2), -- IT102 (Kỹ thuật lập trình C/C++)
        (@CurriculumID, 8, 'COMPULSORY', 3), -- IT201 (Cấu trúc dữ liệu và giải thuật)
        (@CurriculumID, 9, 'COMPULSORY', 3), -- IT202 (Cơ sở dữ liệu)
        (@CurriculumID, 10, 'COMPULSORY', 4), -- IT203 (Lập trình hướng đối tượng Java)
        (@CurriculumID, 11, 'COMPULSORY', 4), -- IT301 (Mạng máy tính)
        (@CurriculumID, 12, 'COMPULSORY', 5); -- IT302 (Kiến trúc máy tính & HĐH)
END
