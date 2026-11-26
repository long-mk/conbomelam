import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';
import { message } from 'antd';
import { ApiResponse, BackendUserProfile, LoginRequest, LoginResponse } from '../types/auth';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1';

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Request interceptor: Gắn JWT token vào Header Authorization
apiClient.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    const token = sessionStorage.getItem('access_token');
    if (token && config.headers) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error: AxiosError) => {
    return Promise.reject(error);
  }
);

// Response interceptor: Bắt và thông báo lỗi toàn cục
apiClient.interceptors.response.use(
  (response) => {
    return response;
  },
  (error: AxiosError<{ message?: string; error?: string }>) => {
    if (error.response) {
      const status = error.response.status;
      const errorMessage = error.response.data?.message || error.response.data?.error || 'Đã có lỗi xảy ra';

      if (status === 401) {
        if (window.location.pathname !== '/login') {
          message.warning('Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.');
          sessionStorage.removeItem('access_token');
          localStorage.removeItem('access_token');
          localStorage.removeItem('current_user');
          window.location.href = '/login';
        }
      } else if (status === 403) {
        message.error(errorMessage || 'Bạn không có quyền thực hiện thao tác này.');
      } else if (status === 404) {
        message.error(`Không tìm thấy dữ liệu: ${errorMessage}`);
      } else if (status >= 500) {
        message.error(`Lỗi hệ thống máy chủ (${status}): ${errorMessage}`);
      }
    } else if (error.request) {
      message.error('Không thể kết nối đến máy chủ Backend (Spring Boot).');
    }
    return Promise.reject(error);
  }
);

// --- Auth APIs ---
export const authApi = {
  login: async (credentials: LoginRequest): Promise<LoginResponse> => {
    const response = await apiClient.post<ApiResponse<LoginResponse>>('/auth/login', credentials);
    return response.data.data;
  },

  getCurrentUser: async (): Promise<BackendUserProfile> => {
    const response = await apiClient.get<ApiResponse<BackendUserProfile>>('/auth/me');
    return response.data.data;
  },

  changePassword: async (passwords: { oldPassword: string; newPassword: string }): Promise<void> => {
    await apiClient.post<ApiResponse<void>>('/auth/change-password', passwords);
  },
};

// --- Registration & Student APIs ---
export interface RegistrationPeriod {
  periodId: number;
  semesterId: number;
  periodName: string;
  semesterLabel: string;
  minCredits: number;
  maxCredits: number;
}

export interface CourseSection {
  sectionId: number;
  sectionCode: string;
  subjectCode: string;
  subjectName: string;
  credits: number;
  teacherName: string;
  availableSeats: number;
  schedule: string;
  isRegistered?: boolean;
  enrollmentId?: number;
}

export interface Enrollment {
  enrollmentId: number;
  sectionId: number;
  subjectCode: string;
  subjectName: string;
  credits: number;
  sectionCode: string;
  teacherName: string;
  semesterLabel: string;
  enrollmentStatus: string;
  registrationPeriodId: number;
  semesterId: number;
}

export interface ScheduleItem {
  subjectCode: string;
  subjectName: string;
  sectionCode: string;
  dayOfWeek: number;
  startPeriod: number;
  endPeriod: number;
  startWeek: number;
  endWeek: number;
  weekPattern: string;
  roomCode: string;
  teacherName: string;
}

export interface CurriculumItem {
  subjectId: number;
  subjectCode: string;
  subjectName: string;
  credits: number;
  semesterPlan: number;
  courseType: string;
  prerequisite?: string;
  status: string;
}

export const registrationApi = {
  getPeriods: async (): Promise<RegistrationPeriod[]> => {
    const res = await apiClient.get<ApiResponse<RegistrationPeriod[]>>('/registrations/periods');
    return res.data.data;
  },

  getSections: async (periodId: number): Promise<CourseSection[]> => {
    const res = await apiClient.get<ApiResponse<CourseSection[]>>(`/registrations/sections?periodId=${periodId}`);
    return res.data.data;
  },

  register: async (sectionId: number, periodId: number): Promise<void> => {
    await apiClient.post<ApiResponse<void>>('/registrations/register', { sectionId, periodId });
  },

  cancel: async (enrollmentId: number, reason?: string): Promise<void> => {
    await apiClient.post<ApiResponse<void>>(`/registrations/cancel/${enrollmentId}`, { reason: reason || 'Hủy môn' });
  },

  getMyCourses: async (semesterId?: number): Promise<Enrollment[]> => {
    const url = semesterId ? `/registrations/my-courses?semesterId=${semesterId}` : '/registrations/my-courses';
    const res = await apiClient.get<ApiResponse<Enrollment[]>>(url);
    return res.data.data;
  },

  getTimetable: async (semesterId?: number): Promise<ScheduleItem[]> => {
    const url = semesterId ? `/registrations/timetable?semesterId=${semesterId}` : '/registrations/timetable';
    const res = await apiClient.get<ApiResponse<ScheduleItem[]>>(url);
    return res.data.data;
  },

  getCurriculum: async (): Promise<CurriculumItem[]> => {
    const res = await apiClient.get<ApiResponse<CurriculumItem[]>>('/registrations/curriculum');
    return res.data.data;
  },

  getAlternativeSections: async (enrollmentId: number): Promise<CourseSection[]> => {
    const res = await apiClient.get<ApiResponse<CourseSection[]>>(`/registrations/alternative-sections?enrollmentId=${enrollmentId}`);
    return res.data.data;
  },

  changeSection: async (enrollmentId: number, newSectionId: number): Promise<void> => {
    await apiClient.post<ApiResponse<void>>('/registrations/change-section', { enrollmentId, newSectionId });
  },
};

export interface StudentTuition {
  tuitionId: number;
  studentCode: string;
  studentName: string;
  semesterId: number;
  semesterLabel: string;
  totalCredits: number;
  grossAmount: number;
  netAmount: number;
  paidAmount: number;
  balance: number;
  tuitionStatus: string;
  locked: boolean;
  dueDate?: string;
}

export interface Receipt {
  receiptId: number;
  receiptCode: string;
  semesterId: number;
  semesterLabel: string;
  studentId: number;
  studentCode: string;
  studentName: string;
  email?: string;
  className: string;
  majorName: string;
  amountPaid: number;
  amountInWords?: string;
  paymentMethod: string;
  paymentStatus: string;
  paymentDate: string;
  referenceCode?: string;
  note?: string;
  verifiedByName?: string;
  verificationReason?: string;
  netAmount: number;
  tuitionPaidAmount: number;
}

export interface PaymentRequestCreate {
  semesterId: number;
  amount: number;
  paymentMethod: string;
  referenceCode?: string;
  note?: string;
}

export interface DirectPaymentRequest {
  studentId: number;
  semesterId: number;
  amount: number;
  paymentMethod?: string;
  referenceCode?: string;
  note?: string;
}

export interface DebtReportItem {
  tuitionId: number;
  studentId: number;
  studentCode: string;
  studentName: string;
  className: string;
  semesterLabel: string;
  totalCredits: number;
  netAmount: number;
  paidAmount: number;
  debtAmount: number;
  tuitionStatus: string;
  tuitionBlocked: boolean;
  locked: boolean;
}

export interface DebtSummary {
  totalGross: number;
  totalPaid: number;
  totalDebt: number;
  totalStudentsInDebt: number;
  totalStudentsBlocked: number;
}

export interface FinanceSemester { semesterId: number; label: string; status: string }

export interface TeacherSemester { semesterId: number; label: string; status: string }
export interface TeachingScheduleItem {
  sectionId: number; sectionCode: string; subjectCode: string; subjectName: string;
  dayOfWeek: number; startPeriod: number; endPeriod: number; startWeek: number; endWeek: number;
  weekPattern: string; roomCode: string; building: string; semesterLabel: string;
}
export interface TeachingSection {
  sectionId: number; sectionCode: string; subjectCode: string; subjectName: string; credits: number;
  semesterId: number; semesterLabel: string; sectionType: string; currentStudents: number;
  maxStudents: number; sectionStatus: string; schedule: string; gradeLocked: boolean;
}
export interface TeacherRosterItem {
  studentId: number; studentCode: string; studentName: string; className: string;
  enrollmentStatus: string; registrationType: string;
}
export interface GradeItem {
  studentId: number; studentCode: string; studentName: string; className: string; attemptNo: number;
  processGrade: number | null; examGrade: number | null; grade10: number | null; grade4: number | null;
  letterGrade: string | null; passed: boolean | null; recordedBy: string | null; recordedAt: string | null;
  sectionLocked: boolean;
}
export interface GradeSaveItem { studentId: number; processGrade: number | null; examGrade: number | null }
export interface AdvisedClass {
  classId: number; className: string; majorName: string; cohortCode: string; academicYear: string | null; studentCount: number;
}
export interface Advisee {
  studentId: number; studentCode: string; studentName: string; dateOfBirth: string | null; gender: string;
  email: string; academicStatus: string; tuitionBlocked: boolean; accumulatedCredits: number;
  cpa10: number | null; cpa4: number | null; classification: string; failedSubjectsCount: number;
}
export interface GradeHistoryItem {
  subjectCode: string; subjectName: string; credits: number; semesterLabel: string; attemptNo: number;
  processGrade: number | null; examGrade: number | null; grade10: number | null; grade4: number | null;
  letterGrade: string | null; passed: boolean;
}
export interface LockedGradeSection {
  sectionId: number; sectionCode: string; subjectCode: string; subjectName: string; teacherName: string | null; semesterLabel: string;
}
export interface LockedGradeSectionResult {
  sections: LockedGradeSection[];
  /* totalMatched = tong so dong thoa dieu kien TRUOC khi TOP cat. Dung de canh bao
     "dang hien thi M/T" thay im lang an het du lieu ngoai tran. */
  totalMatched: number;
  limit: number;
}
export interface PaymentConfig {
  qrUrl: string;
  bankName: string;
  accountNumber: string;
  accountHolder: string;
}
export interface AcademicSummary { accumulatedCredits: number; cpa10: number | null; cpa4: number | null; classification: string; failedSubjectsCount: number }
export interface TeacherProfile { teacherId: number; teacherCode: string; teacherName: string; email: string; phone: string | null; degree: string | null; maxTeachingHours: number | null; active: boolean; facultyCode: string | null; facultyName: string | null; username: string }
export interface TeacherProfileUpdate { teacherName: string; email: string; phone?: string }
export interface TeacherDashboardStats { assignedSectionsCount: number; totalActiveStudents: number; gradedStudentsCount: number; totalMaxCapacity: number; unreadNotificationsCount: number; advisedClassesCount: number; advisedStudentsCount: number }
export interface TeacherNotification { notificationId: number; title: string; message: string; channel: string; status: string; createdAt: string; readAt: string | null }

export const tuitionApi = {
  getMyTuition: async (): Promise<StudentTuition[]> => {
    const res = await apiClient.get<ApiResponse<StudentTuition[]>>('/tuition/my-tuition');
    return res.data.data;
  },

  getMyReceipts: async (): Promise<Receipt[]> => {
    const res = await apiClient.get<ApiResponse<Receipt[]>>('/tuition/my-receipts');
    return res.data.data;
  },

  /* Ngan hang / STK / URL QR doc tu cau hinh backend, khong con hardcode trong .tsx. */
  getPaymentConfig: async (): Promise<PaymentConfig> => {
    const res = await apiClient.get<ApiResponse<PaymentConfig>>('/tuition/payment-config');
    return res.data.data;
  },

  requestPayment: async (data: PaymentRequestCreate): Promise<Receipt> => {
    const res = await apiClient.post<ApiResponse<Receipt>>('/tuition/request-payment', data);
    return res.data.data;
  },

  getReceiptDetail: async (receiptId: number): Promise<Receipt> => {
    const res = await apiClient.get<ApiResponse<Receipt>>(`/tuition/receipts/${receiptId}`);
    return res.data.data;
  },
};

export const financeApi = {
  getTuitionRates: async (): Promise<any[]> => (await apiClient.get<ApiResponse<any[]>>('/finance/tuition-rates')).data.data,
  createTuitionRate: async (body: object): Promise<void> => { await apiClient.post('/finance/tuition-rates', body); },
  getSemesters: async (): Promise<FinanceSemester[]> => (await apiClient.get<ApiResponse<FinanceSemester[]>>('/finance/semesters')).data.data,
  lockTuitionSnapshot: async (tuitionId: number): Promise<number> => {
    const res = await apiClient.post<ApiResponse<number>>(`/finance/tuition-snapshot/${tuitionId}`);
    return res.data.data;
  },

  getPendingVerifications: async (): Promise<Receipt[]> => {
    const res = await apiClient.get<ApiResponse<Receipt[]>>('/finance/verifications');
    return res.data.data;
  },

  verifyPayment: async (receiptId: number, approve: boolean, reason?: string): Promise<void> => {
    await apiClient.post<ApiResponse<void>>('/finance/verify', { receiptId, approve, reason });
  },

  directCollection: async (data: DirectPaymentRequest): Promise<Receipt> => {
    const res = await apiClient.post<ApiResponse<Receipt>>('/finance/direct-collection', data);
    return res.data.data;
  },

  getAllReceipts: async (semesterId?: number, status?: string, keyword?: string): Promise<Receipt[]> => {
    const params = new URLSearchParams();
    if (semesterId) params.append('semesterId', semesterId.toString());
    if (status) params.append('status', status);
    if (keyword) params.append('keyword', keyword);
    const res = await apiClient.get<ApiResponse<Receipt[]>>(`/finance/receipts?${params.toString()}`);
    return res.data.data;
  },

  getReceiptDetail: async (receiptId: number): Promise<Receipt> => {
    const res = await apiClient.get<ApiResponse<Receipt>>(`/finance/receipts/${receiptId}`);
    return res.data.data;
  },

  getDebtReport: async (semesterId?: number, keyword?: string, balanceStatus?:string, registrationStatus?:string): Promise<DebtReportItem[]> => {
    const params = new URLSearchParams();
    if (semesterId) params.append('semesterId', semesterId.toString());
    if (keyword) params.append('keyword', keyword);
    if (balanceStatus) params.append('balanceStatus', balanceStatus);
    if (registrationStatus) params.append('registrationStatus', registrationStatus);
    const res = await apiClient.get<ApiResponse<DebtReportItem[]>>(`/finance/debt-report?${params.toString()}`);
    return res.data.data;
  },

  getDebtSummary: async (semesterId?: number, keyword?: string, balanceStatus?: string, registrationStatus?: string): Promise<DebtSummary> => {
    const params = new URLSearchParams();
    if (semesterId) params.append('semesterId', semesterId.toString());
    if (keyword) params.append('keyword', keyword);
    if (balanceStatus) params.append('balanceStatus', balanceStatus);
    if (registrationStatus) params.append('registrationStatus', registrationStatus);
    const res = await apiClient.get<ApiResponse<DebtSummary>>(`/finance/debt-summary?${params.toString()}`);
    return res.data.data;
  },

  scanDebtAndBlock: async (semesterId?: number): Promise<number> => {
    const url = semesterId ? `/finance/scan-and-block?semesterId=${semesterId}` : '/finance/scan-and-block';
    const res = await apiClient.post<ApiResponse<number>>(url);
    return res.data.data;
  },

  unlockPaid: async (): Promise<number> => {
    const res = await apiClient.post<ApiResponse<number>>('/finance/unlock-paid');
    return res.data.data;
  },

  setStudentBlock: async (studentId: number, blocked: boolean, reason?: string): Promise<void> => {
    await apiClient.post<ApiResponse<void>>('/finance/student-block', { studentId, blocked, reason });
  },

  /* Điều chỉnh giảm tiền đã thu (hoàn/bù trừ ngoài hệ thống) - không phải VOID biên lai. */
  adjustPaidAmount: async (data: { studentId: number; semesterId: number; amount: number; reason: string }): Promise<void> => {
    await apiClient.post<ApiResponse<void>>('/finance/tuition-adjustment', data);
  },
};

export const teacherApi = {
  getProfile: async (): Promise<TeacherProfile> => (await apiClient.get<ApiResponse<TeacherProfile>>('/teacher/profile')).data.data,
  updateProfile: async (data: TeacherProfileUpdate): Promise<void> => { await apiClient.put('/teacher/profile', data); },
  getDashboard: async (semesterId?: number): Promise<TeacherDashboardStats> => {
    const params = semesterId ? `?semesterId=${semesterId}` : '';
    return (await apiClient.get<ApiResponse<TeacherDashboardStats>>(`/teacher/dashboard${params}`)).data.data;
  },
  getNotifications: async (status = 'ALL'): Promise<TeacherNotification[]> => (await apiClient.get<ApiResponse<TeacherNotification[]>>(`/teacher/notifications?status=${status}`)).data.data,
  markNotificationRead: async (notificationId: number): Promise<void> => { await apiClient.patch(`/teacher/notifications/${notificationId}/read`); },
  markAllNotificationsRead: async (): Promise<number> => (await apiClient.post<ApiResponse<number>>('/teacher/notifications/read-all')).data.data,
  getSemesters: async (): Promise<TeacherSemester[]> => (await apiClient.get<ApiResponse<TeacherSemester[]>>('/teacher/semesters')).data.data,
  getSchedule: async (semesterId?: number): Promise<TeachingScheduleItem[]> => {
    const params = semesterId ? `?semesterId=${semesterId}` : '';
    return (await apiClient.get<ApiResponse<TeachingScheduleItem[]>>(`/teacher/schedule${params}`)).data.data;
  },
  getSections: async (semesterId?: number, status?: string, keyword?: string): Promise<TeachingSection[]> => {
    const params = new URLSearchParams();
    if (semesterId) params.set('semesterId', String(semesterId));
    if (status) params.set('status', status);
    if (keyword) params.set('keyword', keyword);
    return (await apiClient.get<ApiResponse<TeachingSection[]>>(`/teacher/sections?${params}`)).data.data;
  },
  getRoster: async (sectionId: number): Promise<TeacherRosterItem[]> => (await apiClient.get<ApiResponse<TeacherRosterItem[]>>(`/teacher/sections/${sectionId}/roster`)).data.data,
  getGrades: async (sectionId: number): Promise<GradeItem[]> => (await apiClient.get<ApiResponse<GradeItem[]>>(`/teacher/sections/${sectionId}/grades`)).data.data,
  saveGrades: async (sectionId: number, grades: GradeSaveItem[]): Promise<number> =>
    (await apiClient.put<ApiResponse<number>>(`/teacher/sections/${sectionId}/grades`, grades)).data.data,
  lockGrades: async (sectionId: number): Promise<void> => { await apiClient.post(`/teacher/sections/${sectionId}/lock-grades`); },
  getAdvisedClasses: async (): Promise<AdvisedClass[]> => (await apiClient.get<ApiResponse<AdvisedClass[]>>('/teacher/advisor/classes')).data.data,
  getAdvisees: async (classId: number): Promise<Advisee[]> => (await apiClient.get<ApiResponse<Advisee[]>>(`/teacher/advisor/classes/${classId}/students`)).data.data,
  getHistory: async (classId: number, studentId: number): Promise<GradeHistoryItem[]> =>
    (await apiClient.get<ApiResponse<GradeHistoryItem[]>>(`/teacher/advisor/classes/${classId}/students/${studentId}/history`)).data.data,
};

export const adminGradeApi = {
  getLockedSections: async (semesterId?: number): Promise<LockedGradeSectionResult> => (await apiClient.get<ApiResponse<LockedGradeSectionResult>>('/admin/grade-locks', { params: semesterId ? { semesterId } : {} })).data.data,
  unlock: async (sectionId: number, reason: string): Promise<void> => { await apiClient.post(`/admin/grade-locks/${sectionId}/unlock`, null, { params: { reason } }); },
};

export const academicAdminApi = {
  semesters: async () => (await apiClient.get<ApiResponse<any[]>>('/academic/semesters')).data.data,
  createSemester: async (body: object) => (await apiClient.post<ApiResponse<number>>('/academic/semesters', body)).data.data,
  setSemesterStatus: async (id: number, status: string) => { await apiClient.patch(`/academic/semesters/${id}/status`, null, { params: { status } }); },
  periods: async () => (await apiClient.get<ApiResponse<any[]>>('/academic/periods')).data.data,
  createPeriod: async (body: object) => (await apiClient.post<ApiResponse<number>>('/academic/periods', body)).data.data,
  setPeriodStatus: async (id: number, status: string) => { await apiClient.patch(`/academic/periods/${id}/status`, null, { params: { status } }); },
  choices: async (type: 'subjects'|'teachers'|'rooms'|'majors') => (await apiClient.get<ApiResponse<any[]>>(`/academic/choices/${type}`)).data.data,
  sections: async (params?: object) => (await apiClient.get<ApiResponse<any[]>>('/academic/sections', { params })).data.data,
  createSection: async (body: object) => (await apiClient.post<ApiResponse<number>>('/academic/sections', body)).data.data,
  openSection: async (id: number) => { await apiClient.post(`/academic/sections/${id}/open`); },
  schedules: async (id:number) => (await apiClient.get<ApiResponse<any[]>>(`/academic/sections/${id}/schedules`)).data.data,
  addSchedule: async (id:number,body:object) => { await apiClient.post(`/academic/sections/${id}/schedules`,body); },
  removeSchedule: async (id:number,scheduleId:number) => { await apiClient.delete(`/academic/sections/${id}/schedules/${scheduleId}`); },
  lockSection: async (id:number) => { await apiClient.post(`/academic/sections/${id}/lock`); },
  cancelSection: async (id:number,reason:string) => (await apiClient.post<ApiResponse<number>>(`/academic/sections/${id}/cancel`,null,{params:{reason}})).data.data,
  catalog: async (entity:string) => (await apiClient.get<ApiResponse<any[]>>(`/academic/catalog/${entity}`)).data.data,
  catalogChoices: async (entity:string) => (await apiClient.get<ApiResponse<any[]>>(`/academic/catalog/choices/${entity}`)).data.data,
  createCatalog: async (entity:string,body:object) => { await apiClient.post(`/academic/catalog/${entity}`,body); },
  catalogStatus: async (entity:string,id:number,status:string|boolean) => { await apiClient.patch(`/academic/catalog/${entity}/${id}/status`,null,{params:{status}}); },
  prerequisites: async () => (await apiClient.get<ApiResponse<any[]>>('/academic/rules/prerequisites')).data.data,
  createPrerequisite: async (body:object) => { await apiClient.post('/academic/rules/prerequisites',body); },
  deletePrerequisite: async (id:number) => { await apiClient.delete(`/academic/rules/prerequisites/${id}`); },
  curricula: async () => (await apiClient.get<ApiResponse<any[]>>('/academic/rules/curricula')).data.data,
  curriculumDetails: async (id:number) => (await apiClient.get<ApiResponse<any[]>>(`/academic/rules/curricula/${id}/details`)).data.data,
  createCurriculum: async (body:object) => (await apiClient.post<ApiResponse<number>>('/academic/rules/curricula',body)).data.data,
  addCurriculumDetail: async (id:number,body:object) => { await apiClient.post(`/academic/rules/curricula/${id}/details`,body); },
  removeCurriculumDetail: async (id:number,detailId:number) => { await apiClient.delete(`/academic/rules/curricula/${id}/details/${detailId}`); },
  approveCurriculum: async (id:number) => { await apiClient.post(`/academic/rules/curricula/${id}/approve`); },
};

export const adminUserApi = {
  students: async (keyword?: string) => (await apiClient.get<ApiResponse<any[]>>('/admin/users/students',{params:{keyword}})).data.data,
  teachers: async (keyword?: string) => (await apiClient.get<ApiResponse<any[]>>('/admin/users/teachers',{params:{keyword}})).data.data,
  setAccountStatus: async (userId:number,active:boolean) => { await apiClient.patch(`/admin/users/accounts/${userId}/status`,{active}); },
  resetPassword: async (userId:number,newPassword:string) => { await apiClient.post(`/admin/users/accounts/${userId}/reset-password`,{newPassword}); },
  resetStudentPassword: async (userId:number) => { await apiClient.post(`/admin/users/accounts/${userId}/reset-student-password`); },
  classes: async () => (await apiClient.get<ApiResponse<any[]>>('/admin/users/classes')).data.data,
  createStudent: async (body:object) => { await apiClient.post('/admin/users/students',body); },
  updateStudent: async (id:number,body:object) => { await apiClient.put(`/admin/users/students/${id}`,body); },
  setStudentStatus: async (id:number,body:object) => { await apiClient.patch(`/admin/users/students/${id}/status`,body); },
  createTeacher: async (body:object) => { await apiClient.post('/admin/users/teachers',body); },
  updateTeacher: async (id:number,body:object) => { await apiClient.put(`/admin/users/teachers/${id}`,body); },
  deactivateTeacher: async (id:number) => { await apiClient.delete(`/admin/users/teachers/${id}`); },
  provisionStudentAccounts: async () => (await apiClient.post<ApiResponse<number>>('/admin/users/accounts/provision-students')).data.data,
};

export const studentAcademicApi = {
  getSummary: async (): Promise<AcademicSummary> => (await apiClient.get<ApiResponse<AcademicSummary>>('/student/academic-history/summary')).data.data,
  getHistory: async (): Promise<GradeHistoryItem[]> => (await apiClient.get<ApiResponse<GradeHistoryItem[]>>('/student/academic-history')).data.data,
};

export const studentNotificationApi = {
  getNotifications: async (status = 'ALL'): Promise<TeacherNotification[]> => (await apiClient.get<ApiResponse<TeacherNotification[]>>(`/student/notifications?status=${status}`)).data.data,
  markRead: async (notificationId: number): Promise<void> => { await apiClient.patch(`/student/notifications/${notificationId}/read`); },
  markAllRead: async (): Promise<number> => (await apiClient.post<ApiResponse<number>>('/student/notifications/read-all')).data.data,
};

export default apiClient;
