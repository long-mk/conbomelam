import React, { useCallback, useEffect, useState } from 'react';
import { Alert, Button, Card, Col, Empty, Row, Statistic, Table, Typography } from 'antd';
import { ReloadOutlined, ArrowRightOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../../contexts/AuthContext';
import {
  AcademicSummary,
  DebtReportItem,
  DebtSummary,
  Enrollment,
  LockedGradeSection,
  StudentTuition,
  TeachingSection,
  TeacherDashboardStats,
  adminGradeApi,
  financeApi,
  registrationApi,
  studentAcademicApi,
  teacherApi,
  tuitionApi,
} from '../../services/api';

const { Title, Text } = Typography;
const money = (value: number) => new Intl.NumberFormat('vi-VN').format(value) + ' VNĐ';

export const DashboardPage: React.FC = () => {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);
  const [academic, setAcademic] = useState<AcademicSummary | null>(null);
  const [tuitions, setTuitions] = useState<StudentTuition[]>([]);
  const [enrollments, setEnrollments] = useState<Enrollment[]>([]);
  const [teacherStats, setTeacherStats] = useState<TeacherDashboardStats | null>(null);
  const [teachingSections, setTeachingSections] = useState<TeachingSection[]>([]);
  const [debtSummary, setDebtSummary] = useState<DebtSummary | null>(null);
  const [debtRows, setDebtRows] = useState<DebtReportItem[]>([]);
  const [lockedGrades, setLockedGrades] = useState<LockedGradeSection[]>([]);
  const [lockedGradeTotal, setLockedGradeTotal] = useState(0);

  const loadDashboard = useCallback(async () => {
    if (!user) return;
    setLoading(true);
    setLoadError(false);
    try {
      if (user.role === 'STUDENT') {
        const [summary, tuition, courses] = await Promise.all([
          studentAcademicApi.getSummary(), tuitionApi.getMyTuition(), registrationApi.getMyCourses(),
        ]);
        setAcademic(summary);
        setTuitions(tuition);
        setEnrollments(courses);
      } else if (user.role === 'TEACHER') {
        const [stats, sections] = await Promise.all([teacherApi.getDashboard(), teacherApi.getSections()]);
        setTeacherStats(stats);
        setTeachingSections(sections);
      } else if (user.role === 'FINANCE') {
        const [summary, rows] = await Promise.all([financeApi.getDebtSummary(undefined, undefined, 'ALL'), financeApi.getDebtReport(undefined, undefined, 'DEBT')]);
        setDebtSummary(summary);
        setDebtRows(rows);
      }
      if (user.role === 'ADMIN') {
        const res = await adminGradeApi.getLockedSections();
        setLockedGrades(res.sections);
        setLockedGradeTotal(res.totalMatched);
      }
    } catch {
      setAcademic(null);
      setTuitions([]);
      setEnrollments([]);
      setTeacherStats(null);
      setTeachingSections([]);
      setDebtSummary(null);
      setDebtRows([]);
      setLockedGrades([]);
      setLockedGradeTotal(0);
      setLoadError(true);
    } finally {
      setLoading(false);
    }
  }, [user]);

  useEffect(() => { loadDashboard(); }, [loadDashboard]);

  const studentOutstanding = tuitions.reduce((total, item) => total + Number(item.balance || 0), 0);
  const roleTitle = user?.roleDisplayName || 'Tổng quan';

  return (
    <div>
      <Card
        style={{ marginBottom: 20, background: '#173b78', color: '#fff', borderRadius: 12, border: 'none' }}
        styles={{ body: { padding: '24px 28px' } }}
      >
        <Row justify="space-between" align="middle" gutter={[16, 16]}>
          <Col>
            <Title level={3} style={{ color: '#fff', margin: '0 0 6px' }}>Xin chào, {user?.fullName}</Title>
            <Text style={{ color: '#dbeafe' }}>Tổng quan dữ liệu theo tài khoản {roleTitle.toLowerCase()} của bạn.</Text>
          </Col>
          <Col>
            {user?.role === 'STUDENT' && <Button icon={<ArrowRightOutlined />} onClick={() => navigate('/course-registration')}>Đăng ký học phần</Button>}
            <Button icon={<ReloadOutlined />} loading={loading} onClick={loadDashboard} style={{ marginLeft: 8 }}>Làm mới</Button>
          </Col>
        </Row>
      </Card>

      {loadError && <Alert type="error" showIcon message="Không tải được tổng quan từ máy chủ. Vui lòng kiểm tra kết nối rồi thử làm mới." style={{ marginBottom: 16 }} />}

      {user?.role === 'ADMIN' && (
        <Row gutter={[16,16]} style={{marginBottom:20}}>
          {[
            {title:'Quản lý người dùng',description:'Hồ sơ sinh viên, giảng viên và tài khoản.',path:'/admin/users'},
            {title:'Học kỳ & lớp học phần',description:'Mở học kỳ, tạo đợt đăng ký và lịch học.',path:'/academic/management'},
            {title:'Danh mục đào tạo',description:'Khoa, ngành, khóa, lớp, phòng và học phần.',path:'/academic/catalog'},
            {title:'Khóa sổ điểm',description:'Mở khóa sổ điểm đã khóa, có ghi lý do.',path:'/admin/grade-locks'},
          ].map(item=><Col xs={24} sm={12} xl={6} key={item.path}><Card hoverable onClick={()=>navigate(item.path)} title={item.title} style={{height:'100%'}}><Text type="secondary">{item.description}</Text><div style={{marginTop:14,color:'#1677ff'}}>Mở chức năng →</div></Card></Col>)}
        </Row>
      )}

      {user?.role === 'STUDENT' && (
        <>
          <Row gutter={[16, 16]} style={{ marginBottom: 20 }}>
            <Col xs={24} sm={12} lg={8}><Card><Statistic title="Tín chỉ đã tích lũy" value={academic?.accumulatedCredits ?? '—'} suffix="tín chỉ" /></Card></Col>
            <Col xs={24} sm={12} lg={8}><Card><Statistic title="CPA hệ 4" value={academic?.cpa4 ?? '—'} precision={academic?.cpa4 == null ? undefined : 2} suffix="/ 4.0" /></Card></Col>
            <Col xs={24} sm={12} lg={8}><Card><Statistic title="Công nợ còn lại" value={academic ? money(studentOutstanding) : '—'} /></Card></Col>
          </Row>
          <Card title="Học phần đang theo học">
            <Table<Enrollment>
              rowKey="enrollmentId"
              loading={loading}
              dataSource={enrollments}
              locale={{ emptyText: loadError ? 'Không có dữ liệu do chưa kết nối được máy chủ.' : <Empty description="Bạn chưa đăng ký học phần nào." /> }}
              columns={[
                { title: 'Mã học phần', dataIndex: 'subjectCode', key: 'subjectCode' },
                { title: 'Tên học phần', dataIndex: 'subjectName', key: 'subjectName' },
                { title: 'Lớp học phần', dataIndex: 'sectionCode', key: 'sectionCode' },
                { title: 'Tín chỉ', dataIndex: 'credits', key: 'credits' },
                { title: 'Giảng viên', dataIndex: 'teacherName', key: 'teacherName' },
                { title: 'Học kỳ', dataIndex: 'semesterLabel', key: 'semesterLabel' },
              ]}
            />
          </Card>
        </>
      )}

      {user?.role === 'TEACHER' && (
        <>
          <Row gutter={[16, 16]} style={{ marginBottom: 20 }}>
            <Col xs={12} lg={6}><Card><Statistic title="Lớp được phân công" value={teacherStats?.assignedSectionsCount ?? '—'} /></Card></Col>
            <Col xs={12} lg={6}><Card><Statistic title="Sinh viên đang học" value={teacherStats?.totalActiveStudents ?? '—'} /></Card></Col>
            <Col xs={12} lg={6}><Card><Statistic title="Sinh viên đã nhập điểm" value={teacherStats?.gradedStudentsCount ?? '—'} /></Card></Col>
            <Col xs={12} lg={6}><Card><Statistic title="Lớp cố vấn" value={teacherStats?.advisedClassesCount ?? '—'} /></Card></Col>
          </Row>
          <Card title="Lớp học phần được phân công">
            <Table<TeachingSection> rowKey="sectionId" loading={loading} dataSource={teachingSections}
              locale={{ emptyText: loadError ? 'Không có dữ liệu do chưa kết nối được máy chủ.' : <Empty description="Chưa có lớp học phần được phân công." /> }}
              columns={[
                { title: 'Mã lớp', dataIndex: 'sectionCode', key: 'sectionCode' },
                { title: 'Học phần', dataIndex: 'subjectName', key: 'subjectName' },
                { title: 'Học kỳ', dataIndex: 'semesterLabel', key: 'semesterLabel' },
                { title: 'Sĩ số', key: 'enrollment', render: (_, row) => `${row.currentStudents}/${row.maxStudents}` },
                { title: 'Trạng thái điểm', dataIndex: 'gradeLocked', key: 'gradeLocked', render: (locked: boolean) => locked ? 'Đã khóa' : 'Đang mở' },
              ]}
            />
          </Card>
        </>
      )}

      {user?.role === 'FINANCE' && (
        <>
          <Row gutter={[16, 16]} style={{ marginBottom: 20 }}>
            <Col xs={12} lg={6}><Card><Statistic title="Tổng học phí phát sinh" value={debtSummary ? money(debtSummary.totalGross) : '—'} /></Card></Col>
            <Col xs={12} lg={6}><Card><Statistic title="Đã thu" value={debtSummary ? money(debtSummary.totalPaid) : '—'} /></Card></Col>
            <Col xs={12} lg={6}><Card><Statistic title="Công nợ" value={debtSummary ? money(debtSummary.totalDebt) : '—'} /></Card></Col>
            <Col xs={12} lg={6}><Card><Statistic title="Sinh viên còn nợ" value={debtSummary?.totalStudentsInDebt ?? '—'} /></Card></Col>
          </Row>
          <Card title="Sinh viên còn công nợ">
            <Table<DebtReportItem> rowKey="tuitionId" loading={loading} dataSource={debtRows}
              locale={{ emptyText: loadError ? 'Không có dữ liệu do chưa kết nối được máy chủ.' : <Empty description="Không có công nợ trong kỳ hiện tại." /> }}
              columns={[
                { title: 'MSSV', dataIndex: 'studentCode', key: 'studentCode' },
                { title: 'Sinh viên', dataIndex: 'studentName', key: 'studentName' },
                { title: 'Lớp', dataIndex: 'className', key: 'className' },
                { title: 'Học kỳ', dataIndex: 'semesterLabel', key: 'semesterLabel' },
                { title: 'Công nợ', dataIndex: 'debtAmount', key: 'debtAmount', render: (amount: number) => money(amount) },
              ]}
            />
          </Card>
        </>
      )}

      {user?.role === 'ADMIN' && (
        <Card title={`Các lớp đã khóa sổ điểm${lockedGradeTotal ? ` (${lockedGradeTotal})` : ''}`} style={{ marginTop: 20 }}><Table<LockedGradeSection> rowKey="sectionId" loading={loading} dataSource={lockedGrades} pagination={{ pageSize: 5, showSizeChanger: false }} columns={[{ title: 'Mã lớp', dataIndex: 'sectionCode' }, { title: 'Học phần', dataIndex: 'subjectName' }, { title: 'Giảng viên', dataIndex: 'teacherName' }, { title: 'Học kỳ', dataIndex: 'semesterLabel' }]} locale={{ emptyText: 'Không có lớp đang khóa sổ điểm.' }} /></Card>
      )}

      {user?.role === 'ADMIN' && (
        <Card title="Quản lý đào tạo" extra={<Button type="primary" onClick={()=>navigate('/academic/management')}>Mở phân hệ</Button>}>
          <Text>Quản lý học kỳ, đợt đăng ký, lớp học phần, lịch học và biểu giá tín chỉ.</Text>
        </Card>
      )}
    </div>
  );
};

export default DashboardPage;
