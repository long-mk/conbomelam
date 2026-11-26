import React, { useState, useEffect, useCallback } from 'react';
import { Card, Typography, Select, Input, Button, Table, Tag, Modal, message, Empty, Spin, Alert } from 'antd';
import {
  ReloadOutlined,
  SearchOutlined,
  PlusCircleOutlined,
  CheckCircleOutlined,
  InfoCircleOutlined,
} from '@ant-design/icons';
import { registrationApi, CourseSection, RegistrationPeriod } from '../../services/api';

const { Title, Text } = Typography;

export const CourseRegistrationPage: React.FC = () => {
  const [periods, setPeriods] = useState<RegistrationPeriod[]>([]);
  const [selectedPeriodId, setSelectedPeriodId] = useState<number | null>(null);
  const [sections, setSections] = useState<CourseSection[]>([]);
  const [searchText, setSearchText] = useState('');
  const [loading, setLoading] = useState(false);
  const [periodsLoading, setPeriodsLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);

  // 1. Tải danh sách đợt đăng ký mở
  const loadPeriods = useCallback(async () => {
    setPeriodsLoading(true);
    setLoadError(false);
    try {
      const data = await registrationApi.getPeriods();
      setPeriods(data);
      if (data.length > 0) {
        setSelectedPeriodId(data[0].periodId);
      }
    } catch {
      setPeriods([]);
      setSelectedPeriodId(null);
      setSections([]);
      setLoadError(true);
    } finally {
      setPeriodsLoading(false);
    }
  }, []);

  // 2. Tải danh sách lớp học phần theo đợt
  const loadSections = useCallback(async (periodId: number) => {
    setLoading(true);
    try {
      setLoadError(false);
      const data = await registrationApi.getSections(periodId);
      setSections(data);
    } catch {
      setSections([]);
      setLoadError(true);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadPeriods();
  }, [loadPeriods]);

  useEffect(() => {
    if (selectedPeriodId) {
      loadSections(selectedPeriodId);
    }
  }, [selectedPeriodId, loadSections]);

  const handleRegister = (record: CourseSection) => {
    Modal.confirm({
      title: 'Xác nhận đăng ký học phần',
      icon: <InfoCircleOutlined style={{ color: '#2563eb' }} />,
      content: (
        <div>
          <p>
            Bạn có chắc chắn muốn đăng ký lớp học phần <strong>{record.sectionCode}</strong> -{' '}
            <strong>{record.subjectName}</strong> ({record.credits} tín chỉ)?
          </p>
          <p style={{ color: '#64748b', fontSize: 13, marginTop: 4 }}>
            Lịch học: {record.schedule} | Giảng viên: {record.teacherName}
          </p>
        </div>
      ),
      okText: 'Xác nhận đăng ký',
      cancelText: 'Hủy',
      onOk: async () => {
        try {
          if (!selectedPeriodId) {
            message.error('Chưa chọn đợt đăng ký hợp lệ.');
            return;
          }
          await registrationApi.register(record.sectionId, selectedPeriodId);
          message.success(`Đăng ký thành công lớp học phần ${record.sectionCode}!`);
          if (selectedPeriodId) {
            loadSections(selectedPeriodId);
          }
        } catch (err: unknown) {
          const axiosError = err as { response?: { data?: { message?: string } } };
          const errMsg = axiosError.response?.data?.message || 'Đăng ký học phần thất bại.';
          message.error(errMsg);
        }
      },
    });
  };

  const handleRefresh = () => {
    if (selectedPeriodId) {
      loadSections(selectedPeriodId);
      message.success('Đã làm mới danh sách lớp học phần!');
    }
  };

  const filteredSections = sections.filter((s) => {
    const text = searchText.toLowerCase();
    return (
      s.sectionCode.toLowerCase().includes(text) ||
      s.subjectCode.toLowerCase().includes(text) ||
      s.subjectName.toLowerCase().includes(text) ||
      s.teacherName.toLowerCase().includes(text)
    );
  });

  const columns = [
    {
      title: 'Mã lớp HP',
      dataIndex: 'sectionCode',
      key: 'sectionCode',
      render: (text: string) => <strong style={{ color: '#1e3a8a' }}>{text}</strong>,
    },
    {
      title: 'Mã môn',
      dataIndex: 'subjectCode',
      key: 'subjectCode',
      render: (text: string) => <Tag color="geekblue">{text}</Tag>,
    },
    {
      title: 'Tên học phần',
      dataIndex: 'subjectName',
      key: 'subjectName',
      render: (text: string) => <span style={{ fontWeight: 500 }}>{text}</span>,
    },
    {
      title: 'Tín chỉ',
      dataIndex: 'credits',
      key: 'credits',
      align: 'center' as const,
    },
    {
      title: 'Giảng viên',
      dataIndex: 'teacherName',
      key: 'teacherName',
    },
    {
      title: 'Còn chỗ',
      dataIndex: 'availableSeats',
      key: 'availableSeats',
      align: 'center' as const,
      render: (seats: number) => (
        <span style={{ fontWeight: 600, color: seats <= 5 ? '#ef4444' : '#16a34a' }}>
          {seats}
        </span>
      ),
    },
    {
      title: 'Lịch học',
      dataIndex: 'schedule',
      key: 'schedule',
      render: (schedule: string) => (
        <span style={{ color: schedule === 'Chưa xếp lịch' ? '#94a3b8' : '#1e293b' }}>
          {schedule}
        </span>
      ),
    },
    {
      title: 'Thao tác',
      key: 'actions',
      align: 'center' as const,
      render: (_: unknown, record: CourseSection) => {
        if (record.isRegistered) {
          return (
            <Tag icon={<CheckCircleOutlined />} color="success">
              Đã đăng ký
            </Tag>
          );
        }
        return (
          <Button
            type="primary"
            size="small"
            icon={<PlusCircleOutlined />}
            onClick={() => handleRegister(record)}
            style={{ borderRadius: 4 }}
            disabled={record.availableSeats <= 0}
          >
            {record.availableSeats <= 0 ? 'Hết chỗ' : 'Đăng ký'}
          </Button>
        );
      },
    },
  ];

  return (
    <Card
      style={{
        borderRadius: 12,
        boxShadow: '0 1px 3px rgba(0,0,0,0.06)',
        border: '1px solid #e5e7eb',
      }}
      styles={{ body: { padding: '24px' } }}
    >
      {/* Title Header matching Swing layout */}
      <div style={{ marginBottom: 20 }}>
        <Text
          style={{
            fontSize: 12,
            fontWeight: 700,
            color: '#2563eb',
            letterSpacing: '0.5px',
            textTransform: 'uppercase',
          }}
        >
          CỔNG SINH VIÊN
        </Text>
        <Title
          level={2}
          style={{
            marginTop: 4,
            marginBottom: 6,
            color: '#0f172a',
            fontWeight: 700,
          }}
        >
          Đăng ký học phần
        </Title>
        <Text type="secondary" style={{ fontSize: 13 }}>
          Chỉ các lớp đang mở trong đợt hợp lệ mới được đăng ký. Kiểm tra trước điều kiện tiên quyết và công nợ.
        </Text>
      </div>

      {/* Filter and Action Bar */}
      <div
        style={{
          display: 'flex',
          flexWrap: 'wrap',
          alignItems: 'center',
          gap: 16,
          marginBottom: 20,
          padding: '16px',
          backgroundColor: '#f8fafc',
          borderRadius: 8,
          border: '1px solid #f1f5f9',
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
          <Text strong style={{ fontSize: 13, whiteSpace: 'nowrap' }}>
            Đợt đăng ký:
          </Text>
          {periodsLoading ? (
            <Spin size="small" />
          ) : (
            <Select
              value={selectedPeriodId}
              onChange={(val) => setSelectedPeriodId(val)}
              style={{ minWidth: 440 }}
              options={periods.map((p) => ({
                value: p.periodId,
                label: `${p.periodName} — ${p.semesterLabel} (${p.minCredits}–${p.maxCredits} tín chỉ)`,
              }))}
            />
          )}
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: 8, flex: 1, minWidth: 220 }}>
          <Text strong style={{ fontSize: 13, whiteSpace: 'nowrap' }}>
            Tìm lớp:
          </Text>
          <Input
            placeholder="Tìm theo mã lớp, mã môn, tên môn hoặc GV..."
            prefix={<SearchOutlined style={{ color: '#9ca3af' }} />}
            value={searchText}
            onChange={(e) => setSearchText(e.target.value)}
            allowClear
          />
        </div>

        <Button
          icon={<ReloadOutlined />}
          onClick={handleRefresh}
          loading={loading}
          style={{ borderRadius: 6 }}
        >
          Làm mới danh sách
        </Button>
      </div>

      {loadError && <Alert type="error" showIcon message="Không tải được dữ liệu đăng ký từ máy chủ. Vui lòng kiểm tra kết nối rồi thử làm mới." style={{ marginBottom: 16 }} />}

      {/* Course Sections Table */}
      {!loadError && filteredSections.length === 0 && !loading ? (
        <Empty description="Không có lớp học phần nào đang mở trong đợt này." />
      ) : (
        <Table
          columns={columns}
          dataSource={filteredSections}
          rowKey="sectionId"
          loading={loading}
          pagination={{ pageSize: 8, showTotal: (total) => `Tổng cộng: ${total} lớp học phần` }}
          bordered
        />
      )}
    </Card>
  );
};

export default CourseRegistrationPage;
