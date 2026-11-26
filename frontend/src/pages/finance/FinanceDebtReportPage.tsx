import React, { useState, useEffect, useCallback } from 'react';
import {
  Card,
  Table,
  Typography,
  Tag,
  Button,
  Input,
  Space,
  Select,
  Row,
  Col,
  Statistic,
  Popconfirm,
  message,
  Modal,
  Form,
  Alert,
} from 'antd';
import {
  DollarOutlined,
  LockOutlined,
  UnlockOutlined,
  SyncOutlined,
  ReloadOutlined,
  SearchOutlined,
  ExclamationCircleOutlined,
  CheckCircleOutlined,
  WarningOutlined,
  DownloadOutlined,
} from '@ant-design/icons';
import { financeApi, DebtReportItem, DebtSummary } from '../../services/api';

const { Text } = Typography;

export const FinanceDebtReportPage: React.FC = () => {
  const [summary, setSummary] = useState<DebtSummary | null>(null);
  const [debtList, setDebtList] = useState<DebtReportItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);
  const [keyword, setKeyword] = useState('');
  const [appliedKeyword, setAppliedKeyword] = useState('');
  const [semesters,setSemesters]=useState<{semesterId:number;label:string}[]>([]);
  const [semesterId,setSemesterId]=useState<number|undefined>();
  const [balanceFilter,setBalanceFilter]=useState('DEBT');
  const [registrationFilter,setRegistrationFilter]=useState('ALL');
  const [processing, setProcessing] = useState(false);

  // Manual block modal
  const [manualModalVisible, setManualModalVisible] = useState(false);
  const [selectedStudent, setSelectedStudent] = useState<DebtReportItem | null>(null);
  const [blockAction, setBlockAction] = useState<boolean>(true);
  const [blockReason, setBlockReason] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError(false);
    try {
      const [sumData, listData] = await Promise.all([
        financeApi.getDebtSummary(semesterId, appliedKeyword || undefined,balanceFilter,registrationFilter),
        financeApi.getDebtReport(semesterId, appliedKeyword || undefined,balanceFilter,registrationFilter),
      ]);
      setSummary(sumData);
      setDebtList(listData);
    } catch {
      setSummary(null);
      setDebtList([]);
      setLoadError(true);
      message.error('Không thể tải báo cáo công nợ.');
    } finally {
      setLoading(false);
    }
  }, [appliedKeyword,semesterId,balanceFilter,registrationFilter]);

  useEffect(()=>{financeApi.getSemesters().then(setSemesters).catch(()=>setSemesters([]));},[]);

  const applySearch = () => setAppliedKeyword(keyword.trim());

  useEffect(() => {
    loadData();
  }, [loadData]);

  const formatMoney = (val?: number) => {
    if (val === undefined || val === null) return '0 VNĐ';
    return new Intl.NumberFormat('vi-VN').format(val) + ' VNĐ';
  };

  /* shortcut: hai goi API khong nam trong mot giao dich; moi ham chi tac dong den tap hop roi cua no
     (scan: khong co no -> bo qua; unlock: dang con no -> bo qua) nen chay tiep len nhau van dat trang thai
     dung. Nang cap thanh 1 endpoint khi can atomic + audit ghep. */
  const handleSyncDebtFlags = async () => {
    if (loadError) { message.error('Tải lại báo cáo công nợ trước khi đồng bộ cờ khóa.'); return; }
    setProcessing(true);
    try {
      const unlocked = await financeApi.unlockPaid();
      const blocked = await financeApi.scanDebtAndBlock(semesterId);
      message.success(`Đồng bộ cờ ĐKHP: mở ${unlocked} sinh viên đã nộp đủ, khóa ${blocked} sinh viên còn nợ${semesterId ? ' (theo học kỳ đang chọn)' : ' (toàn bộ hệ thống)'}.`);
      loadData();
    } catch {
      message.error('Đồng bộ cờ khóa thất bại. Chưa thay đổi trạng thái nào được xác nhận — hãy tải lại báo cáo rồi thử lại.');
    } finally {
      setProcessing(false);
    }
  };

  const handleLockSnapshot = async (record: DebtReportItem) => {
    if (loadError) { message.error('Tải lại báo cáo công nợ trước khi chốt snapshot.'); return; }
    setProcessing(true);
    try {
      const count = await financeApi.lockTuitionSnapshot(record.tuitionId);
      message.success(count > 0
        ? `Đã chốt công nợ của ${record.studentCode} — ${record.semesterLabel}.`
        : 'Khoản công nợ này đã được chốt trước đó.');
      loadData();
    } catch {
      message.error('Không thể chốt snapshot học phí cho học kỳ này.');
    } finally {
      setProcessing(false);
    }
  };

  const exportCsv = () => {
    const rows = [
      ['Mã SV', 'Họ tên', 'Lớp', 'Học kỳ', 'Số tín chỉ', 'Tổng học phí', 'Đã thanh toán', 'Còn nợ', 'Trạng thái học phí', 'Snapshot', 'Quyền ĐKHP'],
      ...debtList.map((record) => [record.studentCode, record.studentName, record.className, record.semesterLabel,
        record.totalCredits, record.netAmount, record.paidAmount, record.debtAmount, record.tuitionStatus,
        record.locked ? 'Đã chốt' : 'Chưa chốt', record.tuitionBlocked ? 'Tạm khóa' : 'Bình thường']),
    ];
    const csv = '\ufeff' + rows.map((row) => row.map((cell) => `"${String(cell ?? '').replace(/"/g, '""')}"`).join(',')).join('\r\n');
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
    const link = document.createElement('a');
    link.href = url;
    link.download = 'BaoCaoCongNoHocPhi.csv';
    link.click();
    window.setTimeout(() => URL.revokeObjectURL(url), 0);
  };

  const handleOpenManualAction = (record: DebtReportItem, block: boolean) => {
    if (loadError) { message.error('Tải lại báo cáo công nợ trước khi thay đổi trạng thái khóa.'); return; }
    setSelectedStudent(record);
    setBlockAction(block);
    setBlockReason(block ? 'Còn nợ học phí chưa nộp theo hạn định' : 'Đã nộp học phí hoặc được phòng Đào tạo gia hạn');
    setManualModalVisible(true);
  };

  const handleConfirmManualAction = async () => {
    if (!selectedStudent) return;
    if (loadError) { message.error('Tải lại báo cáo công nợ trước khi thay đổi trạng thái khóa.'); return; }
    setProcessing(true);
    try {
      await financeApi.setStudentBlock(selectedStudent.studentId, blockAction, blockReason);
      message.success(`Đã ${blockAction ? 'khóa' : 'mở khóa'} quyền ĐKHP cho sinh viên ${selectedStudent.studentCode}`);
      setManualModalVisible(false);
      loadData();
    } catch {
      message.error('Cập nhật trạng thái khóa thất bại.');
    } finally {
      setProcessing(false);
    }
  };

  const columns = [
    {
      title: 'MSSV',
      dataIndex: 'studentCode',
      key: 'studentCode',
      width: 100,
      render: (code: string) => <Text strong>{code}</Text>,
    },
    {
      title: 'Họ và tên',
      dataIndex: 'studentName',
      key: 'studentName',
      width: 160,
    },
    {
      title: 'Lớp',
      dataIndex: 'className',
      key: 'className',
      width: 100,
    },
    {
      title: 'Học kỳ',
      dataIndex: 'semesterLabel',
      key: 'semesterLabel',
      width: 175,
    },
    {
      title: 'Số TC',
      dataIndex: 'totalCredits',
      key: 'totalCredits',
      align: 'center' as const,
      width: 75,
    },
    {
      title: 'Tổng học phí',
      dataIndex: 'netAmount',
      key: 'netAmount',
      width: 145,
      render: (v: number) => formatMoney(v),
    },
    {
      title: 'Đã thanh toán',
      dataIndex: 'paidAmount',
      key: 'paidAmount',
      width: 145,
      render: (v: number) => <Text style={{ color: '#389e0d' }}>{formatMoney(v)}</Text>,
    },
    {
      title: 'Công nợ còn lại',
      dataIndex: 'debtAmount',
      key: 'debtAmount',
      width: 145,
      render: (v: number) => (
        <Text strong style={{ color: '#cf1322' }}>
          {formatMoney(v)}
        </Text>
      ),
    },
    {
      title: 'Trạng thái ĐKHP',
      dataIndex: 'tuitionBlocked',
      key: 'tuitionBlocked',
      width: 145,
      render: (blocked: boolean) =>
        blocked ? (
          <Tag color="error" icon={<LockOutlined />}>
            Bị khóa ĐKHP
          </Tag>
        ) : (
          <Tag color="success" icon={<CheckCircleOutlined />}>
            Bình thường
          </Tag>
        ),
    },
    {
      title: 'Snapshot',
      dataIndex: 'locked',
      key: 'snapshot',
      width: 105,
      render: (locked: boolean) => locked ? <Tag color="success">Đã chốt</Tag> : <Tag>Chưa chốt</Tag>,
    },
    {
      title: 'Thao tác',
      key: 'action',
      width: 240,
      render: (_: unknown, record: DebtReportItem) => (
        <Space>
          {!record.locked && (
            <Popconfirm
              title="Chốt snapshot công nợ"
              description={`Chốt công nợ của ${record.studentCode} cho ${record.semesterLabel}? Sau khi chốt, đăng ký học phần không thể thay đổi khoản này.`}
              onConfirm={() => handleLockSnapshot(record)}
              okText="Chốt công nợ"
              cancelText="Hủy"
            >
              <Button size="small" icon={<LockOutlined />} loading={processing}>Chốt công nợ</Button>
            </Popconfirm>
          )}
          {record.tuitionBlocked ? (
            <Button
              size="small"
              type="primary"
              ghost
              icon={<UnlockOutlined />}
              onClick={() => handleOpenManualAction(record, false)}
            >
              Mở khóa
            </Button>
          ) : (
            <Button
              size="small"
              danger
              icon={<LockOutlined />}
              onClick={() => handleOpenManualAction(record, true)}
            >
              Khóa ĐKHP
            </Button>
          )}
        </Space>
      ),
    },
  ];

  return (
    <div style={{ padding: '4px' }}>
      {loadError && <Alert type="error" showIcon message="Không tải được báo cáo công nợ. Không dùng các chỉ số này để ra quyết định khóa hoặc mở khóa." style={{ marginBottom: 16 }} />}
      {/* Thẻ thống kê tổng quan */}
      <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
        <Col xs={24} sm={12} md={6}>
          <Card variant="borderless" style={{ boxShadow: '0 1px 3px rgba(0,0,0,0.08)' }}>
            <Statistic
              title="Tổng công nợ phát sinh"
              value={loadError ? '—' : (summary?.totalGross ?? 0)}
              precision={0}
              valueStyle={{ color: '#1677ff' }}
              prefix={<DollarOutlined />}
              suffix="VNĐ"
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} md={6}>
          <Card variant="borderless" style={{ boxShadow: '0 1px 3px rgba(0,0,0,0.08)' }}>
            <Statistic
              title="Đã thực thu"
              value={loadError ? '—' : (summary?.totalPaid ?? 0)}
              precision={0}
              valueStyle={{ color: '#389e0d' }}
              prefix={<CheckCircleOutlined />}
              suffix="VNĐ"
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} md={6}>
          <Card variant="borderless" style={{ boxShadow: '0 1px 3px rgba(0,0,0,0.08)' }}>
            <Statistic
              title="Tổng nợ còn tồn đọng"
              value={loadError ? '—' : (summary?.totalDebt ?? 0)}
              precision={0}
              valueStyle={{ color: '#cf1322' }}
              prefix={<WarningOutlined />}
              suffix="VNĐ"
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} md={6}>
          <Card variant="borderless" style={{ boxShadow: '0 1px 3px rgba(0,0,0,0.08)' }}>
            <Statistic
              title="Sinh viên nợ / Bị khóa"
              value={loadError ? '—' : (summary?.totalStudentsInDebt ?? 0)}
              valueStyle={{ color: '#fa8c16' }}
              suffix={loadError ? undefined : `/ ${summary?.totalStudentsBlocked ?? 0} bị khóa`}
            />
          </Card>
        </Col>
      </Row>

      {/* Danh sách công nợ chi tiết & tác vụ quét */}
      <Card
        title={
          <Space>
            <ExclamationCircleOutlined style={{ color: '#cf1322' }} />
            <span>Báo cáo Chi tiết Công nợ Sinh viên & Kiểm soát Đăng ký học phần</span>
          </Space>
        }
        extra={
          <Space wrap>
            <Button icon={<DownloadOutlined />} onClick={exportCsv} disabled={!debtList.length}>Xuất CSV</Button>
            <Popconfirm
              title="Đồng bộ cờ đăng ký học phần theo công nợ"
              description="Mở quyền cho sinh viên đã nộp đủ học phí ở mọi học kỳ, và khóa quyền của sinh viên còn nợ. Hai chiều được chạy liên tiếp trong một thao tác."
              onConfirm={handleSyncDebtFlags}
              okText="Đồng bộ ngay"
              cancelText="Hủy"
            >
              <Button danger icon={<SyncOutlined />} loading={processing}>
                Đồng bộ cờ ĐKHP
              </Button>
            </Popconfirm>

            <Button icon={<ReloadOutlined />} onClick={loadData} loading={loading}>
              Làm mới
            </Button>
          </Space>
        }
      >
        <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
          <Col xs={24} sm={12} md={5}><Select allowClear placeholder="Tất cả học kỳ" value={semesterId} onChange={setSemesterId} style={{width:'100%'}} options={semesters.map(x=>({value:x.semesterId,label:x.label}))}/></Col>
          <Col xs={24} sm={12} md={5}><Select value={balanceFilter} onChange={setBalanceFilter} style={{width:'100%'}} options={[{value:'ALL',label:'Tất cả công nợ'},{value:'DEBT',label:'Còn nợ (> 0)'},{value:'PAID',label:'Đã hoàn thành (= 0)'}]}/></Col>
          <Col xs={24} sm={12} md={5}><Select value={registrationFilter} onChange={setRegistrationFilter} style={{width:'100%'}} options={[{value:'ALL',label:'Tất cả quyền ĐKHP'},{value:'BLOCKED',label:'Đang bị tạm khóa'},{value:'NORMAL',label:'Bình thường'}]}/></Col>
          <Col xs={24} sm={12} md={8}>
            <Input
              placeholder="Tìm theo MSSV, Họ tên sinh viên..."
              prefix={<SearchOutlined />}
              value={keyword}
              onChange={(e) => { const value = e.target.value; setKeyword(value); if (!value) setAppliedKeyword(''); }}
              onPressEnter={applySearch}
              allowClear
            />
          </Col>
          <Col xs={24} sm={12} md={4}>
            <Button type="primary" icon={<SearchOutlined />} onClick={applySearch}>
              Tìm kiếm
            </Button>
          </Col>
        </Row>

        <Table
          dataSource={debtList}
          columns={columns}
          rowKey="tuitionId"
          loading={loading}
          pagination={{ pageSize: 10, showTotal: (total) => `Tổng cộng ${total} sinh viên còn nợ` }}
          bordered
          size="middle"
          scroll={{ x: 1550 }}
        />
      </Card>

      {/* Modal khóa / mở khóa thủ công */}
      <Modal
        title={blockAction ? 'Khóa quyền Đăng ký học phần' : 'Mở khóa quyền Đăng ký học phần'}
        open={manualModalVisible}
        onOk={handleConfirmManualAction}
        onCancel={() => setManualModalVisible(false)}
        confirmLoading={processing}
        okText={blockAction ? 'Xác nhận Khóa' : 'Xác nhận Mở khóa'}
        okButtonProps={{ danger: blockAction }}
      >
        <div style={{ marginTop: 12 }}>
          <p>
            Sinh viên: <strong>{selectedStudent?.studentName}</strong> (MSSV: {selectedStudent?.studentCode})
          </p>
          <p>
            Công nợ hiện tại: <strong style={{ color: '#cf1322' }}>{formatMoney(selectedStudent?.debtAmount)}</strong>
          </p>
          <Form layout="vertical">
            <Form.Item label="Lý do điều chỉnh trạng thái khóa" required>
              <Input.TextArea
                rows={3}
                value={blockReason}
                onChange={(e) => setBlockReason(e.target.value)}
                placeholder="Nhập lý do thực hiện..."
              />
            </Form.Item>
          </Form>
        </div>
      </Modal>
    </div>
  );
};

export default FinanceDebtReportPage;
