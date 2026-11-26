import React, { useState } from 'react';
import { Card, Form, Input, Button, Typography, message } from 'antd';
import { UserOutlined, LockOutlined, LoginOutlined, SafetyCertificateOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../../contexts/AuthContext';

const { Title, Text } = Typography;

export const LoginPage: React.FC = () => {
  const [loading, setLoading] = useState(false);
  const { loginWithCredentials } = useAuth();
  const navigate = useNavigate();

  const handleFinish = async (values: { username: string; password: string }) => {
    setLoading(true);
    try {
      // Gọi API thực tế POST /api/v1/auth/login sang Spring Boot
      const userProfile = await loginWithCredentials(values.username, values.password);
      message.success(`Đăng nhập thành công! Xin chào ${userProfile.fullName} (${userProfile.roleDisplayName})`);
      navigate('/dashboard');
    } catch (err: unknown) {
      const axiosError = err as { response?: { data?: { message?: string } } };
      const errMsg = axiosError.response?.data?.message || 'Tên đăng nhập hoặc mật khẩu không chính xác';
      message.error(errMsg);
    } finally {
      setLoading(false);
    }
  };

  return (
    <Card
      style={{
        borderRadius: 16,
        boxShadow: '0 20px 25px -5px rgba(0, 0, 0, 0.3), 0 8px 10px -6px rgba(0, 0, 0, 0.2)',
        border: 'none',
      }}
      styles={{ body: { padding: '36px 32px' } }}
    >
      <div style={{ textAlign: 'center', marginBottom: 28 }}>
        <div
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            justifyContent: 'center',
            width: 54,
            height: 54,
            borderRadius: 12,
            backgroundColor: '#eff6ff',
            color: '#1d4ed8',
            fontSize: 26,
            marginBottom: 12,
          }}
        >
          <SafetyCertificateOutlined />
        </div>
        <Title level={3} style={{ marginBottom: 4, color: '#1e3a8a' }}>
          Cổng Đăng Nhập Hệ Thống
        </Title>
        <Text type="secondary" style={{ fontSize: 13 }}>
          Hệ Thống Quản Lý Đào Tạo & Thu Học Phí Tín Chỉ v4
        </Text>
      </div>

      <Form
        layout="vertical"
        onFinish={handleFinish}
        size="large"
      >
        <Form.Item
          name="username"
          label={<span style={{ fontWeight: 500 }}>Tên đăng nhập / Mã định danh</span>}
          rules={[{ required: true, message: 'Vui lòng nhập tên đăng nhập!' }]}
        >
          <Input
            autoComplete="username"
            prefix={<UserOutlined style={{ color: '#9ca3af' }} />}
            placeholder="Nhập tên đăng nhập được cấp"
          />
        </Form.Item>

        <Form.Item
          name="password"
          label={<span style={{ fontWeight: 500 }}>Mật khẩu</span>}
          rules={[{ required: true, message: 'Vui lòng nhập mật khẩu!' }]}
        >
          <Input.Password
            autoComplete="current-password"
            prefix={<LockOutlined style={{ color: '#9ca3af' }} />}
            placeholder="Nhập mật khẩu"
          />
        </Form.Item>

        <Form.Item style={{ marginTop: 24 }}>
          <Button
            type="primary"
            htmlType="submit"
            icon={<LoginOutlined />}
            loading={loading}
            block
            style={{
              height: 44,
              fontSize: 15,
              fontWeight: 600,
              borderRadius: 8,
              backgroundColor: '#1d4ed8',
            }}
          >
            Đăng nhập hệ thống
          </Button>
        </Form.Item>
      </Form>

      <Text type="secondary" style={{ display: 'block', marginTop: 16, textAlign: 'center', fontSize: 12 }}>
        Sử dụng tài khoản do đơn vị quản trị cấp. Liên hệ bộ phận hỗ trợ nếu bạn chưa có tài khoản hoặc cần đặt lại mật khẩu.
      </Text>
    </Card>
  );
};

export default LoginPage;
