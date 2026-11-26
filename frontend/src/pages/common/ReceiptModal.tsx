import React from 'react';
import { Modal, Button, Descriptions, Tag, Typography, Divider } from 'antd';
import { PrinterOutlined, CheckCircleOutlined, ClockCircleOutlined, CloseCircleOutlined } from '@ant-design/icons';
import { Receipt } from '../../services/api';

const { Title, Text } = Typography;

interface ReceiptModalProps {
  visible: boolean;
  receipt: Receipt | null;
  onClose: () => void;
}

export const ReceiptModal: React.FC<ReceiptModalProps> = ({ visible, receipt, onClose }) => {
  if (!receipt) return null;

  const formatMoney = (val?: number) => {
    if (val === undefined || val === null) return '0 VNĐ';
    return new Intl.NumberFormat('vi-VN').format(val) + ' VNĐ';
  };

  const handlePrint = () => {
    window.print();
  };

  return (
    <Modal
      open={visible}
      onCancel={onClose}
      width={700}
      title={
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginRight: 30 }}>
          <span>Chi tiết Biên lai Điện tử</span>
          <Button icon={<PrinterOutlined />} onClick={handlePrint} type="primary">
            In biên lai
          </Button>
        </div>
      }
      footer={[
        <Button key="close" onClick={onClose}>
          Đóng
        </Button>,
      ]}
    >
      <div id="printable-receipt" style={{ padding: '10px 15px', color: '#0f172a' }}>
        {/* Header Quốc hiệu / Trường */}
        <div style={{ textAlign: 'center', marginBottom: 20 }}>
          <Text strong style={{ fontSize: 13, textTransform: 'uppercase' }}>
            BỘ GIÁO DỤC VÀ ĐÀO TẠO — TRƯỜNG ĐẠI HỌC CÔNG NGHỆ
          </Text>
          <br />
          <Title level={3} style={{ margin: '8px 0 2px 0', color: '#1e3a8a', letterSpacing: 0.5 }}>
            BIÊN LAI THU HỌC PHÍ ĐIỆN TỬ
          </Title>
          <Text type="secondary" style={{ fontSize: 12 }}>
            (Hệ thống Quản lý Đào tạo & Thu học phí theo Tín chỉ)
          </Text>
          <div style={{ marginTop: 8 }}>
            <Tag color="geekblue" style={{ fontSize: 13, padding: '3px 10px' }}>
              Số phiếu: <strong>{receipt.receiptCode}</strong>
            </Tag>
            {receipt.paymentStatus === 'SUCCESS' && (
              <Tag color="success" icon={<CheckCircleOutlined />}>
                ĐÃ XÁC THỰC THÀNH CÔNG
              </Tag>
            )}
            {receipt.paymentStatus === 'PENDING' && (
              <Tag color="warning" icon={<ClockCircleOutlined />}>
                CHỜ XÁC THỰC
              </Tag>
            )}
            {receipt.paymentStatus === 'REJECTED' && (
              <Tag color="error" icon={<CloseCircleOutlined />}>
                BỊ TỪ CHỐI
              </Tag>
            )}
          </div>
        </div>

        <Divider style={{ margin: '12px 0' }} />

        {/* Thông tin sinh viên & Học kỳ */}
        <Descriptions column={2} size="small" bordered>
          <Descriptions.Item label="Họ và tên sinh viên">
            <strong>{receipt.studentName}</strong>
          </Descriptions.Item>
          <Descriptions.Item label="Mã số sinh viên">
            <strong>{receipt.studentCode}</strong>
          </Descriptions.Item>

          <Descriptions.Item label="Học kỳ thanh toán" span={2}>
            <strong>{receipt.semesterLabel}</strong>
          </Descriptions.Item>

          <Descriptions.Item label="Phương thức nộp">{receipt.paymentMethod}</Descriptions.Item>
          <Descriptions.Item label="Thời gian giao dịch">
            {receipt.paymentDate ? new Date(receipt.paymentDate).toLocaleString('vi-VN') : '—'}
          </Descriptions.Item>

          {receipt.referenceCode && (
            <Descriptions.Item label="Mã giao dịch NH" span={2}>
              <code>{receipt.referenceCode}</code>
            </Descriptions.Item>
          )}

          {receipt.note && (
            <Descriptions.Item label="Ghi chú" span={2}>
              {receipt.note}
            </Descriptions.Item>
          )}

          {receipt.verificationReason && (
            <Descriptions.Item label="Lý do từ chối" span={2}>
              <span style={{ color: '#dc2626' }}>{receipt.verificationReason}</span>
            </Descriptions.Item>
          )}

          <Descriptions.Item label="Người duyệt phiếu" span={2}>
            {receipt.verifiedByName || 'Hệ thống'}
          </Descriptions.Item>
        </Descriptions>

        {/* Khối tiền thanh toán nổi bật */}
        <div
          style={{
            marginTop: 20,
            padding: '14px 18px',
            background: '#f8fafc',
            border: '1.5px dashed #cbd5e1',
            borderRadius: 8,
          }}
        >
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <span style={{ fontSize: 15, fontWeight: 600 }}>Số tiền thanh toán:</span>
            <span style={{ fontSize: 20, fontWeight: 700, color: '#16a34a' }}>
              {formatMoney(receipt.amountPaid)}
            </span>
          </div>
          <div style={{ marginTop: 6, fontSize: 13, fontStyle: 'italic', color: '#475569' }}>
            (Bằng chữ: <strong>{receipt.amountInWords || '—'}</strong>)
          </div>
        </div>

        {/* Chữ ký */}
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            textAlign: 'center',
            marginTop: 35,
            padding: '0 30px',
          }}
        >
          <div>
            <Text strong>Người nộp tiền</Text>
            <br />
            <Text type="secondary" style={{ fontSize: 12 }}>
              (Ký và ghi rõ họ tên)
            </Text>
            <div style={{ marginTop: 50 }}>
              <strong>{receipt.studentName}</strong>
            </div>
          </div>
          <div>
            <Text strong>Người lập phiếu / Kế toán</Text>
            <br />
            <Text type="secondary" style={{ fontSize: 12 }}>
              (Ký điện tử & xác nhận)
            </Text>
            <div style={{ marginTop: 50 }}>
              <strong>{receipt.verifiedByName || 'Phòng Kế hoạch - Tài chính'}</strong>
            </div>
          </div>
        </div>
      </div>
    </Modal>
  );
};

export default ReceiptModal;
