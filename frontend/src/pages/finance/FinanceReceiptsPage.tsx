import React, { useState, useEffect, useCallback } from 'react';
import {
  Card,
  Table,
  Typography,
  Tag,
  Button,
  Input,
  Select,
  Space,
  Row,
  Col,
  Alert,
} from 'antd';
import {
  SearchOutlined,
  ReloadOutlined,
  EyeOutlined,
  FileDoneOutlined,
} from '@ant-design/icons';
import { financeApi, Receipt } from '../../services/api';
import ReceiptModal from '../common/ReceiptModal';
import { getPaymentMethodCategory, getPaymentMethodLabel, PAYMENT_METHOD_FILTER_OPTIONS } from '../../utils/paymentMethod';

const { Text } = Typography;
const { Option } = Select;

export const FinanceReceiptsPage: React.FC<{ embedded?: boolean }> = ({ embedded = false }) => {
  const [receipts, setReceipts] = useState<Receipt[]>([]);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);
  const [keyword, setKeyword] = useState('');
  const [appliedKeyword, setAppliedKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [semesterFilter,setSemesterFilter]=useState<string>();const [methodFilter,setMethodFilter]=useState<string>();const [dateFrom,setDateFrom]=useState('');const [dateTo,setDateTo]=useState('');
  const [selectedReceipt, setSelectedReceipt] = useState<Receipt | null>(null);
  const [receiptModalVisible, setReceiptModalVisible] = useState(false);

  const loadReceipts = useCallback(async () => {
    setLoading(true);
    setLoadError(false);
    try {
      const statusParam = statusFilter === 'ALL' ? undefined : statusFilter;
      const data = await financeApi.getAllReceipts(undefined, statusParam, appliedKeyword || undefined);
      setReceipts(data);
    } catch {
      setReceipts([]);
      setLoadError(true);
    } finally {
      setLoading(false);
    }
  }, [statusFilter, appliedKeyword]);

  useEffect(() => {
    loadReceipts();
  }, [loadReceipts]);

  const applySearch = () => setAppliedKeyword(keyword.trim());
  const visibleReceipts=receipts.filter(r=>(!semesterFilter||r.semesterLabel===semesterFilter)&&(!methodFilter||getPaymentMethodCategory(r.paymentMethod)===methodFilter)&&(!dateFrom||(r.paymentDate||'').slice(0,10)>=dateFrom)&&(!dateTo||(r.paymentDate||'').slice(0,10)<=dateTo));

  const formatMoney = (val?: number) => {
    if (val === undefined || val === null) return '0 VNĐ';
    return new Intl.NumberFormat('vi-VN').format(val) + ' VNĐ';
  };

  const getStatusTag = (status: string) => {
    switch (status) {
      case 'SUCCESS':
        return <Tag color="success">Thành công</Tag>;
      case 'PENDING':
        return <Tag color="warning">Chờ duyệt</Tag>;
      case 'REJECTED':
        return <Tag color="error">Đã từ chối</Tag>;
      default:
        return <Tag>{status}</Tag>;
    }
  };

  const getMethodTag = (method: string) => {
    switch (method) {
      case 'BANK_TRANSFER':
      case 'QR':
        return <Tag color="blue">{getPaymentMethodLabel(method)}</Tag>;
      case 'CASH':
        return <Tag color="green">{getPaymentMethodLabel(method)}</Tag>;
      default:
        return <Tag>{method}</Tag>;
    }
  };

  const columns = [
    {
      title: 'Mã biên lai',
      dataIndex: 'receiptCode',
      key: 'receiptCode',
      width: 140,
      render: (code: string) => <Text strong style={{ color: '#1677ff' }}>{code}</Text>,
    },
    {
      title: 'Thời gian',
      dataIndex: 'paymentDate',
      key: 'paymentDate',
      width: 160,
      render: (d: string) => d ? new Date(d).toLocaleString('vi-VN') : '-',
    },
    {
      title: 'MSSV',
      dataIndex: 'studentCode',
      key: 'studentCode',
      width: 90,
      render: (code: string) => <Text strong>{code}</Text>,
    },
    {
      title: 'Họ tên',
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
      width: 180,
    },
    {
      title: 'Số tiền thu',
      dataIndex: 'amountPaid',
      key: 'amountPaid',
      width: 150,
      render: (val: number) => (
        <Text strong style={{ color: '#389e0d' }}>
          {formatMoney(val)}
        </Text>
      ),
    },
    {
      title: 'Hình thức',
      dataIndex: 'paymentMethod',
      key: 'paymentMethod',
      width: 130,
      render: (m: string) => getMethodTag(m),
    },
    {
      title: 'Trạng thái',
      dataIndex: 'paymentStatus',
      key: 'paymentStatus',
      width: 120,
      render: (s: string) => getStatusTag(s),
    },
    {
      title: 'Thao tác',
      key: 'action',
      width: 140,
      render: (_: unknown, record: Receipt) => (
        <Button
          size="small"
          icon={<EyeOutlined />}
          onClick={() => {
            setSelectedReceipt(record);
            setReceiptModalVisible(true);
          }}
        >
          Chi tiết / In
        </Button>
      ),
    },
  ];

  return (
    <div style={{ padding: '4px' }}>
      {loadError && <Alert type="error" showIcon message="Không tải được sổ biên lai từ máy chủ. Kết quả hiện tại chưa thể dùng để đối soát." style={{ marginBottom: 16 }} />}
      <Card
        title={ embedded ? undefined : (
          <Space>
            <FileDoneOutlined style={{ color: '#1677ff' }} />
            <span>Sổ cái & Lịch sử Biên lai Học phí Toàn trường</span>
          </Space>
        ) }
        extra={
          <Button icon={<ReloadOutlined />} onClick={loadReceipts} loading={loading}>
            Làm mới
          </Button>
        }
      >
        <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
          <Col xs={24} sm={12} md={8}>
            <Input
              placeholder="Tìm theo MSSV, Tên hoặc Số biên lai..."
              prefix={<SearchOutlined />}
              value={keyword}
              onChange={(e) => { const value = e.target.value; setKeyword(value); if (!value) setAppliedKeyword(''); }}
              onPressEnter={applySearch}
              allowClear
            />
          </Col>
          <Col xs={24} sm={12} md={6}>
            <Select
              style={{ width: '100%' }}
              value={statusFilter}
              onChange={(val) => setStatusFilter(val)}
            >
              <Option value="ALL">Tất cả trạng thái</Option>
              <Option value="SUCCESS">Thành công (Đã thu)</Option>
              <Option value="PENDING">Chờ duyệt (Chuyển khoản)</Option>
              <Option value="REJECTED">Đã từ chối</Option>
            </Select>
          </Col>
          <Col xs={24} sm={12} md={6}>
            <Button type="primary" icon={<SearchOutlined />} onClick={applySearch}>
              Tìm kiếm
            </Button>
          </Col>
        </Row>

        <Row gutter={[12,12]} style={{marginBottom:12}}>
          <Col xs={24} sm={12} md={5}><Select allowClear showSearch optionFilterProp="label" value={semesterFilter} onChange={setSemesterFilter} placeholder="Tất cả học kỳ" style={{width:'100%'}} options={[...new Set(receipts.map(r=>r.semesterLabel).filter(Boolean))].map(v=>({value:v,label:v}))}/></Col>
          <Col xs={24} sm={12} md={4}><Select allowClear value={methodFilter} onChange={setMethodFilter} placeholder="Tất cả hình thức" style={{width:'100%'}} options={PAYMENT_METHOD_FILTER_OPTIONS}/></Col>
          <Col xs={12} sm={6} md={4}><Input type="date" aria-label="Từ ngày" value={dateFrom} max={dateTo||undefined} onChange={e=>setDateFrom(e.target.value)} /></Col><Col xs={12} sm={6} md={4}><Input type="date" aria-label="Đến ngày" value={dateTo} min={dateFrom||undefined} onChange={e=>setDateTo(e.target.value)} /></Col>
        </Row>
        <Table
          dataSource={visibleReceipts}
          columns={columns}
          rowKey="receiptId"
          loading={loading}
          pagination={{ pageSize: 10, showTotal: (total) => `Tổng cộng ${total} biên lai` }}
          bordered
          size="middle"
          scroll={{ x: 1400 }}
        />
      </Card>

      <ReceiptModal
        visible={receiptModalVisible}
        receipt={selectedReceipt}
        onClose={() => {
          setReceiptModalVisible(false);
          setSelectedReceipt(null);
        }}
      />
    </div>
  );
};

export default FinanceReceiptsPage;
