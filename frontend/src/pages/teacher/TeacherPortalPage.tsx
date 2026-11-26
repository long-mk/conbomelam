import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Alert, Button, Card, Col, Descriptions, Form, Input, InputNumber, Modal, Popconfirm, Row, Select, Space, Table, Tabs, Tag, Typography, message } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { FileSearchOutlined, LockOutlined, ReloadOutlined, SaveOutlined } from '@ant-design/icons';
import { useLocation, useNavigate } from 'react-router-dom';
import { AdvisedClass, Advisee, GradeHistoryItem, GradeItem, TeacherDashboardStats, TeacherNotification, TeacherProfile, TeacherProfileUpdate, TeacherRosterItem, TeachingScheduleItem, TeachingSection, teacherApi, TeacherSemester } from '../../services/api';
import { authApi } from '../../services/api';

const { Title, Text } = Typography;
const dayLabels: Record<number, string> = { 2: 'Thứ 2', 3: 'Thứ 3', 4: 'Thứ 4', 5: 'Thứ 5', 6: 'Thứ 6', 7: 'Thứ 7', 8: 'Chủ nhật' };
const academicStatusLabels: Record<string, string> = { ACTIVE: 'Đang học', WARNING_1: 'Cảnh báo mức 1', WARNING_2: 'Cảnh báo mức 2', SUSPENDED: 'Đình chỉ', RESERVED: 'Bảo lưu', GRADUATED: 'Đã tốt nghiệp', WITHDRAWN: 'Đã thôi học' };

const TeacherPortalPage: React.FC = () => {
  const location = useLocation();
  const navigate = useNavigate();
  const [semesters, setSemesters] = useState<TeacherSemester[]>([]);
  const [semesterId, setSemesterId] = useState<number>();
  const [sections, setSections] = useState<TeachingSection[]>([]);
  const [schedule, setSchedule] = useState<TeachingScheduleItem[]>([]);
  const [classes, setClasses] = useState<AdvisedClass[]>([]);
  const [dashboard, setDashboard] = useState<TeacherDashboardStats>();
  const [notifications, setNotifications] = useState<TeacherNotification[]>([]);
  const [profile, setProfile] = useState<TeacherProfile>();
  const [advisees, setAdvisees] = useState<Advisee[]>([]);
  const [grades, setGrades] = useState<GradeItem[]>([]);
  const [selectedSection, setSelectedSection] = useState<number>();
  const [selectedClass, setSelectedClass] = useState<number>();
  const [history, setHistory] = useState<GradeHistoryItem[]>([]);
  const [historyStudent, setHistoryStudent] = useState<Advisee | null>(null);
  const [roster, setRoster] = useState<TeacherRosterItem[]>([]);
  const [rosterTitle, setRosterTitle] = useState('');
  const [rosterOpen, setRosterOpen] = useState(false);
  const [historyOpen, setHistoryOpen] = useState(false);
  const [search, setSearch] = useState('');
  const [gradeSearch,setGradeSearch]=useState('');const [adviseeSearch,setAdviseeSearch]=useState('');const [rosterSearch,setRosterSearch]=useState('');
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);
  const [saving, setSaving] = useState(false);
  const [passwordOpen, setPasswordOpen] = useState(false);
  const [profileForm] = Form.useForm<TeacherProfileUpdate>();
  const [passwordForm] = Form.useForm<{ oldPassword: string; newPassword: string }>();

  const refresh = useCallback(async () => {
    setLoading(true);
    setLoadError(false);
    try {
      const [semesterRows, sectionRows, scheduleRows, classRows, dashboardStats, noticeRows, teacherProfile] = await Promise.all([
        teacherApi.getSemesters(), teacherApi.getSections(semesterId), teacherApi.getSchedule(semesterId), teacherApi.getAdvisedClasses(),
        teacherApi.getDashboard(semesterId), teacherApi.getNotifications(), teacherApi.getProfile(),
      ]);
      setSemesters(semesterRows); setSections(sectionRows); setSchedule(scheduleRows); setClasses(classRows);
      setDashboard(dashboardStats); setNotifications(noticeRows); setProfile(teacherProfile);
      profileForm.setFieldsValue({ teacherName: teacherProfile.teacherName, email: teacherProfile.email, phone: teacherProfile.phone ?? '' });
      setSelectedClass((current) => current && classRows.some((row) => row.classId === current) ? current : classRows[0]?.classId);
      setSelectedSection((current) => current && sectionRows.some((row) => row.sectionId === current) ? current : sectionRows[0]?.sectionId);
    } catch {
      setSemesters([]); setSections([]); setSchedule([]); setClasses([]); setDashboard(undefined); setNotifications([]); setProfile(undefined);
      setAdvisees([]); setGrades([]); setLoadError(true);
    }
    finally { setLoading(false); }
  }, [semesterId, profileForm]);

  useEffect(() => { void refresh(); }, [refresh]);
  useEffect(() => {
    if (selectedClass) teacherApi.getAdvisees(selectedClass).then(setAdvisees).catch(() => { setAdvisees([]); setLoadError(true); });
    else setAdvisees([]);
  }, [selectedClass]);
  useEffect(() => {
    if (selectedSection) teacherApi.getGrades(selectedSection).then(setGrades).catch(() => { setGrades([]); setLoadError(true); });
    else setGrades([]);
  }, [selectedSection]);

  const filteredSections = useMemo(() => {
    const q = search.trim().toLocaleLowerCase('vi');
    return sections.filter((row) => !q || `${row.sectionCode} ${row.subjectCode} ${row.subjectName}`.toLocaleLowerCase('vi').includes(q));
  }, [sections, search]);
  const filteredGrades=useMemo(()=>{const q=gradeSearch.trim().toLocaleLowerCase('vi');return grades.filter(r=>!q||`${r.studentCode} ${r.studentName} ${r.className}`.toLocaleLowerCase('vi').includes(q));},[grades,gradeSearch]);
  const filteredAdvisees=useMemo(()=>{const q=adviseeSearch.trim().toLocaleLowerCase('vi');return advisees.filter(r=>!q||`${r.studentCode} ${r.studentName}`.toLocaleLowerCase('vi').includes(q));},[advisees,adviseeSearch]);
  const filteredRoster=useMemo(()=>{const q=rosterSearch.trim().toLocaleLowerCase('vi');return roster.filter(r=>!q||`${r.studentCode} ${r.studentName} ${r.className}`.toLocaleLowerCase('vi').includes(q));},[roster,rosterSearch]);

  const showRoster = async (section: TeachingSection) => {
    try { setRoster(await teacherApi.getRoster(section.sectionId)); setRosterTitle(`${section.sectionCode} · ${section.subjectName}`); setRosterOpen(true); }
    catch { setLoadError(true); }
  };
  const showHistory = async (student: Advisee) => {
    if (!selectedClass) return;
    try { setHistory(await teacherApi.getHistory(selectedClass, student.studentId)); setHistoryStudent(student); setHistoryOpen(true); }
    catch { setLoadError(true); }
  };
  const updateGrade = (studentId: number, key: 'processGrade' | 'examGrade', value: number | null) => {
    setGrades((rows) => rows.map((row) => row.studentId === studentId ? { ...row, [key]: value } : row));
  };
  const saveGrades = async () => {
    if (!selectedSection) return;
    const submitted = grades.filter((row) => row.processGrade != null || row.examGrade != null)
      .map(({ studentId, processGrade, examGrade }) => ({ studentId, processGrade, examGrade }));
    if (!submitted.length) { message.warning('Nhập ít nhất một điểm trước khi lưu.'); return; }
    setSaving(true);
    try { await teacherApi.saveGrades(selectedSection, submitted); message.success(`Đã lưu điểm cho ${submitted.length} sinh viên.`); setGrades(await teacherApi.getGrades(selectedSection)); }
    catch { /* Axios interceptor shows the server error. */ }
    finally { setSaving(false); }
  };
  const lockGrades = async () => {
    if (!selectedSection) return;
    try { await teacherApi.lockGrades(selectedSection); message.success('Đã khóa sổ điểm. Chỉ quản trị viên mới có thể mở khóa.'); await refresh(); setGrades(await teacherApi.getGrades(selectedSection)); }
    catch { /* Axios interceptor shows the server error. */ }
  };
  const saveProfile = async () => {
    let values: TeacherProfileUpdate;
    try { values = await profileForm.validateFields(); } catch { return; }
    try { await teacherApi.updateProfile(values); message.success('Đã cập nhật hồ sơ.'); setProfile(await teacherApi.getProfile()); }
    catch { /* Axios interceptor shows the server error. */ }
  };
  const savePassword = async () => {
    let values: { oldPassword: string; newPassword: string };
    try { values = await passwordForm.validateFields(); } catch { return; }
    try { await authApi.changePassword(values); message.success('Đã đổi mật khẩu.'); passwordForm.resetFields(); setPasswordOpen(false); }
    catch { /* Axios interceptor shows the server error. */ }
  };
  const loadNotifications = async (status: string) => {
    try { setNotifications(await teacherApi.getNotifications(status)); } catch { /* Axios interceptor shows the server error. */ }
  };
  const markRead = async (id: number) => {
    try { await teacherApi.markNotificationRead(id); await loadNotifications('ALL'); } catch { /* Axios interceptor shows the server error. */ }
  };
  const markAllRead = async () => {
    try { const count = await teacherApi.markAllNotificationsRead(); message.success(`Đã đánh dấu ${count} thông báo đã đọc.`); await loadNotifications('ALL'); } catch { /* Axios interceptor shows the server error. */ }
  };

  const scheduleColumns = useMemo(() => [
    { title: 'Ngày', dataIndex: 'day', key: 'day', fixed: 'left' as const, width: 100 },
    ...Array.from({ length: 12 }, (_, i) => ({
      title: `Tiết ${i + 1}`, key: `p${i + 1}`, width: 145,
      render: (_: unknown, row: { dayId: number }) => {
        const cell = schedule.filter((item) => item.dayOfWeek === row.dayId && i + 1 >= item.startPeriod && i + 1 <= item.endPeriod);
        return cell.map((item) => <div key={`${item.sectionId}-${item.startPeriod}`} style={{ marginBottom: 3 }}><Text strong>{item.subjectCode}</Text><br /><Text>{item.sectionCode}</Text><br /><Text type="secondary">{item.roomCode}</Text></div>);
      },
    })),
  ], [schedule]);
  const weekRows = useMemo(() => Object.entries(dayLabels).map(([id, day]) => ({ key: id, dayId: Number(id), day })), []);

  const sectionColumns: ColumnsType<TeachingSection> = [
    { title: 'Mã lớp HP', dataIndex: 'sectionCode', width: 140 }, { title: 'Học phần', key: 'course', render: (_, r) => <>{r.subjectCode} · {r.subjectName}</> },
    { title: 'TC', dataIndex: 'credits', width: 60 }, { title: 'Học kỳ', dataIndex: 'semesterLabel', width: 150 },
    { title: 'Sĩ số', key: 'size', width: 90, render: (_, r) => `${r.currentStudents}/${r.maxStudents}` },
    { title: 'Trạng thái', key: 'status', width: 120, render: (_, r) => <Tag color={r.gradeLocked ? 'red' : 'blue'}>{r.gradeLocked ? 'Đã khóa điểm' : r.sectionStatus}</Tag> },
    { title: 'Lịch học', dataIndex: 'schedule', width: 250 },
    { title: 'Thao tác', key: 'actions', width: 160, render: (_, r) => <Space><Button size="small" onClick={() => void showRoster(r)}>Danh sách SV</Button><Button size="small" type="primary" onClick={() => setSelectedSection(r.sectionId)}>Nhập điểm</Button></Space> },
  ];
  const gradeColumns: ColumnsType<GradeItem> = [
    { title: 'MSSV', dataIndex: 'studentCode', width: 100 }, { title: 'Họ tên', dataIndex: 'studentName', width: 190 },
    { title: 'Lớp', dataIndex: 'className', width: 100 },
    { title: 'QT (40%)', key: 'processGrade', width: 120, render: (_, r) => <InputNumber min={0} max={10} step={0.1} precision={2} disabled={r.sectionLocked} value={r.processGrade ?? undefined} onChange={(v) => updateGrade(r.studentId, 'processGrade', v)} /> },
    { title: 'Thi (60%)', key: 'examGrade', width: 120, render: (_, r) => <InputNumber min={0} max={10} step={0.1} precision={2} disabled={r.sectionLocked} value={r.examGrade ?? undefined} onChange={(v) => updateGrade(r.studentId, 'examGrade', v)} /> },
    { title: 'Điểm 10', dataIndex: 'grade10', width: 90, render: (v) => v == null ? '—' : Number(v).toFixed(1) },
    { title: 'Điểm 4', dataIndex: 'grade4', width: 80 }, { title: 'Điểm chữ', dataIndex: 'letterGrade', width: 85 },
    { title: 'Kết quả', key: 'passed', width: 90, render: (_, r) => r.passed == null ? '—' : <Tag color={r.passed ? 'green' : 'red'}>{r.passed ? 'Đạt' : 'Chưa đạt'}</Tag> },
  ];
  const adviseeColumns: ColumnsType<Advisee> = [
    { title: 'MSSV', dataIndex: 'studentCode', width: 100 }, { title: 'Họ tên', dataIndex: 'studentName' },
    { title: 'Tín chỉ tích lũy', dataIndex: 'accumulatedCredits', width: 130 }, { title: 'CPA hệ 10', dataIndex: 'cpa10', width: 110, render: (v) => v == null ? '—' : Number(v).toFixed(2) },
    { title: 'CPA hệ 4', dataIndex: 'cpa4', width: 100, render: (v) => v == null ? '—' : Number(v).toFixed(2) },
    { title: 'Xếp loại', dataIndex: 'classification', width: 110 }, { title: 'Tình trạng học vụ', dataIndex: 'academicStatus', width: 140, render: (v: string) => <Tag color={v?.startsWith('WARNING') || v === 'SUSPENDED' ? 'red' : 'green'}>{academicStatusLabels[v] ?? v}</Tag> },
    { title: 'Nợ học phí', key: 'debt', width: 110, render: (_, r) => r.tuitionBlocked ? <Tag color="red">Tạm khóa</Tag> : 'Không' },
    { title: 'Môn chưa đạt', dataIndex: 'failedSubjectsCount', width: 110 },
    { title: 'Chi tiết', key: 'detail', width: 100, render: (_, r) => <Button size="small" icon={<FileSearchOutlined />} onClick={() => void showHistory(r)}>Kết quả</Button> },
  ];
  const historyColumns: ColumnsType<GradeHistoryItem> = [
    { title: 'Mã môn', dataIndex: 'subjectCode' }, { title: 'Tên học phần', dataIndex: 'subjectName' }, { title: 'TC', dataIndex: 'credits', width: 55 },
    { title: 'Học kỳ', dataIndex: 'semesterLabel' }, { title: 'Lần học', dataIndex: 'attemptNo', width: 75 },
    { title: 'QT', dataIndex: 'processGrade', width: 70 }, { title: 'Thi', dataIndex: 'examGrade', width: 70 },
    { title: 'Điểm 10', dataIndex: 'grade10', width: 80 }, { title: 'Hệ 4', dataIndex: 'grade4', width: 70 },
    { title: 'Chữ', dataIndex: 'letterGrade', width: 60 }, { title: 'Kết quả', key: 'passed', render: (_, r) => r.passed ? 'Đạt' : 'Chưa đạt' },
  ];
  const noticeColumns: ColumnsType<TeacherNotification> = [
    { title: 'Tiêu đề', dataIndex: 'title', width: 220 }, { title: 'Nội dung', dataIndex: 'message' },
    { title: 'Thời gian', dataIndex: 'createdAt', width: 170, render: (v: string) => v?.replace('T', ' ') },
    { title: 'Trạng thái', dataIndex: 'status', width: 100, render: (v: string) => <Tag color={v === 'UNREAD' ? 'blue' : 'default'}>{v === 'UNREAD' ? 'Chưa đọc' : 'Đã đọc'}</Tag> },
    { title: '', key: 'action', width: 120, render: (_, r) => r.status === 'UNREAD' ? <Button size="small" onClick={() => void markRead(r.notificationId)}>Đánh dấu đã đọc</Button> : null },
  ];

  return <div>
    <Row justify="space-between" align="middle" style={{ marginBottom: 16 }}><Col><Title level={3} style={{ margin: 0 }}>Cổng Giảng viên</Title><Text type="secondary">Lịch giảng dạy, nhập điểm và cố vấn học tập</Text></Col><Col><Space><Select allowClear placeholder="Tất cả học kỳ" value={semesterId} onChange={setSemesterId} style={{ width: 210 }} options={semesters.map((s) => ({ value: s.semesterId, label: s.label }))} /><Button icon={<ReloadOutlined />} onClick={() => void refresh()} loading={loading}>Làm mới</Button></Space></Col></Row>
    {loadError && <Alert type="error" showIcon message="Không tải được một phần dữ liệu giảng viên từ máy chủ. Dữ liệu đang hiển thị không đầy đủ; vui lòng thử làm mới." style={{ marginBottom: 16 }} />}
    <Alert type="info" showIcon style={{ marginBottom: 16 }} message="Điểm tổng kết = QT × 40% + Thi × 60%; hệ 4, điểm chữ và kết quả được hệ thống tính theo quy tắc của ứng dụng Swing." />
    <Card>
      <Tabs activeKey={location.pathname.endsWith('/grades') ? 'grades' : location.pathname.endsWith('/classes') ? 'sections' : location.pathname.endsWith('/advisor') ? 'advisor' : location.pathname.endsWith('/notifications') ? 'notifications' : location.pathname.endsWith('/profile') ? 'profile' : location.pathname.endsWith('/schedule') ? 'schedule' : 'dashboard'} onChange={(key) => navigate(`/teacher/${key === 'sections' ? 'classes' : key}`)} items={[
        { key: 'dashboard', label: 'Tổng quan', children: <Row gutter={[16,16]}>{[
          ['Lớp được phân công', dashboard?.assignedSectionsCount ?? 0], ['Sinh viên đang học', dashboard?.totalActiveStudents ?? 0], ['Đã có điểm', dashboard?.gradedStudentsCount ?? 0],
          ['Sĩ số tối đa', dashboard?.totalMaxCapacity ?? 0], ['Thông báo chưa đọc', dashboard?.unreadNotificationsCount ?? 0], ['Lớp cố vấn', dashboard?.advisedClassesCount ?? 0], ['Sinh viên cố vấn', dashboard?.advisedStudentsCount ?? 0],
        ].map(([label,value]) => <Col xs={24} sm={12} lg={6} key={String(label)}><Card><Typography.Text type="secondary">{label}</Typography.Text><Typography.Title level={3} style={{margin:'8px 0 0'}}>{value}</Typography.Title></Card></Col>)}</Row> },
        { key: 'schedule', label: 'Lịch giảng dạy', children: <Table size="small" bordered scroll={{ x: 1500 }} pagination={false} columns={scheduleColumns} dataSource={weekRows} rowKey="key" loading={loading} /> },
        { key: 'sections', label: 'Lớp học phần', children: <><Space style={{ marginBottom: 12 }}><Input.Search placeholder="Tìm mã lớp hoặc học phần" allowClear onSearch={setSearch} style={{ width: 300 }} /><Select defaultValue="ALL" style={{ width: 160 }} onChange={(value) => teacherApi.getSections(semesterId, value, search).then(setSections)} options={[{ value: 'ALL', label: 'Mọi trạng thái' }, { value: 'OPEN', label: 'Đang mở' }, { value: 'COMPLETED', label: 'Đã hoàn tất' }, { value: 'LOCKED', label: 'Đã khóa điểm' }]} /></Space><Table size="small" scroll={{ x: 1200 }} columns={sectionColumns} dataSource={filteredSections} rowKey="sectionId" loading={loading} /></> },
        { key: 'grades', label: 'Nhập điểm', children: <><Space wrap style={{ marginBottom: 12 }}><Select placeholder="Chọn lớp học phần" value={selectedSection} onChange={setSelectedSection} style={{ minWidth: 320 }} options={sections.map((s) => ({ value: s.sectionId, label: `${s.sectionCode} · ${s.subjectName}${s.gradeLocked ? ' (đã khóa)' : ''}` }))} /><Input.Search allowClear value={gradeSearch} onChange={e=>setGradeSearch(e.target.value)} placeholder="Tìm MSSV hoặc họ tên" style={{width:240}}/><Button icon={<ReloadOutlined />} onClick={() => selectedSection && teacherApi.getGrades(selectedSection).then(setGrades)}>Tải lại</Button><Button type="primary" icon={<SaveOutlined />} disabled={grades[0]?.sectionLocked} loading={saving} onClick={() => void saveGrades()}>Lưu bảng điểm</Button><Popconfirm title="Khóa sổ điểm lớp này?" description="Sau khi khóa, chỉ Quản trị viên có thể mở lại." onConfirm={() => void lockGrades()}><Button danger icon={<LockOutlined />} disabled={!selectedSection || grades[0]?.sectionLocked}>Khóa sổ điểm</Button></Popconfirm></Space><Table size="small" scroll={{ x: 1100 }} columns={gradeColumns} dataSource={filteredGrades} rowKey="studentId" pagination={{ pageSize: 20 }} /></> },
        { key: 'advisor', label: 'Cố vấn học tập', children: <><Space wrap style={{ marginBottom: 12 }}><Select placeholder="Chọn lớp cố vấn" value={selectedClass} onChange={setSelectedClass} style={{ minWidth: 300 }} options={classes.map((c) => ({ value: c.classId, label: `${c.className} · ${c.majorName} · ${c.studentCount} SV` }))} /><Input.Search allowClear value={adviseeSearch} onChange={e=>setAdviseeSearch(e.target.value)} placeholder="Tìm MSSV hoặc họ tên" style={{width:240}}/></Space><Table size="small" scroll={{ x: 1200 }} columns={adviseeColumns} dataSource={filteredAdvisees} rowKey="studentId" loading={loading} /></> },
        { key: 'notifications', label: 'Thông báo', children: <><Space style={{marginBottom:12}}><Select defaultValue="ALL" onChange={(value)=>void loadNotifications(value)} options={[{value:'ALL',label:'Tất cả'},{value:'UNREAD',label:'Chưa đọc'},{value:'READ',label:'Đã đọc'}]} /><Button onClick={()=>void markAllRead()}>Đánh dấu tất cả đã đọc</Button></Space><Table size="small" columns={noticeColumns} dataSource={notifications} rowKey="notificationId" /></> },
        { key: 'profile', label: 'Hồ sơ cá nhân', forceRender: true, children: <Row gutter={16}><Col xs={24} lg={12}><Card title="Thông tin giảng viên"><Descriptions column={1} bordered size="small"><Descriptions.Item label="Mã giảng viên">{profile?.teacherCode}</Descriptions.Item><Descriptions.Item label="Học vị">{profile?.degree ?? '—'}</Descriptions.Item><Descriptions.Item label="Khoa">{profile?.facultyName ?? '—'}</Descriptions.Item><Descriptions.Item label="Tải giảng dạy tối đa">{profile?.maxTeachingHours ?? '—'} giờ</Descriptions.Item><Descriptions.Item label="Tài khoản">{profile?.username}</Descriptions.Item></Descriptions></Card></Col><Col xs={24} lg={12}><Card title="Cập nhật liên hệ"><Form form={profileForm} layout="vertical"><Form.Item name="teacherName" label="Họ và tên" rules={[{required:true,message:'Nhập họ tên.'},{max:150}]}><Input /></Form.Item><Form.Item name="email" label="Email" rules={[{required:true,message:'Nhập email.'},{type:'email',message:'Email không hợp lệ.'},{max:150}]}><Input /></Form.Item><Form.Item name="phone" label="Điện thoại" rules={[{max:30}]}><Input /></Form.Item><Space><Button type="primary" onClick={()=>void saveProfile()}>Lưu hồ sơ</Button><Button onClick={()=>setPasswordOpen(true)}>Đổi mật khẩu</Button></Space></Form></Card></Col></Row> },
      ]} />
    </Card>
    <Modal title={`Danh sách sinh viên · ${rosterTitle}`} open={rosterOpen} onCancel={() => setRosterOpen(false)} footer={null} width={850}><Input.Search allowClear value={rosterSearch} onChange={e=>setRosterSearch(e.target.value)} placeholder="Tìm MSSV, họ tên hoặc lớp" style={{marginBottom:12,maxWidth:360}}/><Table size="small" rowKey="studentId" dataSource={filteredRoster} columns={[{ title: 'MSSV', dataIndex: 'studentCode' }, { title: 'Họ tên', dataIndex: 'studentName' }, { title: 'Lớp', dataIndex: 'className' }, { title: 'Trạng thái', dataIndex: 'enrollmentStatus' }, { title: 'Loại đăng ký', dataIndex: 'registrationType' }]} pagination={{ pageSize: 10 }} locale={{emptyText:roster.length?'Không có sinh viên khớp bộ lọc.':'Danh sách lớp chưa có sinh viên.'}} /></Modal>
    <Modal title={historyStudent ? `Kết quả học tập · ${historyStudent.studentName} (${historyStudent.studentCode})` : 'Kết quả học tập'} open={historyOpen} onCancel={() => setHistoryOpen(false)} footer={null} width={1050}><Descriptions size="small" bordered column={3} style={{ marginBottom: 12 }}><Descriptions.Item label="Tín chỉ tích lũy">{historyStudent?.accumulatedCredits}</Descriptions.Item><Descriptions.Item label="CPA hệ 4">{historyStudent?.cpa4?.toFixed(2) ?? '—'}</Descriptions.Item><Descriptions.Item label="Xếp loại">{historyStudent?.classification}</Descriptions.Item></Descriptions><Table size="small" scroll={{ x: 950 }} rowKey={(r) => `${r.subjectCode}-${r.semesterLabel}-${r.attemptNo}`} dataSource={history} columns={historyColumns} pagination={{ pageSize: 8 }} /></Modal>
    <Modal title="Đổi mật khẩu" open={passwordOpen} forceRender onCancel={()=>setPasswordOpen(false)} onOk={()=>void savePassword()}><Form form={passwordForm} layout="vertical"><Form.Item name="oldPassword" label="Mật khẩu hiện tại" rules={[{required:true}]}><Input.Password autoComplete="current-password" /></Form.Item><Form.Item name="newPassword" label="Mật khẩu mới" rules={[{required:true},{min:8,message:'Mật khẩu mới tối thiểu 8 ký tự.'}]}><Input.Password autoComplete="new-password" /></Form.Item></Form></Modal>
  </div>;
};

export default TeacherPortalPage;
