import React from 'react';
import { BrowserRouter } from 'react-router-dom';
import { ConfigProvider } from 'antd';
import viVN from 'antd/locale/vi_VN';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from './contexts/AuthContext';
import AppRoutes from './routes/AppRoutes';
import './styles/index.css';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      refetchOnWindowFocus: false,
      retry: 1,
    },
  },
});

export const App: React.FC = () => {
  return (
    <ConfigProvider
      locale={viVN}
      theme={{
        token: {
          colorPrimary: '#1d4ed8',
          colorInfo: '#2563eb',
          colorSuccess: '#16a34a',
          colorWarning: '#d97706',
          colorError: '#dc2626',
          borderRadius: 8,
          fontFamily: "system-ui, -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif",
          colorBgLayout: '#f4f6f9',
        },
        components: {
          Menu: {
            darkItemBg: 'transparent',
            darkItemSelectedBg: '#1d4ed8',
            darkItemColor: '#cbd5e1',
            darkItemSelectedColor: '#ffffff',
            darkItemHoverBg: 'rgba(255, 255, 255, 0.08)',
            itemBorderRadius: 6,
            itemMarginInline: 10,
          },
          Card: {
            headerFontSize: 15,
            headerHeight: 48,
          },
          Table: {
            headerBg: '#f8fafc',
            headerColor: '#1e293b',
            rowHoverBg: '#f1f5f9',
            borderColor: '#e2e8f0',
          },
          Button: {
            controlHeight: 36,
          },
        },
      }}
    >
      <QueryClientProvider client={queryClient}>
        <AuthProvider>
          <BrowserRouter>
            <AppRoutes />
          </BrowserRouter>
        </AuthProvider>
      </QueryClientProvider>
    </ConfigProvider>
  );
};

export default App;
