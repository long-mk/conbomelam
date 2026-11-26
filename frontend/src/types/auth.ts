export type UserRole = 'STUDENT' | 'TEACHER' | 'FINANCE' | 'ADMIN';

export interface UserProfile {
  id: string;
  username: string;
  fullName: string;
  email?: string;
  role: UserRole;
  roleDisplayName: string;
  avatarUrl?: string;
  studentCode?: string;
  departmentName?: string;
}

export interface BackendUserProfile {
  userId: number;
  username: string;
  displayName: string;
  role: string;
  roles: string[];
  studentId?: number;
  teacherId?: number;
  accountStatus: boolean;
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  accessToken: string;
  refreshToken?: string;
  tokenType: string;
  expiresIn?: number;
  user: BackendUserProfile;
}

export interface ApiResponse<T> {
  success: boolean;
  message?: string;
  data: T;
  timestamp?: string;
}
