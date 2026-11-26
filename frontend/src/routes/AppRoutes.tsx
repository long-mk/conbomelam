import React from 'react';
import { Routes, Route, Navigate } from 'react-router-dom';
import { Spin } from 'antd';
import AuthLayout from '../layouts/AuthLayout';
import DashboardLayout from '../layouts/DashboardLayout';
import LoginPage from '../pages/auth/LoginPage';
import DashboardPage from '../pages/dashboard/DashboardPage';
import CourseRegistrationPage from '../pages/course-registration/CourseRegistrationPage';
import RegisteredCoursesPage from '../pages/student/RegisteredCoursesPage';
import SchedulePage from '../pages/student/SchedulePage';
import CurriculumPage from '../pages/student/CurriculumPage';
import TuitionPaymentPage from '../pages/student/TuitionPaymentPage';
import AcademicHistoryPage from '../pages/student/AcademicHistoryPage';
import StudentNotificationsPage from '../pages/student/StudentNotificationsPage';
import FinanceCollectionPage from '../pages/finance/FinanceCollectionPage';
import FinanceDebtReportPage from '../pages/finance/FinanceDebtReportPage';
import FinanceTuitionRatesPage from '../pages/finance/FinanceTuitionRatesPage';
import TeacherPortalPage from '../pages/teacher/TeacherPortalPage';
import AdminGradeLocksPage from '../pages/admin/AdminGradeLocksPage';
import AcademicManagementPage from '../pages/academic/AcademicManagementPage';
import AcademicCatalogPage from '../pages/academic/AcademicCatalogPage';
import AcademicRulesPage from '../pages/academic/AcademicRulesPage';
import AdminUsersPage from '../pages/admin/AdminUsersPage';
import NotFoundPage from '../pages/common/NotFoundPage';
import { useAuth } from '../contexts/AuthContext';

// Protected Route wrapper
const ProtectedRoute: React.FC<{ children: React.ReactNode; allowedRoles?: string[] }> = ({ children, allowedRoles }) => {
  const { isAuthenticated, authReady, user } = useAuth();
  if (!authReady) return <Spin fullscreen tip="Đang xác thực phiên đăng nhập..." />;
  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }
  if (allowedRoles && (!user || !allowedRoles.includes(user.role))) {
    return <Navigate to="/dashboard" replace />;
  }
  return <>{children}</>;
};

export const AppRoutes: React.FC = () => {
  return (
    <Routes>
      {/* Public Auth Routes */}
      <Route element={<AuthLayout />}>
        <Route path="/login" element={<LoginPage />} />
      </Route>

      {/* Protected Main App Routes */}
      <Route
        element={
          <ProtectedRoute>
            <DashboardLayout />
          </ProtectedRoute>
        }
      >
        <Route path="/" element={<Navigate to="/dashboard" replace />} />
        <Route path="/dashboard" element={<DashboardPage />} />

        {/* Student Portal Real Routes */}
        <Route path="/course-registration" element={<ProtectedRoute allowedRoles={['STUDENT']}><CourseRegistrationPage /></ProtectedRoute>} />
        <Route path="/registered-courses" element={<ProtectedRoute allowedRoles={['STUDENT']}><RegisteredCoursesPage /></ProtectedRoute>} />
        <Route path="/schedule" element={<ProtectedRoute allowedRoles={['STUDENT']}><SchedulePage /></ProtectedRoute>} />
        <Route path="/curriculum" element={<ProtectedRoute allowedRoles={['STUDENT']}><CurriculumPage /></ProtectedRoute>} />

        <Route path="/academic-history" element={<ProtectedRoute allowedRoles={['STUDENT']}><AcademicHistoryPage /></ProtectedRoute>} />
        <Route path="/tuition-payment" element={<ProtectedRoute allowedRoles={['STUDENT']}><TuitionPaymentPage /></ProtectedRoute>} />
        <Route path="/notifications" element={<ProtectedRoute allowedRoles={['STUDENT']}><StudentNotificationsPage /></ProtectedRoute>} />

        {/* Teacher Routes */}
        <Route path="/teacher/*" element={<ProtectedRoute allowedRoles={['TEACHER']}><TeacherPortalPage /></ProtectedRoute>} />

        {/* Finance Routes */}
        <Route path="/finance/tuition-collection" element={<ProtectedRoute allowedRoles={['FINANCE']}><FinanceCollectionPage /></ProtectedRoute>} />
        <Route path="/finance/debt-report" element={<ProtectedRoute allowedRoles={['FINANCE']}><FinanceDebtReportPage /></ProtectedRoute>} />
        <Route path="/finance/tuition-rates" element={<ProtectedRoute allowedRoles={['FINANCE']}><FinanceTuitionRatesPage /></ProtectedRoute>} />
        <Route
          path="/finance/*"
          element={<Navigate to="/finance/tuition-collection" replace />}
        />

        <Route path="/academic/management" element={<ProtectedRoute allowedRoles={['ADMIN']}><AcademicManagementPage /></ProtectedRoute>} />
        <Route path="/academic/catalog" element={<ProtectedRoute allowedRoles={['ADMIN']}><AcademicCatalogPage /></ProtectedRoute>} />
        <Route path="/academic/rules" element={<ProtectedRoute allowedRoles={['ADMIN']}><AcademicRulesPage /></ProtectedRoute>} />
        <Route path="/academic/*" element={<Navigate to="/academic/management" replace />} />
        <Route path="/admin/users" element={<ProtectedRoute allowedRoles={['ADMIN']}><AdminUsersPage /></ProtectedRoute>} />
        <Route path="/admin/grade-locks" element={<ProtectedRoute allowedRoles={['ADMIN']}><AdminGradeLocksPage /></ProtectedRoute>} />
        <Route path="/admin/*" element={<Navigate to="/admin/grade-locks" replace />} />

        {/* 404 Inside Dashboard */}
        <Route path="*" element={<NotFoundPage />} />
      </Route>

      {/* Fallback 404 */}
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
};

export default AppRoutes;
