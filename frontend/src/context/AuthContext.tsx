import { createContext, useState, useEffect, useCallback, type ReactNode } from 'react';
import axiosClient from '../api/axiosClient';
import {
    AUTH_EXPIRED_EVENT,
    ROLE_KEY,
    TOKEN_KEY,
    clearStoredAuth,
    getTokenExpiration,
    getValidStoredToken,
} from '../utils/authToken';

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

// Longest delay accepted by setTimeout (about 24.8 days)
const MAX_TIMEOUT_MS = 2_147_483_647;

// The context is exported next to its provider on purpose; this file only loses fast refresh
// eslint-disable-next-line react-refresh/only-export-components
export const AuthContext = createContext<AuthContextType | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
    // An expired token left from an earlier visit is dropped here, so the app starts on the welcome screen
    const [isAuthenticated, setIsAuthenticated] = useState<boolean>(() => !!getValidStoredToken());
    const [role, setRole] = useState<string | null>(() =>
        getValidStoredToken() ? localStorage.getItem(ROLE_KEY) : null
    );
    const [user, setUser] = useState<AuthUser | null>(null);

    const refreshUser = useCallback(async () => {
        try {
            const res = await axiosClient.get<AuthUser>('/users/me');
            setUser(res.data);
            if (res.data.role) {
                localStorage.setItem(ROLE_KEY, res.data.role);
                setRole(res.data.role);
            }
        } catch {
            // 401 is handled by the axiosClient interceptor
        }
    }, []);

    const logout = useCallback(() => {
        clearStoredAuth();

        setIsAuthenticated(false);
        setRole(null);
        setUser(null);
    }, []);

    // The user is cleared in logout(), so the effect only loads it after login
    useEffect(() => {
        if (!isAuthenticated) return;

        const loadUser = async () => {
            await refreshUser();
        };
        loadUser();
    }, [isAuthenticated, refreshUser]);

    // The backend rejected the token (401): log out so the router shows the welcome screen
    useEffect(() => {
        window.addEventListener(AUTH_EXPIRED_EVENT, logout);
        return () => window.removeEventListener(AUTH_EXPIRED_EVENT, logout);
    }, [logout]);

    // Log out on its own when the token expires while the app is open
    useEffect(() => {
        if (!isAuthenticated) return;

        const token = localStorage.getItem(TOKEN_KEY);
        const expiration = token ? getTokenExpiration(token) : null;
        if (expiration === null) return;

        const delay = expiration - Date.now();
        if (delay > MAX_TIMEOUT_MS) return;

        const timer = window.setTimeout(logout, Math.max(delay, 0));
        return () => window.clearTimeout(timer);
    }, [isAuthenticated, logout]);

    const login = (token: string, userRole: string) => {
        localStorage.setItem(TOKEN_KEY, token);
        localStorage.setItem(ROLE_KEY, userRole);

        setIsAuthenticated(true);
        setRole(userRole);
    };

    return (
        <AuthContext.Provider value={{ isAuthenticated, role, user, login, logout, refreshUser }}>
            {children}
        </AuthContext.Provider>
    );
}
