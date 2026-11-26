import React, { useCallback, useEffect, useState } from 'react';
import { Alert, Button, Select, Space, Table, Tag, Typography, message } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { CheckOutlined, ReloadOutlined } from '@ant-design/icons';
import { studentNotificationApi, TeacherNotification } from '../../services/api';

const { Title, Text } = Typography;

const formatDateTime = (value?: string | null) => (value ? new Date(value).toLocaleString('vi-VN', { hour12: false }) : '—');

export const StudentNotificationsPage: React.FC = () => {
  const [rows, setRows] = useState<TeacherNotification[]>([]);
  const [status, setStatus] = useState('ALL');
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);

  const load = useCallback(async (filter = status) => {
    setLoading(true);
    setLoadError(false);
    try { setRows(await studentNotificationApi.getNotifications(filter)); }
    catch { setRows([]); setLoadError(true); }
    finally { setLoading(false); }
  }, [status]);

  useEffect(() => { void load(status); }, [load, status]);

  const markOne = async (id: number) => {
    try { await studentNotificationApi.markRead(id); await load(status); }
    catch { /* Axios interceptor hiển thị lỗi máy chủ. */ }
  };

  const markAll = async () => {
    try { const n = await studentNotificationApi.markAllRead(); message.success(`Đã đánh dấu ${n} thông báo đã đọc.`); await load(status); }
    catch { /* Axios interceptor hiển thị lỗi máy chủ. */ }
  };

  const columns: ColumnsType<TeacherNotification> = [
    { title: 'Tiêu đề', dataIndex: 'title', width: 240, render: (t: string) => <Text strong>{t}</Text> },
    { title: 'Nội dung', dataIndex: 'message' },
    { title: 'Kênh', dataIndex: 'channel', width: 100, render: (c: string) => <Tag>{c}</Tag> },
    { title: 'Nhận lúc', dataIndex: 'createdAt', width: 170, render: formatDateTime },
    {
      title: 'Trạng thái', dataIndex: 'status', width: 120,
      render: (s: string) => <Tag color={s === 'UNREAD' ? 'blue' : 'default'}>{s === 'UNREAD' ? 'Chưa đọc' : 'Đã đọc'}</Tag>,
    },
    {
      title: 'Thao tác', key: 'action', width: 120,
      render: (_: unknown, r) => (r.status === 'UNREAD'
        ? <Button size="small" icon={<CheckOutlined />} onClick={() => void markOne(r.notificationId)}>Đã đọc</Button>
        : '—'),
    },
  ];

  return (
    <div>
      <Space style={{ width: '100%', justifyContent: 'space-between', marginBottom: 16 }}>
        <div>
          <Title level={3} style={{ margin: 0 }}>Thông báo của bạn</Title>
          <Text type="secondary">Các thông báo về học phí, đăng ký học phần và kết quả xử lý hồ sơ.</Text>
        </div>
        <Button icon={<ReloadOutlined />} loading={loading} onClick={() => void load(status)}>Làm mới</Button>
      </Space>

      {loadError && <Alert type="error" showIcon message="Không tải được thông báo từ máy chủ." style={{ marginBottom: 16 }} />}

      <Space wrap style={{ marginBottom: 12 }}>
        <Select
          value={status}
          onChange={setStatus}
          style={{ width: 180 }}
          options={[{ value: 'ALL', label: 'Tất cả' }, { value: 'UNREAD', label: 'Chưa đọc' }, { value: 'READ', label: 'Đã đọc' }]}
        />
        <Button onClick={() => void markAll()} disabled={!rows.some(r => r.status === 'UNREAD')}>Đánh dấu tất cả đã đọc</Button>
      </Space>

      <Table<TeacherNotification>
        rowKey="notificationId"
        columns={columns}
        dataSource={rows}
        loading={loading}
        pagination={{ pageSize: 10, showSizeChanger: true }}
        locale={{ emptyText: loadError ? 'Không tải được dữ liệu.' : 'Chưa có thông báo nào.' }}
      />
    </div>
  );
};

export default StudentNotificationsPage;
