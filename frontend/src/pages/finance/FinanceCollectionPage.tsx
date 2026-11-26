import React, { useState, useEffect, useCallback, useRef } from 'react';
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
  Tabs,
  Space,
  Popconfirm,
  Alert,
} from 'antd';
import {
  CheckOutlined,
  CloseOutlined,
  DollarOutlined,
  ReloadOutlined,
  EyeOutlined,
  CreditCardOutlined,
  FileDoneOutlined,
} from '@ant-design/icons';
import FinanceReceiptsPage from './FinanceReceiptsPage';
import { financeApi, Receipt, DirectPaymentRequest, DebtReportItem, FinanceSemester } from '../../services/api';
import ReceiptModal from '../common/ReceiptModal';
import { getPaymentMethodCategory, getPaymentMethodLabel, PAYMENT_METHOD_FILTER_OPTIONS } from '../../utils/paymentMethod';

const { Title, Text } = Typography;

export const FinanceCollectionPage: React.FC = () => {
  const [pendingList, setPendingList] = useState<Receipt[]>([]);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);
  const [pendingKeyword,setPendingKeyword]=useState('');const [pendingMethod,setPendingMethod]=useState<string>();

  // Modal từ chối giao dịch
  const [rejectModalVisible, setRejectModalVisible] = useState(false);
  const [rejectReceiptId, setRejectReceiptId] = useState<number | null>(null);
  const [rejectReason, setRejectReason] = useState('');
  const [processing, setProcessing] = useState(false);

  // Form thu tiền trực tiếp
  const [directForm] = Form.useForm();
  const [directSubmitting, setDirectSubmitting] = useState(false);
  const [semesters, setSemesters] = useState<FinanceSemester[]>([]);
  const [debtCandidates, setDebtCandidates] = useState<DebtReportItem[]>([]);
  const [studentSearchLoading, setStudentSearchLoading] = useState(false);
  const selectedSemesterId = Form.useWatch('semesterId', directForm);
  const selectedStudentId = Form.useWatch('studentId', directForm);

  // Form điều chỉnh giảm tiền đã thu (hoàn/bù trừ ngoài hệ thống, không VOID biên lai)
  const [adjustForm] = Form.useForm();
  const [adjustSubmitting, setAdjustSubmitting] = useState(false);
  const [adjustCandidates, setAdjustCandidates] = useState<DebtReportItem[]>([]);
  const [adjustSearchLoading, setAdjustSearchLoading] = useState(false);
  const selectedAdjustSemesterId = Form.useWatch('semesterId', adjustForm);
  const selectedAdjustStudentId = Form.useWatch('studentId', adjustForm);
  const selectedAdjustPaid = adjustCandidates.find((c) => c.studentId === selectedAdjustStudentId)?.paidAmount;
  const selectedStudentDebt = debtCandidates.find((candidate) => candidate.studentId === selectedStudentId)?.debtAmount;

  // Modal xem biên lai
  const [selectedReceipt, setSelectedReceipt] = useState<Receipt | null>(null);
  const [receiptModalVisible, setReceiptModalVisible] = useState(false);

  const loadPending = useCallback(async () => {
    setLoading(true);
    setLoadError(false);
    try {
      const data = await financeApi.getPendingVerifications();
      setPendingList(data);
    } catch {
      setPendingList([]);
      setLoadError(true);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadPending();
  }, [loadPending]);

  useEffect(() => {
    financeApi.getSemesters().then(setSemesters).catch(() => message.error('Không tải được danh sách học kỳ.'));
  }, []);

  const searchStudentsWithDebt = async (keyword: string) => {
    const trimmed = keyword.trim();
    if (!selectedSemesterId || trimmed.length < 2) {
      setDebtCandidates([]);
      return;
    }
    setStudentSearchLoading(true);
    try {
      setDebtCandidates(await financeApi.getDebtReport(Number(selectedSemesterId), trimmed, 'DEBT'));
    } catch {
      setDebtCandidates([]);
      message.error('Không tra cứu được sinh viên còn nợ trong học kỳ này.');
    } finally {
      setStudentSearchLoading(false);
    }
  };
  const searchStudentsPaid = async (keyword: string) => {
    const trimmed = keyword.trim();
    if (!selectedAdjustSemesterId || trimmed.length < 2) {
      setAdjustCandidates([]);
      return;
    }
    setAdjustSearchLoading(true);
    try {
      const rows = await financeApi.getDebtReport(Number(selectedAdjustSemesterId), trimmed, 'ALL');
      setAdjustCandidates(rows.filter((r) => (r.paidAmount ?? 0) > 0));
    } catch {
      setAdjustCandidates([]);
      message.error('Không tra cứu được sinh viên đã nộp tiền trong học kỳ này.');
    } finally {
      setAdjustSearchLoading(false);
    }
  };

  /* Debounce ~300ms cho cả hai ô tìm sinh viên: gõ nhanh từng ký tự không gửi chuỗi
     request chồng nhau, tránh kết quả của từ khóa cũ về sau và ghi đè kết quả mới (race dropdown). */
  const debtSearchTimer = useRef<number | undefined>(undefined);
  const adjustSearchTimer = useRef<number | undefined>(undefined);
  const onDebtSearch = (keyword: string) => {
    window.clearTimeout(debtSearchTimer.current);
    debtSearchTimer.current = window.setTimeout(() => searchStudentsWithDebt(keyword), 300);
  };
  const onAdjustSearch = (keyword: string) => {
    window.clearTimeout(adjustSearchTimer.current);
    adjustSearchTimer.current = window.setTimeout(() => searchStudentsPaid(keyword), 300);
  };
  useEffect(() => () => {
    window.clearTimeout(debtSearchTimer.current);
    window.clearTimeout(adjustSearchTimer.current);
  }, []);

  const handleAdjustSubmit = async (values: { studentId: number; semesterId: number; amount: number; reason: string }) => {
    setAdjustSubmitting(true);
    try {
      await financeApi.adjustPaidAmount(values);
      message.success('Đã điều chỉnh giảm tiền đã thu và gửi thông báo cho sinh viên.');
      adjustForm.resetFields();
      setAdjustCandidates([]);
    } catch (err: unknown) {
      const axiosError = err as { response?: { data?: { message?: string } } };
      message.error(axiosError.response?.data?.message || 'Điều chỉnh giảm thất bại.');
    } finally {
      setAdjustSubmitting(false);
    }
  };

  const visiblePending=pendingList.filter(r=>(!pendingKeyword.trim()||`${r.receiptCode} ${r.studentCode} ${r.studentName}`.toLocaleLowerCase('vi').includes(pendingKeyword.trim().toLocaleLowerCase('vi')))&&(!pendingMethod||getPaymentMethodCategory(r.paymentMethod)===pendingMethod));

  const formatMoney = (val?: number) => {
    if (val === undefined || val === null) return '0 VNĐ';
    return new Intl.NumberFormat('vi-VN').format(val) + ' VNĐ';
  };

  const handleApprove = async (receiptId: number) => {
    setProcessing(true);
    try {
      await financeApi.verifyPayment(receiptId, true);
      message.success('Đã duyệt giao dịch thành công! Số tiền đã được trừ vào công nợ sinh viên.');
      loadPending();
    } catch (err: unknown) {
      const axiosError = err as { response?: { data?: { message?: string } } };
      message.error(axiosError.response?.data?.message || 'Duyệt giao dịch thất bại.');
    } finally {
      setProcessing(false);
    }
  };

  const handleOpenReject = (receiptId: number) => {
    setRejectReceiptId(receiptId);
    setRejectReason('');
    setRejectModalVisible(true);
  };

  const handleConfirmReject = async () => {
    if (!rejectReceiptId || !rejectReason.trim()) {
      message.warning('Vui lòng nhập lý do từ chối.');
      return;
    }
    setProcessing(true);
    try {
      await financeApi.verifyPayment(rejectReceiptId, false, rejectReason.trim());
      message.info('Đã từ chối giao dịch và gửi thông báo tới sinh viên.');
      setRejectModalVisible(false);
      loadPending();
    } catch (err: unknown) {
      const axiosError = err as { response?: { data?: { message?: string } } };
      message.error(axiosError.response?.data?.message || 'Từ chối giao dịch thất bại.');
    } finally {
      setProcessing(false);
    }
  };

  const handleDirectSubmit = async (values: DirectPaymentRequest) => {
    setDirectSubmitting(true);
    try {
      const receipt = await financeApi.directCollection(values);
      message.success(`Đã thu học phí trực tiếp thành công! Mã biên lai: ${receipt.receiptCode}`);
      directForm.resetFields();
      setSelectedReceipt(receipt);
      setReceiptModalVisible(true);
    } catch (err: unknown) {
      const axiosError = err as { response?: { data?: { message?: string } } };
      message.error(axiosError.response?.data?.message || 'Thu học phí trực tiếp thất bại.');
    } finally {
      setDirectSubmitting(false);
    }
  };

  const pendingColumns = [
    {
      title: 'Mã số biên lai',
      dataIndex: 'receiptCode',
      key: 'receiptCode',
      render: (code: string) => <strong style={{ color: '#2563eb' }}>{code}</strong>,
    },
    {
      title: 'Mã SV',
      dataIndex: 'studentCode',
      key: 'studentCode',
      render: (code: string) => <Tag color="geekblue">{code}</Tag>,
    },
    {
      title: 'Họ và tên',
      dataIndex: 'studentName',
      key: 'studentName',
      render: (name: string) => <strong>{name}</strong>,
    },
    {
      title: 'Lớp',
      dataIndex: 'className',
      key: 'className',
    },
    {
      title: 'Học kỳ',
      dataIndex: 'semesterLabel',
      key: 'semesterLabel',
    },
    {
      title: 'Số tiền nộp',
      dataIndex: 'amountPaid',
      key: 'amountPaid',
      align: 'right' as const,
      render: (val: number) => <strong style={{ color: '#16a34a', fontSize: 14 }}>{formatMoney(val)}</strong>,
    },
    {
      title: 'Phương thức',
      dataIndex: 'paymentMethod',
      key: 'paymentMethod',
      align: 'center' as const,
      render: (m: string) => <Tag color={getPaymentMethodCategory(m) === 'CASH' ? 'green' : 'blue'}>{getPaymentMethodLabel(m)}</Tag>,
    },
    {
      title: 'Mã tham chiếu NH',
      dataIndex: 'referenceCode',
      key: 'referenceCode',
      render: (ref: string) => (ref ? <code>{ref}</code> : '—'),
    },
    {
      title: 'Thời gian',
      dataIndex: 'paymentDate',
      key: 'paymentDate',
      render: (dt: string) => (dt ? new Date(dt).toLocaleString('vi-VN') : '—'),
    },
    {
      title: 'Thao tác duyệt',
      key: 'action',
      align: 'center' as const,
      render: (_: unknown, record: Receipt) => (
        <Space size="small">
          <Button
            size="small"
            icon={<EyeOutlined />}
            onClick={() => {
              setSelectedReceipt(record);
              setReceiptModalVisible(true);
            }}
          >
            Chi tiết
          </Button>
          <Popconfirm
            title="Xác nhận duyệt giao dịch"
            description={`Duyệt nộp số tiền ${formatMoney(record.amountPaid)} cho sinh viên ${record.studentName}?`}
            onConfirm={() => handleApprove(record.receiptId)}
            okText="Duyệt"
            cancelText="Hủy"
          >
            <Button type="primary" size="small" icon={<CheckOutlined />} loading={processing}>
              Duyệt
            </Button>
          </Popconfirm>
          <Button
            danger
            size="small"
            icon={<CloseOutlined />}
            onClick={() => handleOpenReject(record.receiptId)}
            loading={processing}
          >
            Từ chối
          </Button>
        </Space>
      ),
    },
  ];

  return (
    <div>
      {loadError && <Alert type="error" showIcon message="Không tải được các yêu cầu chờ đối soát. Không thể xác nhận rằng danh sách hiện tại đã đầy đủ." style={{ marginBottom: 16 }} />}
      <Card style={{ borderRadius: 12, border: '1px solid #e5e7eb' }}>
        <Tabs
          defaultActiveKey="pending"
          items={[
            {
              key: 'pending',
              label: (
                <span>
                  <CreditCardOutlined style={{ marginRight: 6 }} />
                  Yêu cầu nộp tiền chờ duyệt{' '}
                  {pendingList.length > 0 && <Tag color="error">{pendingList.length}</Tag>}
                </span>
              ),
              children: (
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 16 }}>
                    <div>
                      <Title level={4} style={{ margin: 0, color: '#0f172a' }}>
                        Danh sách giao dịch nộp học phí chờ duyệt (PENDING)
                      </Title>
                      <Text type="secondary" style={{ fontSize: 13 }}>
                        Các yêu cầu sinh viên gửi qua chuyển khoản ngân hàng hoặc cổng thanh toán cần đối soát
                      </Text>
                    </div>
                    <Button icon={<ReloadOutlined />} onClick={loadPending} loading={loading}>
                      Làm mới
                    </Button>
                  </div>

                  <Space wrap style={{marginBottom:12}}><Input allowClear value={pendingKeyword} onChange={e=>setPendingKeyword(e.target.value)} placeholder="Tìm MSSV, họ tên hoặc mã biên lai" style={{width:320}}/><Select allowClear value={pendingMethod} onChange={setPendingMethod} placeholder="Tất cả hình thức" style={{width:190}} options={PAYMENT_METHOD_FILTER_OPTIONS}/></Space>
                  <Table
                    columns={pendingColumns}
                    dataSource={visiblePending}
                    rowKey="receiptId"
                    loading={loading}
                    pagination={{ pageSize: 8 }}
                    bordered
                    locale={{emptyText:loadError?'Không tải được danh sách yêu cầu.':'Không có yêu cầu chờ duyệt khớp bộ lọc.'}}
                  />
                </div>
              ),
            },
            {
              key: 'direct',
              label: (
                <span>
                  <DollarOutlined style={{ marginRight: 6 }} />
                  Thu học phí trực tiếp tại quầy
                </span>
              ),
              children: (
                <div style={{ maxWidth: 650, padding: '10px 0' }}>
                  <Title level={4} style={{ marginBottom: 4, color: '#0f172a' }}>
                    Lập phiếu thu học phí trực tiếp
                  </Title>
                  <Text type="secondary" style={{ display: 'block', marginBottom: 20 }}>
                    Chỉ lập biên lai sau khi đã nhận tiền mặt hoặc đối soát chuyển khoản thực tế.
                  </Text>

                  <Form form={directForm} layout="vertical" onFinish={handleDirectSubmit}>
                    <Form.Item
                      name="studentId"
                      label="Sinh viên còn công nợ"
                      rules={[{ required: true, message: 'Chọn sinh viên từ danh sách tra cứu' }]}
                    >
                      <Select
                        showSearch
                        filterOption={false}
                        onSearch={onDebtSearch}
                        onChange={() => directForm.setFieldValue('amount', undefined)}
                        loading={studentSearchLoading}
                        disabled={!selectedSemesterId}
                        placeholder={selectedSemesterId ? 'Nhập ít nhất 2 ký tự mã số hoặc họ tên' : 'Chọn học kỳ trước'}
                        notFoundContent={studentSearchLoading ? 'Đang tra cứu...' : 'Chưa có kết quả phù hợp'}
                        options={debtCandidates.map((candidate) => ({
                          value: candidate.studentId,
                          label: `${candidate.studentCode} · ${candidate.studentName} · Còn nợ ${new Intl.NumberFormat('vi-VN').format(candidate.debtAmount)} VNĐ`,
                        }))}
                      />
                    </Form.Item>

                    <Form.Item
                      name="semesterId"
                      label="Học kỳ thu học phí"
                      rules={[{ required: true, message: 'Chọn học kỳ' }]}
                    >
                      <Select
                        showSearch
                        optionFilterProp="label"
                        onChange={() => { directForm.setFieldValue('studentId', undefined); setDebtCandidates([]); }}
                        placeholder="Chọn học kỳ"
                        options={semesters.map((semester) => ({ value: semester.semesterId, label: semester.label }))}
                      />
                    </Form.Item>

                    <Form.Item
                      name="amount"
                      label="Số tiền thu (VNĐ)"
                      rules={[{ required: true, message: 'Nhập số tiền thu' }]}
                      extra={selectedStudentId ? `Dư nợ hiện tại: ${new Intl.NumberFormat('vi-VN').format(selectedStudentDebt ?? 0)} VNĐ` : undefined}
                    >
                      <InputNumber
                        style={{ width: '100%' }}
                        max={selectedStudentDebt}
                        formatter={(val) => `${val}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',')}
                        parser={(val) => Number((val || '').replace(/\$\s?|(,*)/g, ''))}
                        placeholder="Nhập số tiền thu"
                      />
                    </Form.Item>

                    <Form.Item name="paymentMethod" label="Phương thức thu" initialValue="CASH">
                      <Select>
                        <Select.Option value="CASH">Tiền mặt tại quầy</Select.Option>
                        <Select.Option value="BANK_TRANSFER">Chuyển khoản trực tiếp</Select.Option>
                      </Select>
                    </Form.Item>

                    <Form.Item name="referenceCode" label="Số biên nhận / Mã bút toán">
                      <Input maxLength={100} placeholder="Mã giao dịch / số phiếu thu tay (nếu có)" />
                    </Form.Item>

                    <Form.Item name="note" label="Ghi chú">
                      <Input.TextArea rows={2} maxLength={500} placeholder="Ghi chú thu tiền" />
                    </Form.Item>

                    <Form.Item>
                      <Button type="primary" htmlType="submit" loading={directSubmitting} icon={<DollarOutlined />}>
                        Xác nhận lập phiếu & Thu tiền
                      </Button>
                    </Form.Item>
                  </Form>
                </div>
              ),
            },
            {
              key: 'adjust',
              label: (
                <span>
                  <DollarOutlined style={{ marginRight: 6 }} />
                  Điều chỉnh giảm tiền đã thu
                </span>
              ),
              children: (
                <div style={{ maxWidth: 650, padding: '10px 0' }}>
                  <Title level={4} style={{ marginBottom: 4, color: '#0f172a' }}>
                    Ghi nhận hoàn / bù trừ tiền đã thu
                  </Title>
                  <Text type="secondary" style={{ display: 'block', marginBottom: 20 }}>
                    Dùng khi sinh viên đã được hoàn tiền hoặc bù trừ ngoài hệ thống (không hủy biên lai cũ).
                    Sau khi điều chỉnh, sinh viên có thể rút/hủy học phần tương ứng. Mọi thao tác đều được audit và gửi thông báo.
                  </Text>

                  <Form form={adjustForm} layout="vertical" onFinish={handleAdjustSubmit}>
                    <Form.Item
                      name="semesterId"
                      label="Học kỳ cần điều chỉnh"
                      rules={[{ required: true, message: 'Chọn học kỳ' }]}
                    >
                      <Select
                        showSearch
                        optionFilterProp="label"
                        onChange={() => { adjustForm.setFieldValue('studentId', undefined); setAdjustCandidates([]); }}
                        placeholder="Chọn học kỳ"
                        options={semesters.map((semester) => ({ value: semester.semesterId, label: semester.label }))}
                      />
                    </Form.Item>

                    <Form.Item
                      name="studentId"
                      label="Sinh viên đã nộp tiền"
                      rules={[{ required: true, message: 'Chọn sinh viên từ danh sách tra cứu' }]}
                    >
                      <Select
                        showSearch
                        filterOption={false}
                        onSearch={onAdjustSearch}
                        onChange={() => adjustForm.setFieldValue('amount', undefined)}
                        loading={adjustSearchLoading}
                        disabled={!selectedAdjustSemesterId}
                        placeholder={selectedAdjustSemesterId ? 'Nhập ít nhất 2 ký tự mã số hoặc họ tên' : 'Chọn học kỳ trước'}
                        notFoundContent={adjustSearchLoading ? 'Đang tra cứu...' : 'Không có sinh viên đã nộp tiền khớp bộ lọc'}
                        options={adjustCandidates.map((candidate) => ({
                          value: candidate.studentId,
                          label: `${candidate.studentCode} · ${candidate.studentName} · Đã thu ${new Intl.NumberFormat('vi-VN').format(candidate.paidAmount ?? 0)} VNĐ`,
                        }))}
                      />
                    </Form.Item>

                    <Form.Item
                      name="amount"
                      label="Số tiền giải phóng (VNĐ)"
                      rules={[{ required: true, message: 'Nhập số tiền đã hoàn/bù trừ' }]}
                      extra={selectedAdjustStudentId ? `Tổng đã thu kỳ này: ${new Intl.NumberFormat('vi-VN').format(selectedAdjustPaid ?? 0)} VNĐ` : undefined}
                    >
                      <InputNumber
                        style={{ width: '100%' }}
                        min={1000}
                        max={selectedAdjustPaid}
                        formatter={(val) => `${val}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',')}
                        parser={(val) => Number((val || '').replace(/\$\s?|(,*)/g, ''))}
                        placeholder="Ví dụ: 720000"
                      />
                    </Form.Item>

                    <Form.Item
                      name="reason"
                      label="Lý do (bắt buộc)"
                      rules={[{ required: true, message: 'Ghi rõ lý do điều chỉnh' }]}
                    >
                      <Input.TextArea rows={2} maxLength={500} showCount placeholder="Ví dụ: Hoàn tiền rút học phần BA101 theo phiếu UNC-123 ngày ..." />
                    </Form.Item>

                    <Form.Item>
                      <Button type="primary" htmlType="submit" loading={adjustSubmitting} danger icon={<DollarOutlined />}>
                        Xác nhận điều chỉnh giảm
                      </Button>
                    </Form.Item>
                  </Form>
                </div>
              ),
            },
            {
              key: 'ledger',
              label: (
                <span>
                  <FileDoneOutlined style={{ marginRight: 6 }} />
                  Sổ cái biên lai
                </span>
              ),
              children: <FinanceReceiptsPage embedded />,
            },
          ]}
        />
      </Card>

      {/* Modal từ chối duyệt */}
      <Modal
        title="Từ chối duyệt giao dịch nộp học phí"
        open={rejectModalVisible}
        onOk={handleConfirmReject}
        onCancel={() => setRejectModalVisible(false)}
        confirmLoading={processing}
        okText="Xác nhận từ chối"
        okType="danger"
        okButtonProps={{ disabled: !rejectReason.trim() }}
        cancelText="Hủy"
      >
        <p>Vui lòng ghi rõ lý do từ chối để gửi thông báo hướng dẫn tới sinh viên:</p>
        <Input.TextArea
          rows={3}
          maxLength={500}
          showCount
          value={rejectReason}
          onChange={(e) => setRejectReason(e.target.value)}
          placeholder="Ví dụ: Mã giao dịch ngân hàng không hợp lệ hoặc số tiền chuyển chưa khớp với biên lai nộp tiền."
        />
      </Modal>

      {/* Modal xem / in biên lai */}
      <ReceiptModal
        visible={receiptModalVisible}
        receipt={selectedReceipt}
        onClose={() => setReceiptModalVisible(false)}
      />
    </div>
  );
};

export default FinanceCollectionPage;
