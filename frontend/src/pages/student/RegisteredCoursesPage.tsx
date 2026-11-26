import React, { useState, useEffect, useCallback } from 'react';
import { Card, Table, Typography, Tag, Button, Modal, message, Row, Col, Statistic, Space, Empty, Spin, Alert, Input } from 'antd';
import { BookOutlined, CheckCircleOutlined, DeleteOutlined, ReloadOutlined, SwapOutlined } from '@ant-design/icons';
import { registrationApi, Enrollment, CourseSection } from '../../services/api';

const { Title, Text } = Typography;

export const RegisteredCoursesPage: React.FC = () => {
  const [courses, setCourses] = useState<Enrollment[]>([]);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);

  // State cho Modal Đổi lớp học phần
  const [switchModalVisible, setSwitchModalVisible] = useState(false);
  const [selectedEnrollment, setSelectedEnrollment] = useState<Enrollment | null>(null);
  const [alternatives, setAlternatives] = useState<CourseSection[]>([]);
  const [loadingAlternatives, setLoadingAlternatives] = useState(false);
  const [switching, setSwitching] = useState(false);

  // State cho Modal hủy học phần (lý do hiển thị bắt buộc, đi vào REGISTRATION_AUDIT_LOG)
  const [cancelTarget, setCancelTarget] = useState<Enrollment | null>(null);
  const [cancelReason, setCancelReason] = useState('');
  const [cancelling, setCancelling] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError(false);
    try {
      const data = await registrationApi.getMyCourses();
      setCourses(data);
    } catch {
      setCourses([]);
      setLoadError(true);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const openCancel = (record: Enrollment) => { setCancelTarget(record); setCancelReason(''); };

  const submitCancel = async () => {
    if (!cancelTarget) return;
    const reason = cancelReason.trim();
    if (!reason) { message.warning('Vui lòng nhập lý do hủy học phần.'); return; }
    setCancelling(true);
    try {
      await registrationApi.cancel(cancelTarget.enrollmentId, reason);
      message.success(`Đã hủy thành công môn ${cancelTarget.subjectName}`);
      setCancelTarget(null);
      loadData();
    } catch (err: unknown) {
      const axiosError = err as { response?: { data?: { message?: string } } };
      const errMsg = axiosError.response?.data?.message || 'Không thể hủy học phần.';
      message.error(errMsg);
    } finally {
      setCancelling(false);
    }
  };

  const handleOpenSwitchModal = async (record: Enrollment) => {
    setSelectedEnrollment(record);
    setSwitchModalVisible(true);
    setLoadingAlternatives(true);
    try {
      const altSections = await registrationApi.getAlternativeSections(record.enrollmentId);
      setAlternatives(altSections);
    } catch (err: unknown) {
      const axiosError = err as { response?: { data?: { message?: string } } };
      message.error(axiosError.response?.data?.message || 'Không thể tải danh sách lớp thay thế.');
      setAlternatives([]);
    } finally {
      setLoadingAlternatives(false);
    }
  };

  const handleConfirmSwitch = (newSection: CourseSection) => {
    if (!selectedEnrollment) return;
    Modal.confirm({
      title: 'Xác nhận đổi lớp học phần',
      content: (
        <div>
          <p>
            Bạn đang chuyển từ lớp <strong>{selectedEnrollment.sectionCode}</strong> sang lớp{' '}
            <strong style={{ color: '#2563eb' }}>{newSection.sectionCode}</strong>?
          </p>
          <p>
            • Giảng viên: {newSection.teacherName}
            <br />
            • Lịch học: {newSection.schedule}
            <br />• Số chỗ còn: {newSection.availableSeats}
          </p>
          <p style={{ color: '#059669', fontSize: 13 }}>
            <em>Giao dịch đổi lớp có tính nguyên tử: nếu lớp mới trùng lịch hoặc hết chỗ, hệ thống sẽ giữ nguyên lớp cũ của bạn.</em>
          </p>
        </div>
      ),
      okText: 'Xác nhận đổi lớp',
      cancelText: 'Hủy bỏ',
      onOk: async () => {
        setSwitching(true);
        try {
          await registrationApi.changeSection(selectedEnrollment.enrollmentId, newSection.sectionId);
          message.success(`Đổi sang lớp ${newSection.sectionCode} thành công!`);
          setSwitchModalVisible(false);
          loadData();
        } catch (err: unknown) {
          const axiosError = err as { response?: { data?: { message?: string } } };
          message.error(axiosError.response?.data?.message || 'Đổi lớp học phần thất bại.');
        } finally {
          setSwitching(false);
        }
      },
    });
  };

  const totalCredits = courses.reduce((sum, item) => sum + Number(item.credits || 0), 0);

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
      title: 'Số tín chỉ',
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
      title: 'Học kỳ',
      dataIndex: 'semesterLabel',
      key: 'semesterLabel',
    },
    {
      title: 'Trạng thái',
      dataIndex: 'enrollmentStatus',
      key: 'enrollmentStatus',
      align: 'center' as const,
      render: (status: string) => (
        <Tag color="success" icon={<CheckCircleOutlined />}>
          {status === 'CONFIRMED' || status === 'ACTIVE' || status === 'ENROLLED' ? 'Đã đăng ký' : status}
        </Tag>
      ),
    },
    {
      title: 'Thao tác',
      key: 'action',
      align: 'center' as const,
      render: (_: unknown, record: Enrollment) => (
        <Space size="small">
          <Button
            size="small"
            icon={<SwapOutlined />}
            onClick={() => handleOpenSwitchModal(record)}
            style={{ color: '#2563eb', borderColor: '#93c5fd' }}
          >
            Đổi lớp
          </Button>
          <Button
            danger
            size="small"
            icon={<DeleteOutlined />}
                  onClick={() => openCancel(record)}
          >
            Hủy môn
          </Button>
        </Space>
      ),
    },
  ];

  const altColumns = [
    {
      title: 'Mã lớp HP',
      dataIndex: 'sectionCode',
      key: 'sectionCode',
      render: (text: string) => <strong style={{ color: '#2563eb' }}>{text}</strong>,
    },
    {
      title: 'Giảng viên',
      dataIndex: 'teacherName',
      key: 'teacherName',
    },
    {
      title: 'Số chỗ còn',
      dataIndex: 'availableSeats',
      key: 'availableSeats',
      align: 'center' as const,
      render: (seats: number) => (
        <Tag color={seats > 5 ? 'blue' : 'warning'}>Còn {seats} chỗ</Tag>
      ),
    },
    {
      title: 'Lịch học & Phòng',
      dataIndex: 'schedule',
      key: 'schedule',
      render: (sch: string) => <span style={{ fontSize: 13 }}>{sch}</span>,
    },
    {
      title: 'Hành động',
      key: 'action',
      align: 'center' as const,
      render: (_: unknown, sec: CourseSection) => (
        <Button
          type="primary"
          size="small"
          disabled={sec.availableSeats <= 0 || switching}
          onClick={() => handleConfirmSwitch(sec)}
        >
          Chọn đổi
        </Button>
      ),
    },
  ];

  return (
    <div>
      {loadError && <Alert type="error" showIcon message="Không tải được danh sách học phần từ máy chủ. Thao tác hủy/đổi lớp tạm thời không khả dụng." style={{ marginBottom: 16 }} />}
      <Row gutter={[16, 16]} style={{ marginBottom: 20 }}>
        <Col xs={24} sm={12}>
          <Card variant="borderless" style={{ borderRadius: 10, boxShadow: '0 1px 3px rgba(0,0,0,0.06)' }}>
            <Statistic
              title="Tổng số học phần đã đăng ký"
              value={courses.length}
              suffix="môn học"
              prefix={<BookOutlined style={{ color: '#2563eb' }} />}
              valueStyle={{ color: '#1e3a8a', fontWeight: 700 }}
            />
          </Card>
        </Col>
        <Col xs={24} sm={12}>
          <Card variant="borderless" style={{ borderRadius: 10, boxShadow: '0 1px 3px rgba(0,0,0,0.06)' }}>
            <Statistic
              title="Tổng số tín chỉ học kỳ này"
              value={totalCredits}
              suffix="tín chỉ"
              prefix={<CheckCircleOutlined style={{ color: '#16a34a' }} />}
              valueStyle={{ color: '#16a34a', fontWeight: 700 }}
            />
          </Card>
        </Col>
      </Row>

      <Card
        style={{ borderRadius: 12, border: '1px solid #e5e7eb' }}
        title={
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <div>
              <Title level={4} style={{ margin: 0, color: '#0f172a' }}>
                Danh sách học phần đã đăng ký
              </Title>
              <Text type="secondary" style={{ fontSize: 13 }}>
                Các môn học đang có hiệu lực trong học kỳ hiện tại (hỗ trợ đổi lớp và hủy môn an toàn)
              </Text>
            </div>
            <Button icon={<ReloadOutlined />} onClick={loadData} loading={loading}>
              Làm mới
            </Button>
          </div>
        }
      >
        <Table
          columns={columns}
          dataSource={courses}
          rowKey="enrollmentId"
          loading={loading}
          pagination={false}
          bordered
        />
      </Card>

      {/* Modal Đổi lớp học phần */}
      <Modal
        title={
          selectedEnrollment
            ? `Đổi lớp học phần: ${selectedEnrollment.subjectCode} - ${selectedEnrollment.subjectName}`
            : 'Đổi lớp học phần'
        }
        open={switchModalVisible}
        onCancel={() => setSwitchModalVisible(false)}
        footer={[
          <Button key="close" onClick={() => setSwitchModalVisible(false)}>
            Đóng
          </Button>,
        ]}
        width={750}
      >
        {selectedEnrollment && (
          <div style={{ marginBottom: 16, padding: '10px 14px', background: '#f8fafc', borderRadius: 8, border: '1px solid #e2e8f0' }}>
            <Text type="secondary">Lớp hiện tại bạn đang học: </Text>
            <strong>{selectedEnrollment.sectionCode}</strong> | Giảng viên:{' '}
            <strong>{selectedEnrollment.teacherName}</strong>
          </div>
        )}

        {loadingAlternatives ? (
          <div style={{ textAlign: 'center', padding: 30 }}>
            <Spin tip="Đang tìm các lớp học phần thay thế khả dụng..." />
          </div>
        ) : alternatives.length === 0 ? (
          <Empty description="Hiện tại không có lớp học phần nào khác của môn học này đang mở hoặc còn chỗ." />
        ) : (
          <Table
            columns={altColumns}
            dataSource={alternatives}
            rowKey="sectionId"
            pagination={false}
            size="small"
            bordered
          />
        )}
      </Modal>

      <Modal
        title="Hủy đăng ký học phần"
        open={!!cancelTarget}
        onCancel={() => setCancelTarget(null)}
        onOk={() => void submitCancel()}
        okText="Xác nhận hủy"
        okButtonProps={{ danger: true, loading: cancelling, disabled: !cancelReason.trim() }}
        cancelText="Đóng"
      >
        {cancelTarget && (
          <Space direction="vertical" style={{ width: '100%' }}>
            <Text>
              Hủy môn <strong>{cancelTarget.subjectName}</strong> ({cancelTarget.sectionCode}) — học phí tương ứng sẽ được điều chỉnh tự động.
            </Text>
            <Input.TextArea
              rows={3}
              maxLength={500}
              showCount
              value={cancelReason}
              onChange={(e) => setCancelReason(e.target.value)}
              placeholder="Lý do hủy (bắt buộc, được lưu vào nhật ký để đối chiếu khi khiếu nại)"
            />
          </Space>
        )}
      </Modal>
    </div>
  );
};

export default RegisteredCoursesPage;
