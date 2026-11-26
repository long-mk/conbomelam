import React, { useState } from 'react';
import {
  Layout,
  Menu,
  Avatar,
  Dropdown,
  Tag,
  Typography,
  Space,
  Button,
  Modal,
  Form,
  Input,
  message,
} from 'antd';
import {
  HomeOutlined,
  BookOutlined,
  LineChartOutlined,
  FormOutlined,
  CheckCircleOutlined,
  CalendarOutlined,
  CreditCardOutlined,
  UserOutlined,
  LogoutOutlined,
  TeamOutlined,
  DollarOutlined,
  BellOutlined,
} from '@ant-design/icons';
import { useNavigate, useLocation, Outlet } from 'react-router-dom';
import { useAuth } from '../contexts/AuthContext';
import { authApi } from '../services/api';

const { Header, Sider, Content } = Layout;
const { Text } = Typography;

export const DashboardLayout: React.FC = () => {
  const [collapsed, setCollapsed] = useState(false);
  const [passwordModalOpen, setPasswordModalOpen] = useState(false);
  const [passwordSubmitting, setPasswordSubmitting] = useState(false);
  const [passwordForm] = Form.useForm();
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  // Navigation menus based on Role (matching Swing App v4)
  const getMenuItems = () => {
    const role = user?.role || 'STUDENT';

    if (role === 'STUDENT') {
      return [
        { key: '/dashboard', icon: <HomeOutlined />, label: 'Trang chủ' },
        { key: '/curriculum', icon: <BookOutlined />, label: 'Chương trình học' },
        { key: '/academic-history', icon: <LineChartOutlined />, label: 'Lịch sử học tập (GPA/CPA)' },
        { key: '/course-registration', icon: <FormOutlined />, label: 'Đăng ký học phần' },
        { key: '/registered-courses', icon: <CheckCircleOutlined />, label: 'Học phần đã đăng ký' },
        { key: '/schedule', icon: <CalendarOutlined />, label: 'Thời khóa biểu' },
        { key: '/tuition-payment', icon: <CreditCardOutlined />, label: 'Học phí & thanh toán' },
        { key: '/notifications', icon: <BellOutlined />, label: 'Thông báo' },
      ];
    }

    if (role === 'TEACHER') {
      return [
        { key: '/teacher/dashboard', icon: <HomeOutlined />, label: 'Tổng quan giảng viên' },
        { key: '/teacher/schedule', icon: <CalendarOutlined />, label: 'Lịch giảng dạy' },
        { key: '/teacher/classes', icon: <TeamOutlined />, label: 'Danh sách lớp học phần' },
        { key: '/teacher/grades', icon: <FormOutlined />, label: 'Nhập điểm sinh viên' },
        { key: '/teacher/advisor', icon: <TeamOutlined />, label: 'Cố vấn học tập' },
        { key: '/teacher/notifications', icon: <BellOutlined />, label: 'Thông báo' },
        { key: '/teacher/profile', icon: <UserOutlined />, label: 'Hồ sơ cá nhân' },
      ];
    }

    if (role === 'FINANCE') {
      return [
        { key: '/dashboard', icon: <HomeOutlined />, label: 'Trang chủ' },
        { key: '/finance/tuition-collection', icon: <DollarOutlined />, label: 'Thu học phí' },
        { key: '/finance/debt-report', icon: <LineChartOutlined />, label: 'Báo cáo công nợ' },
        { key: '/finance/tuition-rates', icon: <DollarOutlined />, label: 'Biểu giá tín chỉ' },
      ];
    }

    // ADMIN — vai trò Đào tạo (ACADEMIC) đã được gộp vào đây theo phương án 4 vai trò
    if (role === 'ADMIN') {
      return [
        { key: '/dashboard', icon: <HomeOutlined />, label: 'Trang chủ' },
        {
          type: 'group' as const,
          key: 'grp-academic',
          label: 'Đào tạo',
          children: [
            { key: '/academic/management', icon: <BookOutlined />, label: 'Quản lý đào tạo' },
            { key: '/academic/catalog', icon: <BookOutlined />, label: 'Danh mục đào tạo' },
            { key: '/academic/rules', icon: <FormOutlined />, label: 'Điều kiện & chương trình' },
          ],
        },
        {
          type: 'group' as const,
          key: 'grp-system',
          label: 'Hệ thống',
          children: [
            { key: '/admin/users', icon: <UserOutlined />, label: 'Quản lý người dùng' },
            { key: '/admin/grade-locks', icon: <CheckCircleOutlined />, label: 'Mở khóa sổ điểm' },
          ],
        },
      ];
    }
    return [{ key: '/dashboard', icon: <HomeOutlined />, label: 'Trang chủ' }];
  };

  const handleMenuClick = ({ key }: { key: string }) => {
    navigate(key);
  };

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const handleChangePassword = async (values: { oldPassword: string; newPassword: string }) => {
    setPasswordSubmitting(true);
    try {
      await authApi.changePassword(values);
      message.success('Đổi mật khẩu thành công.');
      setPasswordModalOpen(false);
      passwordForm.resetFields();
    } catch (err: unknown) {
      const axiosError = err as { response?: { data?: { message?: string } } };
      message.error(axiosError.response?.data?.message || 'Không thể đổi mật khẩu. Vui lòng thử lại.');
    } finally {
      setPasswordSubmitting(false);
    }
  };

  return (
    <Layout style={{ minHeight: '100vh' }}>
      {/* Sidebar - Matching dark navy tone from Swing v4 screenshot */}
      <Sider
        width={260}
        collapsible
        collapsed={collapsed}
        onCollapse={(value) => setCollapsed(value)}
        style={{
          backgroundColor: '#0c1d36',
          boxShadow: '2px 0 8px rgba(0, 0, 0, 0.15)',
        }}
      >
        {/* Brand / Logo Header */}
        <div
          style={{
            padding: '24px 20px',
            borderBottom: '1px solid rgba(255, 255, 255, 0.08)',
          }}
        >
          {!collapsed ? (
            <div>
              <div
                style={{
                  color: '#ffffff',
                  fontSize: 16,
                  fontWeight: 700,
                  letterSpacing: '0.5px',
                  textTransform: 'uppercase',
                }}
              >
                Quản Lý Đào Tạo
              </div>
              <div style={{ color: '#60a5fa', fontSize: 12, marginTop: 4 }}>
                Học phí & Tín chỉ v4 (Web Edition)
              </div>
            </div>
          ) : (
            <div style={{ textAlign: 'center', color: '#60a5fa', fontWeight: 700 }}>
              QLHP
            </div>
          )}
        </div>

        {/* Navigation Menu */}
        <div style={{ flex: 1, overflowY: 'auto', paddingTop: 8 }}>
          <Menu
            theme="dark"
            mode="inline"
            selectedKeys={[location.pathname]}
            items={getMenuItems()}
            onClick={handleMenuClick}
            style={{
              backgroundColor: 'transparent',
              fontSize: 14,
              borderRight: 0,
            }}
          />
        </div>

        {/* User Card at bottom of sidebar (As seen in Swing screen) */}
        {!collapsed && (
          <div
            style={{
              padding: '16px',
              backgroundColor: 'rgba(255, 255, 255, 0.04)',
              borderTop: '1px solid rgba(255, 255, 255, 0.08)',
              margin: '12px',
              borderRadius: 8,
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center' }}>
              <Avatar
                size="large"
                icon={<UserOutlined />}
                style={{ backgroundColor: '#2563eb', marginRight: 12 }}
              />
              <div style={{ overflow: 'hidden' }}>
                <div
                  style={{
                    color: '#ffffff',
                    fontWeight: 600,
                    fontSize: 14,
                    whiteSpace: 'nowrap',
                    textOverflow: 'ellipsis',
                    overflow: 'hidden',
                  }}
                >
                  {user?.fullName || 'Người dùng'}
                </div>
                <div style={{ color: '#93c5fd', fontSize: 12 }}>
                  {user?.roleDisplayName || 'Sinh viên'}
                </div>
              </div>
            </div>
          </div>
        )}
      </Sider>

      {/* Main Layout Area */}
      <Layout>
        {/* Top Header */}
        <Header
          style={{
            backgroundColor: '#ffffff',
            padding: '0 24px',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            boxShadow: '0 1px 4px rgba(0, 0, 0, 0.05)',
            borderBottom: '1px solid #e5e7eb',
            height: 64,
          }}
        >
          {/* Left Title / Breadcrumbs info */}
          <div style={{ display: 'flex', alignItems: 'center', gap: 16 }}>
            <Tag color="blue" style={{ fontSize: 13, padding: '2px 10px', borderRadius: 4 }}>
              {user?.roleDisplayName}
            </Tag>
          </div>

          {/* Account controls */}
          <Space size="middle">
            {(user?.role === 'TEACHER' || user?.role === 'STUDENT') && (
              <Button
                type="text"
                aria-label="Mở thông báo"
                icon={<BellOutlined style={{ fontSize: 18, color: '#4b5563' }} />}
                onClick={() => navigate(user.role === 'TEACHER' ? '/teacher/notifications' : '/notifications')}
              />
            )}

            <Dropdown
              menu={{
                items: [
                  {
                    key: 'profile',
                    icon: <UserOutlined />,
                    label: 'Đổi mật khẩu',
                    onClick: () => setPasswordModalOpen(true),
                  },
                  {
                    key: 'logout',
                    icon: <LogoutOutlined />,
                    danger: true,
                    label: 'Đăng xuất',
                    onClick: handleLogout,
                  },
                ],
              }}
              placement="bottomRight"
            >
              <Space style={{ cursor: 'pointer' }}>
                <Avatar style={{ backgroundColor: '#1d4ed8' }}>
                  {user?.fullName?.charAt(0) || 'U'}
                </Avatar>
                <Text strong style={{ fontSize: 13 }}>
                  {user?.fullName}
                </Text>
              </Space>
            </Dropdown>
          </Space>
        </Header>

        <Modal
          title="Đổi mật khẩu"
          open={passwordModalOpen}
          onCancel={() => { setPasswordModalOpen(false); passwordForm.resetFields(); }}
          onOk={() => passwordForm.submit()}
          confirmLoading={passwordSubmitting}
          okText="Cập nhật mật khẩu"
          cancelText="Hủy"
          destroyOnHidden
        >
          <Form form={passwordForm} layout="vertical" onFinish={handleChangePassword}>
            <Form.Item name="oldPassword" label="Mật khẩu hiện tại" rules={[{ required: true, message: 'Nhập mật khẩu hiện tại.' }]}>
              <Input.Password autoComplete="current-password" />
            </Form.Item>
            <Form.Item name="newPassword" label="Mật khẩu mới" rules={[{ required: true, message: 'Nhập mật khẩu mới.' }, { min: 8, message: 'Mật khẩu phải có ít nhất 8 ký tự.' }]}>
              <Input.Password autoComplete="new-password" />
            </Form.Item>
            <Form.Item
              name="confirmPassword"
              label="Nhập lại mật khẩu mới"
              dependencies={['newPassword']}
              rules={[
                { required: true, message: 'Nhập lại mật khẩu mới.' },
                ({ getFieldValue }) => ({ validator(_, value) { return !value || getFieldValue('newPassword') === value ? Promise.resolve() : Promise.reject(new Error('Mật khẩu nhập lại không khớp.')); } }),
              ]}
            >
              <Input.Password autoComplete="new-password" />
            </Form.Item>
          </Form>
        </Modal>

        {/* Dynamic Content */}
        <Content
          style={{
            margin: '20px 24px',
            minHeight: 280,
            overflow: 'initial',
          }}
        >
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  );
};

export default DashboardLayout;
