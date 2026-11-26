import React, { useState, useEffect, useCallback } from 'react';
import {
  Card,
  Table,
  Typography,
  Tag,
  Button,
  Modal,
  Form,
  Input,
  InputNumber,
  Select,
  message,
  Row,
  Col,
  Statistic,
  Alert,
  Space,
} from 'antd';
import {
  CreditCardOutlined,
  CheckCircleOutlined,
  ClockCircleOutlined,
  ExclamationCircleOutlined,
  DollarOutlined,
  EyeOutlined,
  ReloadOutlined,
} from '@ant-design/icons';
import { tuitionApi, StudentTuition, Receipt, PaymentRequestCreate, PaymentConfig } from '../../services/api';
import ReceiptModal from '../common/ReceiptModal';
import { getPaymentMethodLabel } from '../../utils/paymentMethod';

const { Title, Text } = Typography;

export const TuitionPaymentPage: React.FC = () => {
  const [tuitions, setTuitions] = useState<StudentTuition[]>([]);
  const [receipts, setReceipts] = useState<Receipt[]>([]);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);

  // Modal nộp học phí
  const [payModalVisible, setPayModalVisible] = useState(false);
  const [selectedSemesterId, setSelectedSemesterId] = useState<number | null>(null);
  const [form] = Form.useForm();
  const [submitting, setSubmitting] = useState(false);
  const paymentMethod=Form.useWatch('paymentMethod',form);const paymentAmount=Form.useWatch('amount',form);
  const transferTuition=tuitions.find(item=>item.semesterId===selectedSemesterId);
  const transferMemo=transferTuition?.studentCode?`HP-${transferTuition.studentCode}-${transferTuition.semesterId}`:'';
  const validTransferAmount=Number.isInteger(Number(paymentAmount))&&Number(paymentAmount)>=1000&&Number(paymentAmount)<=(transferTuition?.balance??0);

  // Modal xem biên lai
  const [selectedReceipt, setSelectedReceipt] = useState<Receipt | null>(null);
  const [receiptModalVisible, setReceiptModalVisible] = useState(false);

  // Tai khoan nhan hoc phi doc tu cau hinh backend (app.payment.*), khong hardcode o day.
  const [payConfig, setPayConfig] = useState<PaymentConfig | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError(false);
    try {
      const [tuitionData, receiptData] = await Promise.all([
        tuitionApi.getMyTuition(),
        tuitionApi.getMyReceipts(),
      ]);
      setTuitions(tuitionData);
      setReceipts(receiptData);
    } catch {
      setTuitions([]);
      setReceipts([]);
      setLoadError(true);
    } finally {
      setLoading(false);
    }
    /* Thong tin QR bo sung them, khong phai du lieu that bai cua trang.
       That bai o day khong duoc keo theo trang hoc phi va khong duoc setLoadError. */
    try {
      setPayConfig(await tuitionApi.getPaymentConfig());
    } catch {
      setPayConfig(null);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const totalGross = tuitions.reduce((sum, item) => sum + Number(item.grossAmount || 0), 0);
  const totalPaid = tuitions.reduce((sum, item) => sum + Number(item.paidAmount || 0), 0);
  const totalBalance = tuitions.reduce((sum, item) => sum + Number(item.balance || 0), 0);

  const formatMoney = (val?: number) => {
    if (val === undefined || val === null) return '0 VNĐ';
    return new Intl.NumberFormat('vi-VN').format(val) + ' VNĐ';
  };

  const handleOpenPayModal = (semId?: number) => {
    if (loadError) {
      message.error('Không thể tạo yêu cầu khi chưa tải được công nợ thật. Vui lòng thử làm mới.');
      return;
    }
    form.resetFields();
    const sem = semId ? tuitions.find((t) => t.semesterId === semId) : tuitions.find((t) => t.balance > 0);
    if (sem) {
      setSelectedSemesterId(sem.semesterId);
      form.setFieldsValue({
        semesterId: sem.semesterId,
        amount: sem.balance,
        paymentMethod: 'BANK_TRANSFER',
      });
    }
    setPayModalVisible(true);
  };

  const handleSemesterChange = (semId: number) => {
    setSelectedSemesterId(semId);
    const sem = tuitions.find((t) => t.semesterId === semId);
    if (sem) {
      form.setFieldsValue({ amount: sem.balance });
    }
  };

  const handleSubmitPayment = async (values: PaymentRequestCreate) => {
    if (loadError) {
      message.error('Không thể gửi yêu cầu khi chưa xác nhận được công nợ thật. Vui lòng tải lại dữ liệu.');
      return;
    }
    setSubmitting(true);
    try {
      await tuitionApi.requestPayment(values);
      message.success('Đã tạo yêu cầu thanh toán. Giao dịch đang chờ Phòng Tài vụ đối soát.');
      setPayModalVisible(false);
      loadData();
    } catch (err: unknown) {
      const axiosError = err as { response?: { data?: { message?: string } } };
      message.error(axiosError.response?.data?.message || 'Gửi yêu cầu nộp tiền thất bại.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleViewReceipt = (receipt: Receipt) => {
    setSelectedReceipt(receipt);
    setReceiptModalVisible(true);
  };

  const tuitionColumns = [
    {
      title: 'Học kỳ',
      dataIndex: 'semesterLabel',
      key: 'semesterLabel',
      render: (text: string) => <strong>{text}</strong>,
    },
    {
      title: 'Số tín chỉ',
      dataIndex: 'totalCredits',
      key: 'totalCredits',
      align: 'center' as const,
    },
    {
      title: 'Học phí gốc',
      dataIndex: 'grossAmount',
      key: 'grossAmount',
      align: 'right' as const,
      render: (val: number) => formatMoney(val),
    },
    {
      title: 'Đã nộp',
      dataIndex: 'paidAmount',
      key: 'paidAmount',
      align: 'right' as const,
      render: (val: number) => <span style={{ color: '#16a34a', fontWeight: 600 }}>{formatMoney(val)}</span>,
    },
    {
      title: 'Dư nợ còn lại',
      dataIndex: 'balance',
      key: 'balance',
      align: 'right' as const,
      render: (val: number) => (
        <span style={{ color: val > 0 ? '#dc2626' : '#16a34a', fontWeight: 700 }}>
          {formatMoney(val)}
        </span>
      ),
    },
    {
      title: 'Trạng thái',
      dataIndex: 'tuitionStatus',
      key: 'tuitionStatus',
      align: 'center' as const,
      render: (_: string, record: StudentTuition) => {
        if (record.balance <= 0) {
          return <Tag color="success" icon={<CheckCircleOutlined />}>Hoàn thành</Tag>;
        }
        if (record.paidAmount > 0) {
          return <Tag color="processing">Đã nộp 1 phần</Tag>;
        }
        return <Tag color="error">Chưa nộp</Tag>;
      },
    },
    {
      title: 'Thao tác',
      key: 'action',
      align: 'center' as const,
      render: (_: unknown, record: StudentTuition) =>
        record.balance > 0 ? (
          <Button
            type="primary"
            size="small"
            icon={<DollarOutlined />}
            onClick={() => handleOpenPayModal(record.semesterId)}
          >
            Nộp tiền
          </Button>
        ) : (
          <Text type="secondary" style={{ fontSize: 13 }}>Đã hoàn tất</Text>
        ),
    },
  ];

  const receiptColumns = [
    {
      title: 'Mã số biên lai',
      dataIndex: 'receiptCode',
      key: 'receiptCode',
      render: (code: string) => <strong style={{ color: '#2563eb' }}>{code}</strong>,
    },
    {
      title: 'Học kỳ',
      dataIndex: 'semesterLabel',
      key: 'semesterLabel',
    },
    {
      title: 'Số tiền thanh toán',
      dataIndex: 'amountPaid',
      key: 'amountPaid',
      align: 'right' as const,
      render: (val: number) => <span style={{ fontWeight: 600, color: '#16a34a' }}>{formatMoney(val)}</span>,
    },
    {
      title: 'Phương thức',
      dataIndex: 'paymentMethod',
      key: 'paymentMethod',
      align: 'center' as const,
      render: (method: string) => <Tag color={method === 'CASH' ? 'green' : 'blue'}>{getPaymentMethodLabel(method)}</Tag>,
    },
    {
      title: 'Thời gian',
      dataIndex: 'paymentDate',
      key: 'paymentDate',
      render: (dt: string) => (dt ? new Date(dt).toLocaleString('vi-VN') : '—'),
    },
    {
      title: 'Trạng thái',
      dataIndex: 'paymentStatus',
      key: 'paymentStatus',
      align: 'center' as const,
      render: (st: string) => {
        if (st === 'SUCCESS') return <Tag color="success" icon={<CheckCircleOutlined />}>Đã duyệt</Tag>;
        if (st === 'PENDING') return <Tag color="warning" icon={<ClockCircleOutlined />}>Chờ duyệt</Tag>;
        if (st === 'REJECTED') return <Tag color="error">Bị từ chối</Tag>;
        return <Tag>{st}</Tag>;
      },
    },
    {
      title: 'Chi tiết',
      key: 'view',
      align: 'center' as const,
      render: (_: unknown, record: Receipt) => (
        <Button size="small" icon={<EyeOutlined />} onClick={() => handleViewReceipt(record)}>
          Xem phiếu
        </Button>
      ),
    },
  ];

  return (
    <div>
      {loadError && <Alert type="error" showIcon message="Không tải được công nợ và biên lai từ máy chủ. Số liệu và yêu cầu thanh toán đang tạm thời không khả dụng." style={{ marginBottom: 16 }} />}
      {/* Thẻ thống kê tài chính */}
      <Row gutter={[16, 16]} style={{ marginBottom: 20 }}>
        <Col xs={24} sm={8}>
          <Card variant="borderless" style={{ borderRadius: 10, boxShadow: '0 1px 3px rgba(0,0,0,0.06)' }}>
            <Statistic
              title="Tổng học phí phát sinh"
              value={formatMoney(totalGross)}
              prefix={<CreditCardOutlined style={{ color: '#2563eb' }} />}
              valueStyle={{ color: '#1e3a8a', fontWeight: 700 }}
            />
          </Card>
        </Col>
        <Col xs={24} sm={8}>
          <Card variant="borderless" style={{ borderRadius: 10, boxShadow: '0 1px 3px rgba(0,0,0,0.06)' }}>
            <Statistic
              title="Số tiền đã thanh toán"
              value={formatMoney(totalPaid)}
              prefix={<CheckCircleOutlined style={{ color: '#16a34a' }} />}
              valueStyle={{ color: '#16a34a', fontWeight: 700 }}
            />
          </Card>
        </Col>
        <Col xs={24} sm={8}>
          <Card variant="borderless" style={{ borderRadius: 10, boxShadow: '0 1px 3px rgba(0,0,0,0.06)' }}>
            <Statistic
              title="Dư nợ học phí hiện tại"
              value={formatMoney(totalBalance)}
              prefix={<DollarOutlined style={{ color: totalBalance > 0 ? '#dc2626' : '#16a34a' }} />}
              valueStyle={{ color: totalBalance > 0 ? '#dc2626' : '#16a34a', fontWeight: 700 }}
            />
          </Card>
        </Col>
      </Row>

      {!loadError && totalBalance > 0 ? (
        <Alert
          message="Thông báo công nợ học phí"
          description={`Bạn đang còn dư nợ ${formatMoney(totalBalance)}. Vui lòng thanh toán trước hạn để tránh bị tạm khóa quyền đăng ký học phần đợt tiếp theo.`}
          type="warning"
          showIcon
          icon={<ExclamationCircleOutlined />}
          style={{ marginBottom: 20, borderRadius: 8 }}
          action={
            <Button type="primary" onClick={() => handleOpenPayModal()}>
              Nộp học phí ngay
            </Button>
          }
        />
      ) : !loadError && tuitions.length > 0 ? (
        <Alert
          message="Bạn đã hoàn tất học phí"
          description="Hệ thống ghi nhận bạn đã hoàn thành đầy đủ học phí các học kỳ. Quyền đăng ký môn học và tra cứu kết quả của bạn đang hoạt động bình thường."
          type="success"
          showIcon
          style={{ marginBottom: 20, borderRadius: 8 }}
        />
      ) : !loadError ? (
        <Alert
          message="Chưa có công nợ học phí"
          description="Hiện chưa có khoản học phí nào được ghi nhận cho tài khoản này."
          type="info"
          showIcon
          style={{ marginBottom: 20, borderRadius: 8 }}
        />
      ) : null}

      {/* Bảng công nợ các học kỳ */}
      <Card
        style={{ borderRadius: 12, border: '1px solid #e5e7eb', marginBottom: 25 }}
        title={
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <div>
              <Title level={4} style={{ margin: 0, color: '#0f172a' }}>
                Chi tiết học phí theo học kỳ
              </Title>
              <Text type="secondary" style={{ fontSize: 13 }}>
                Biểu phí tự động tính theo định mức tín chỉ và môn học đăng ký
              </Text>
            </div>
            <Button icon={<ReloadOutlined />} onClick={loadData} loading={loading}>
              Làm mới
            </Button>
          </div>
        }
      >
        <Table
          columns={tuitionColumns}
          dataSource={tuitions}
          rowKey="tuitionId"
          loading={loading}
          pagination={false}
          bordered
        />
      </Card>

      {/* Bảng lịch sử biên lai */}
      <Card
        style={{ borderRadius: 12, border: '1px solid #e5e7eb' }}
        title={
          <Title level={4} style={{ margin: 0, color: '#0f172a' }}>
            Lịch sử giao dịch & Biên lai điện tử
          </Title>
        }
      >
        <Table
          columns={receiptColumns}
          dataSource={receipts}
          rowKey="receiptId"
          loading={loading}
          pagination={{ pageSize: 5 }}
          bordered
        />
      </Card>

      {/* Modal nộp học phí */}
      <Modal
        title="Lập yêu cầu nộp học phí"
        open={payModalVisible}
        onCancel={() => setPayModalVisible(false)}
        footer={null}
        width={550}
      >
        <Form form={form} layout="vertical" onFinish={handleSubmitPayment}>
          <Form.Item
            name="semesterId"
            label="Học kỳ cần thanh toán"
            rules={[{ required: true, message: 'Vui lòng chọn học kỳ' }]}
          >
            <Select onChange={handleSemesterChange}>
              {tuitions.map((t) => (
                <Select.Option key={t.semesterId} value={t.semesterId}>
                  {t.semesterLabel} (Dư nợ: {formatMoney(t.balance)})
                </Select.Option>
              ))}
            </Select>
          </Form.Item>

          <Form.Item
            name="amount"
            label="Số tiền nộp (VNĐ)"
            rules={[
              { required: true, message: 'Vui lòng nhập số tiền nộp' },
              {
                validator: async (_, value) => {
                  const sem = tuitions.find((t) => t.semesterId === selectedSemesterId);
                  if (sem && value > sem.balance) {
                    return Promise.reject(new Error(`Số tiền không được vượt quá dư nợ (${formatMoney(sem.balance)})`));
                  }
                  if (value < 1000) {
                    return Promise.reject(new Error('Số tiền nộp tối thiểu là 1,000 VNĐ'));
                  }
                  if (!Number.isInteger(Number(value))) {
                    return Promise.reject(new Error('Số tiền chuyển khoản phải là số nguyên VNĐ'));
                  }
                },
              },
            ]}
          >
            <InputNumber
              style={{ width: '100%' }}
              formatter={(val) => `${val}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',')}
              parser={(val) => Number((val || '').replace(/\$\s?|(,*)/g, ''))}
              placeholder="Nhập số tiền nộp"
            />
          </Form.Item>

          <Form.Item
            name="paymentMethod"
            label="Phương thức thanh toán"
            rules={[{ required: true, message: 'Chọn phương thức thanh toán' }]}
          >
            <Select>
              <Select.Option value="BANK_TRANSFER">Chuyển khoản Ngân hàng (Ủy nhiệm chi / Internet Banking)</Select.Option>
              <Select.Option value="CASH">Nộp tiền mặt tại quầy Tài vụ</Select.Option>
            </Select>
          </Form.Item>

          {paymentMethod === 'BANK_TRANSFER' && (
            <Card size="small" style={{ marginBottom: 16, textAlign: 'center' }} title="Quét QR để chuyển khoản">
              {payConfig ? (
                <>
                  <img
                    src={payConfig.qrUrl}
                    alt={`Mã QR nhận tiền ${payConfig.bankName || 'do nhà trường cung cấp'}`}
                    width={200}
                    style={{ display: 'block', margin: '0 auto 12px' }}
                  />
                  {(payConfig.bankName || payConfig.accountNumber || payConfig.accountHolder) && (
                    <div style={{ marginBottom: 8 }}>
                      {payConfig.bankName && <div>Ngân hàng: <strong>{payConfig.bankName}</strong></div>}
                      {payConfig.accountNumber && <div>Số tài khoản: <Text copyable>{payConfig.accountNumber}</Text></div>}
                      {payConfig.accountHolder && <div>Chủ tài khoản: <strong>{payConfig.accountHolder}</strong></div>}
                    </div>
                  )}
                </>
              ) : (
                <Alert
                  type="warning"
                  showIcon
                  message="Chưa tải được mã QR và tài khoản nhận học phí."
                  description="Vui lòng tải lại trang hoặc liên hệ Phòng Tài vụ để lấy thông tin chuyển khoản."
                  style={{ textAlign: 'left' }}
                />
              )}
              {transferTuition && transferMemo ? (
                <div style={{ lineHeight: 1.8 }}>
                  <div><strong>{transferTuition.studentCode} — {transferTuition.studentName}</strong></div>
                  <div>Nội dung chuyển khoản: <Text copyable>{transferMemo}</Text></div>
                  <div>Số tiền: <strong>{validTransferAmount ? formatMoney(Number(paymentAmount)) : '—'}</strong></div>
                  <Text type="secondary" style={{ display: 'block', marginTop: 4 }}>
                    QR là mã nhận tiền cố định. Sau khi quét, vui lòng nhập nội dung và số tiền ở trên; mã biên lai được tạo sau khi gửi yêu cầu.
                  </Text>
                </div>
              ) : (
                <Alert type="info" showIcon message="Chọn học kỳ còn dư nợ để xem thông tin chuyển khoản." />
              )}
            </Card>
          )}

          {/* Chỉ tạo yêu cầu; cán bộ tài vụ đối soát thủ công trước khi ghi nhận thu. */}
          <div
            style={{
              padding: '12px 14px',
              background: '#eff6ff',
              borderRadius: 8,
              border: '1px solid #bfdbfe',
              marginBottom: 16,
              fontSize: 13,
            }}
          >
            <div style={{ fontWeight: 600, color: '#1e40af', marginBottom: 4 }}>
              Hướng dẫn thanh toán:
            </div>
            <div>Vui lòng sử dụng thông tin tài khoản do nhà trường công bố qua kênh chính thức. Sau khi chuyển khoản hoặc nộp tại quầy, nhập mã tham chiếu (nếu có). Yêu cầu chỉ được ghi nhận vào công nợ sau khi cán bộ tài vụ xác thực.</div>
          </div>

          <Form.Item name="referenceCode" label="Mã giao dịch / Mã tham chiếu (nếu có)">
            <Input placeholder="Nhập mã do ngân hàng hoặc quầy thu cung cấp" />
          </Form.Item>

          <Form.Item name="note" label="Ghi chú thêm">
            <Input.TextArea rows={2} placeholder="Nhập ghi chú (nếu có)" />
          </Form.Item>

          <Form.Item style={{ marginBottom: 0, textAlign: 'right' }}>
            <Space>
              <Button onClick={() => setPayModalVisible(false)}>Hủy</Button>
              <Button type="primary" htmlType="submit" loading={submitting}>
                Gửi yêu cầu thanh toán
              </Button>
            </Space>
          </Form.Item>
        </Form>
      </Modal>

      {/* Modal xem / in biên lai điện tử */}
      <ReceiptModal
        visible={receiptModalVisible}
        receipt={selectedReceipt}
        onClose={() => setReceiptModalVisible(false)}
      />
    </div>
  );
};

export default TuitionPaymentPage;
