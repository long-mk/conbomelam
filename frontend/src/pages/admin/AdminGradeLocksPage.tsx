import React, { useCallback, useEffect, useState } from 'react';
import { Alert, Button, Input, Modal, Select, Space, Table, Tag, Typography, message } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { UnlockOutlined } from '@ant-design/icons';
import { academicAdminApi, adminGradeApi, LockedGradeSection } from '../../services/api';

const AdminGradeLocksPage: React.FC = () => {
  const [rows, setRows] = useState<LockedGradeSection[]>([]);
  const [total, setTotal] = useState(0);
  const [limit, setLimit] = useState(0);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);
  const [keyword,setKeyword]=useState('');const [semesterFilter,setSemesterFilter]=useState<number>();
  const [semesters,setSemesters]=useState<{value:number;label:string}[]>([]);
  const [unlockTarget,setUnlockTarget]=useState<LockedGradeSection|null>(null);
  const [reason,setReason]=useState('');
  const [unlocking,setUnlocking]=useState(false);
  const refresh = useCallback(async () => {
    setLoading(true);
    setLoadError(false);
    try { const res = await adminGradeApi.getLockedSections(semesterFilter); setRows(res.sections); setTotal(res.totalMatched); setLimit(res.limit); }
    catch { setRows([]); setTotal(0); setLimit(0); setLoadError(true); }
    finally { setLoading(false); }
  }, [semesterFilter]);
  useEffect(() => { void refresh(); }, [refresh]);
  useEffect(() => {
    let active = true;
    academicAdminApi.semesters()
      .then((list) => { if (active) setSemesters(list.map((s:{semesterId:number;semesterName:string;academicYear:string}) => ({ value: s.semesterId, label: `${s.semesterName} ${s.academicYear}` }))); })
      .catch(() => { if (active) setSemesters([]); });
    return () => { active = false; };
  }, []);
  const openUnlock = (row: LockedGradeSection) => { setUnlockTarget(row); setReason(''); };
  const submitUnlock = async () => {
    if (!unlockTarget) return;
    const note = reason.trim();
    if (!note) { message.warning('Vui lòng nhập lý do mở khóa sổ điểm.'); return; }
    setUnlocking(true);
    try { await adminGradeApi.unlock(unlockTarget.sectionId, note); message.success('Đã mở khóa sổ điểm và ghi lý do vào nhật ký.'); setUnlockTarget(null); await refresh(); }
    catch { /* Axios interceptor hiển thị lỗi máy chủ, giữ form để nhập lại. */ }
    finally { setUnlocking(false); }
  };
  const columns: ColumnsType<LockedGradeSection> = [
    { title: 'Mã lớp HP', dataIndex: 'sectionCode' }, { title: 'Mã học phần', dataIndex: 'subjectCode' },
    { title: 'Tên học phần', dataIndex: 'subjectName' }, { title: 'Giảng viên', dataIndex: 'teacherName' },
    { title: 'Học kỳ', dataIndex: 'semesterLabel' }, { title: 'Trạng thái', render: () => <Tag color="red">Đã khóa</Tag> },
    { title: 'Thao tác', key: 'action', render: (_, row) => <Button danger icon={<UnlockOutlined />} onClick={() => openUnlock(row)}>Mở khóa</Button> },
  ];
  /* Loc theo ky da chay phia server; chi con loc tu khoa o day vi tap du lieu sau loc ky nho */
  const visibleRows=rows.filter(r=>!keyword.trim()||`${r.sectionCode} ${r.subjectCode} ${r.subjectName} ${r.teacherName ?? ''}`.toLocaleLowerCase('vi').includes(keyword.trim().toLocaleLowerCase('vi')));
  return <div><Space style={{ width: '100%', justifyContent: 'space-between', marginBottom: 16 }}><div><Typography.Title level={3} style={{ margin: 0 }}>Quản lý khóa sổ điểm</Typography.Title><Typography.Text type="secondary">Chỉ Quản trị viên được mở khóa; mỗi lần mở khóa bắt buộc nhập lý do và được ghi vào nhật ký hệ thống.</Typography.Text></div><Button onClick={() => void refresh()} loading={loading}>Làm mới</Button></Space>{loadError && <Alert type="error" showIcon message="Không tải được danh sách khóa điểm từ máy chủ. Không thể xác nhận trạng thái hiện tại." style={{ marginBottom: 16 }} />}{!loadError && rows.length < total && <Alert type="warning" showIcon message={`Máy chủ chỉ trả về ${rows.length}/${total} sổ điểm đã khóa (trần ${limit} dòng mỗi lần tải). Hãy lọc theo học kỳ để xem đủ.`} description="Vẫn còn sổ điểm đang khóa nằm ngoài danh sách này; mở khóa từ đây sẽ bỏ sót chúng." style={{ marginBottom: 16 }} />}<Space wrap style={{marginBottom:12}}><Input.Search allowClear value={keyword} onChange={e=>setKeyword(e.target.value)} placeholder="Tìm mã lớp, học phần hoặc giảng viên" style={{width:340}}/><Select allowClear showSearch optionFilterProp="label" value={semesterFilter} onChange={setSemesterFilter} placeholder="Tất cả học kỳ" style={{width:220}} options={semesters}/></Space><Table rowKey="sectionId" columns={columns} dataSource={visibleRows} loading={loading} pagination={{pageSize:10,showSizeChanger:true}} locale={{emptyText:loadError?'Không tải được dữ liệu.':'Không có lớp nào khớp bộ lọc.'}} /><Modal title="Mở khóa sổ điểm" open={!!unlockTarget} onCancel={() => setUnlockTarget(null)} onOk={() => void submitUnlock()} okText="Mở khóa" okButtonProps={{ danger: true, loading: unlocking, disabled: !reason.trim() }} cancelText="Hủy">{unlockTarget && <Space direction="vertical" style={{ width: '100%' }}><Alert type="warning" showIcon message={`Lớp ${unlockTarget.sectionCode} — ${unlockTarget.subjectName}`} description={`Giảng viên ${unlockTarget.teacherName ?? 'chưa rõ'} sẽ có thể sửa điểm lớp này sau khi mở khóa.`} /><Input.TextArea rows={3} maxLength={500} showCount value={reason} onChange={e=>setReason(e.target.value)} placeholder="Lý do mở khóa (bắt buộc, được ghi vào nhật ký hệ thống)" /></Space>}</Modal></div>;
};

export default AdminGradeLocksPage;
