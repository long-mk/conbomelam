import React, { createContext, useContext, useEffect, useState } from 'react';
import { UserProfile, UserRole, BackendUserProfile } from '../types/auth';
import { authApi } from '../services/api';

interface AuthContextType {
  user: UserProfile | null;
  token: string | null;
  isAuthenticated: boolean;
  authReady: boolean;
  loginWithCredentials: (username: string, password: string) => Promise<UserProfile>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

const roleNames: Record<UserRole, string> = {
  STUDENT: 'Sinh viên',
  TEACHER: 'Giảng viên',
  FINANCE: 'Kế toán tài vụ',
  ADMIN: 'Quản trị viên',
};

const toUserProfile = (profile: BackendUserProfile): UserProfile => {
  const role = profile.role as UserRole;
  return {
    id: String(profile.userId),
    username: profile.username,
    fullName: profile.displayName || profile.username,
    role,
    roleDisplayName: roleNames[role] || role,
    studentCode: profile.studentId ? String(profile.studentId) : undefined,
  };
};

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [token, setToken] = useState<string | null>(() => {
    localStorage.removeItem('access_token');
    localStorage.removeItem('current_user');
    return sessionStorage.getItem('access_token');
  });
  const [user, setUser] = useState<UserProfile | null>(null);
  const [authReady, setAuthReady] = useState(false);

  useEffect(() => {
    let active = true;
    if (!token) {
      setUser(null);
      setAuthReady(true);
      return () => { active = false; };
    }

    setAuthReady(false);
    authApi.getCurrentUser()
      .then((profile) => { if (active) setUser(toUserProfile(profile)); })
      .catch(() => {
        if (!active) return;
        sessionStorage.removeItem('access_token');
        setToken(null);
        setUser(null);
      })
      .finally(() => { if (active) setAuthReady(true); });

    return () => { active = false; };
  }, [token]);

  const loginWithCredentials = async (username: string, password: string): Promise<UserProfile> => {
    const res = await authApi.login({ username, password });
    const userProfile = toUserProfile(res.user);
    sessionStorage.setItem('access_token', res.accessToken);
    setToken(res.accessToken);
    setUser(userProfile);
    setAuthReady(true);
    return userProfile;
  };

  const logout = () => {
    sessionStorage.removeItem('access_token');
    setToken(null);
    setUser(null);
    setAuthReady(true);
  };

  return (
    <AuthContext.Provider value={{ user, token, isAuthenticated: Boolean(token && user), authReady, loginWithCredentials, logout }}>
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used within an AuthProvider');
  return context;
};
