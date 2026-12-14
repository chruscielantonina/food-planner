import { createContext, useState, useEffect, useCallback, type ReactNode } from 'react';
import axiosClient from '../api/axiosClient';

export interface AuthUser {
    id: string;
    email: string;
    firstName: string;
    lastName: string;
    role?: string;
}

interface AuthContextType {
    isAuthenticated: boolean;
    role: string | null;
    user: AuthUser | null;
    login: (token: string, userRole: string) => void;
    logout: () => void;
    refreshUser: () => Promise<void>;
}

// The context is exported next to its provider on purpose; this file only loses fast refresh
// eslint-disable-next-line react-refresh/only-export-components
export const AuthContext = createContext<AuthContextType | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
    const [isAuthenticated, setIsAuthenticated] = useState<boolean>(
        !!localStorage.getItem('jwt_token')
    );
    const [role, setRole] = useState<string | null>(localStorage.getItem('user_role'));
    const [user, setUser] = useState<AuthUser | null>(null);

    const refreshUser = useCallback(async () => {
        try {
            const res = await axiosClient.get<AuthUser>('/users/me');
            setUser(res.data);
            if (res.data.role) {
                localStorage.setItem('user_role', res.data.role);
                setRole(res.data.role);
            }
        } catch {
            // 401 is handled by the axiosClient interceptor
        }
    }, []);

    useEffect(() => {
        if (!isAuthenticated) return;

        const loadUser = async () => {
            await refreshUser();
        };
        loadUser();
    }, [isAuthenticated, refreshUser]);

    const login = (token: string, userRole: string) => {
        localStorage.setItem('jwt_token', token);
        localStorage.setItem('user_role', userRole);

        setIsAuthenticated(true);
        setRole(userRole);
    };

    const logout = () => {
        localStorage.removeItem('jwt_token');
        localStorage.removeItem('user_role');

        setIsAuthenticated(false);
        setRole(null);
        setUser(null);
    };

    return (
        <AuthContext.Provider value={{ isAuthenticated, role, user, login, logout, refreshUser }}>
            {children}
        </AuthContext.Provider>
    );
}