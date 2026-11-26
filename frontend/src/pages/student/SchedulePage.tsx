import React, { useState, useEffect, useCallback } from 'react';
import { Card, Table, Typography, Tag, Button, Empty, Alert } from 'antd';
import { CalendarOutlined, ReloadOutlined } from '@ant-design/icons';
import { registrationApi, ScheduleItem } from '../../services/api';

const { Title, Text } = Typography;

export const SchedulePage: React.FC = () => {
  const [schedule, setSchedule] = useState<ScheduleItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError(false);
    try {
      const data = await registrationApi.getTimetable();
      setSchedule(data);
    } catch {
      setSchedule([]);
      setLoadError(true);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const getDayLabel = (day: number) => {
    if (day === 8) return 'Chủ Nhật';
    return `Thứ ${day}`;
  };

  const columns = [
    {
      title: 'Thứ',
      dataIndex: 'dayOfWeek',
      key: 'dayOfWeek',
      render: (day: number) => (
        <Tag color="blue" style={{ fontWeight: 600, fontSize: 13, padding: '2px 8px' }}>
          {getDayLabel(day)}
        </Tag>
      ),
      sorter: (a: ScheduleItem, b: ScheduleItem) => a.dayOfWeek - b.dayOfWeek,
      defaultSortOrder: 'ascend' as const,
    },
    {
      title: 'Tiết học',
      key: 'periods',
      render: (_: unknown, r: ScheduleItem) => (
        <strong style={{ color: '#1e3a8a' }}>
          Tiết {r.startPeriod} – {r.endPeriod}
        </strong>
      ),
    },
    {
      title: 'Mã môn',
      dataIndex: 'subjectCode',
      key: 'subjectCode',
      render: (code: string) => <Tag color="geekblue">{code}</Tag>,
    },
    {
      title: 'Tên học phần',
      dataIndex: 'subjectName',
      key: 'subjectName',
      render: (name: string) => <span style={{ fontWeight: 500 }}>{name}</span>,
    },
    {
      title: 'Lớp HP',
      dataIndex: 'sectionCode',
      key: 'sectionCode',
    },
    {
      title: 'Phòng học',
      dataIndex: 'roomCode',
      key: 'roomCode',
      render: (room: string) => (
        <Tag color="cyan" style={{ fontWeight: 600 }}>
          {room}
        </Tag>
      ),
    },
    {
      title: 'Giảng viên',
      dataIndex: 'teacherName',
      key: 'teacherName',
    },
    {
      title: 'Tuần học',
      key: 'weeks',
      render: (_: unknown, r: ScheduleItem) => (
        <span>
          Tuần {r.startWeek} – {r.endWeek} ({r.weekPattern === 'ALL' ? 'Tất cả các tuần' : r.weekPattern})
        </span>
      ),
    },
  ];

  return (
    <Card
      style={{ borderRadius: 12, border: '1px solid #e5e7eb' }}
      title={
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <div>
            <Title level={4} style={{ margin: 0, color: '#0f172a' }}>
              <CalendarOutlined style={{ marginRight: 8, color: '#2563eb' }} />
              Thời khóa biểu sinh viên
            </Title>
            <Text type="secondary" style={{ fontSize: 13 }}>
              Lịch học trong các học kỳ bạn đã đăng ký
            </Text>
          </div>
          <Button icon={<ReloadOutlined />} onClick={loadData} loading={loading}>
            Làm mới
          </Button>
        </div>
      }
    >
      {loadError && <Alert type="error" showIcon message="Không tải được thời khóa biểu từ máy chủ. Vui lòng thử làm mới." style={{ marginBottom: 16 }} />}
      {schedule.length === 0 && !loading ? (
        !loadError && <Empty description="Bạn chưa có lịch học nào." />
      ) : (
        <Table
          columns={columns}
          dataSource={schedule}
          rowKey={(r) => `${r.sectionCode}_${r.dayOfWeek}_${r.startPeriod}`}
          loading={loading}
          pagination={false}
          bordered
        />
      )}
    </Card>
  );
};

export default SchedulePage;
