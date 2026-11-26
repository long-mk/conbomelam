import React, { useState, useEffect, useCallback } from 'react';
import { Card, Table, Typography, Tag, Button, Empty, Row, Col, Statistic, Alert } from 'antd';
import { BookOutlined, CheckCircleOutlined, ClockCircleOutlined, ReloadOutlined } from '@ant-design/icons';
import { registrationApi, CurriculumItem } from '../../services/api';

const { Title, Text } = Typography;

export const CurriculumPage: React.FC = () => {
  const [curriculum, setCurriculum] = useState<CurriculumItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError(false);
    try {
      const data = await registrationApi.getCurriculum();
      setCurriculum(data);
    } catch {
      setCurriculum([]);
      setLoadError(true);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const totalCredits = curriculum.reduce((sum, item) => sum + Number(item.credits || 0), 0);
  const passedCredits = curriculum
    .filter((item) => item.status === 'Đã hoàn thành' || item.status === 'Đã đạt')
    .reduce((sum, item) => sum + Number(item.credits || 0), 0);

  const columns = [
    {
      title: 'Học kỳ',
      dataIndex: 'semesterPlan',
      key: 'semesterPlan',
      render: (sem: number) => <Tag color="blue">Kỳ {sem}</Tag>,
      sorter: (a: CurriculumItem, b: CurriculumItem) => a.semesterPlan - b.semesterPlan,
      defaultSortOrder: 'ascend' as const,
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
      title: 'Số tín chỉ',
      dataIndex: 'credits',
      key: 'credits',
      align: 'center' as const,
    },
    {
      title: 'Khối kiến thức',
      dataIndex: 'courseType',
      key: 'courseType',
      render: (type: string) => <Tag>{type || 'Bắt buộc'}</Tag>,
    },
    {
      title: 'Trạng thái tích lũy',
      dataIndex: 'status',
      key: 'status',
      align: 'center' as const,
      render: (status: string) => {
        const isPassed = status === 'Đã hoàn thành' || status === 'Đã đạt';
        return (
          <Tag
            color={isPassed ? 'success' : 'default'}
            icon={isPassed ? <CheckCircleOutlined /> : <ClockCircleOutlined />}
          >
            {status}
          </Tag>
        );
      },
    },
  ];

  return (
    <div>
      {loadError && <Alert type="error" showIcon message="Không tải được chương trình đào tạo từ máy chủ. Vui lòng thử làm mới." style={{ marginBottom: 16 }} />}
      <Row gutter={[16, 16]} style={{ marginBottom: 20 }}>
        <Col xs={24} sm={12}>
          <Card variant="borderless" style={{ borderRadius: 10, boxShadow: '0 1px 3px rgba(0,0,0,0.06)' }}>
            <Statistic
              title="Tổng số tín chỉ khung chương trình"
              value={totalCredits}
              suffix="tín chỉ"
              prefix={<BookOutlined style={{ color: '#2563eb' }} />}
              valueStyle={{ color: '#1e3a8a', fontWeight: 700 }}
            />
          </Card>
        </Col>
        <Col xs={24} sm={12}>
          <Card variant="borderless" style={{ borderRadius: 10, boxShadow: '0 1px 3px rgba(0,0,0,0.06)' }}>
            <Statistic
              title="Tín chỉ đã tích lũy thành công"
              value={passedCredits}
              suffix={`/ ${totalCredits} tín chỉ`}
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
                Chương trình đào tạo ngành học
              </Title>
              <Text type="secondary" style={{ fontSize: 13 }}>
                Khung chương trình đào tạo chuẩn theo quyết định ban hành
              </Text>
            </div>
            <Button icon={<ReloadOutlined />} onClick={loadData} loading={loading}>
              Làm mới
            </Button>
          </div>
        }
      >
        {curriculum.length === 0 && !loading && !loadError ? (
          <Empty description="Không tìm thấy khung chương trình đào tạo." />
        ) : (
          <Table
            columns={columns}
            dataSource={curriculum}
            rowKey="subjectCode"
            loading={loading}
            pagination={{ pageSize: 10 }}
            bordered
          />
        )}
      </Card>
    </div>
  );
};

export default CurriculumPage;
