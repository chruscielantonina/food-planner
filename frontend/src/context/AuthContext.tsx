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

/** Data of the logged-in user, available in the whole application. */
export interface AuthUser {
    /** Unique identifier of the user. */
    id: string;
    /** Email address used to log in. */
    email: string;
    /** First name of the user. */
    firstName: string;
    /** Last name of the user. */
    lastName: string;
    /** Role of the user. */
    role?: string;
}

/** Login state and actions shared through the context. */
interface AuthContextType {
    /** True when the user is logged in. */
    isAuthenticated: boolean;
    /** Role of the logged-in user, or null when nobody is logged in. */
    role: string | null;
    /** Data of the logged-in user, or null until it is loaded. */
    user: AuthUser | null;
    /** Stores the token and role received from the backend and marks the user as logged in. */
    login: (token: string, userRole: string) => void;
    /** Logs the user out and clears the stored login data. */
    logout: () => void;
    /** Loads the current data of the user from the backend. */
    refreshUser: () => Promise<void>;
}

/** Longest delay accepted by `setTimeout`, in milliseconds (about 24.8 days). */
const MAX_TIMEOUT_MS = 2_147_483_647;

/**
 * Context with the login state of the user. Its value is null outside of `AuthProvider`.
 * It is exported next to its provider on purpose; the only cost is no fast refresh for this file.
 */
// eslint-disable-next-line react-refresh/only-export-components
export const AuthContext = createContext<AuthContextType | null>(null);

/**
 * Provides the login state to the whole application. It keeps the token and role in `localStorage`, so the user
 * stays logged in after the page is refreshed, and loads the user's data from the backend. The user is logged
 * out automatically when the token expires or is rejected by the backend.
 *
 * @param children - the part of the application that uses the login state
 */
export function AuthProvider({ children }: { children: ReactNode }) {
    /** Login state. An expired token from an earlier visit is dropped, so the app starts on the welcome screen. */
    const [isAuthenticated, setIsAuthenticated] = useState<boolean>(() => !!getValidStoredToken());
    /** Role of the logged-in user, restored from the browser at the start. */
    const [role, setRole] = useState<string | null>(() =>
        getValidStoredToken() ? localStorage.getItem(ROLE_KEY) : null
    );
    /** Data of the logged-in user, loaded after login. */
    const [user, setUser] = useState<AuthUser | null>(null);

    /** Loads the data of the user and updates the stored role. */
    const refreshUser = useCallback(async () => {
        try {
            const res = await axiosClient.get<AuthUser>('/users/me');
            setUser(res.data);
            if (res.data.role) {
                localStorage.setItem(ROLE_KEY, res.data.role);
                setRole(res.data.role);
            }
        } catch {
            /** A 401 response is handled by the `axiosClient` interceptor. */
        }
    }, []);

    /** Clears the stored login data and the state of the user. */
    const logout = useCallback(() => {
        clearStoredAuth();

        setIsAuthenticated(false);
        setRole(null);
        setUser(null);
    }, []);

    /** Loads the data of the user after login; it is cleared in `logout`. */
    useEffect(() => {
        if (!isAuthenticated) return;

        const loadUser = async () => {
            await refreshUser();
        };
        loadUser();
    }, [isAuthenticated, refreshUser]);

    /** Logs the user out when the backend rejects the token (401), so the welcome screen is shown. */
    useEffect(() => {
        window.addEventListener(AUTH_EXPIRED_EVENT, logout);
        return () => window.removeEventListener(AUTH_EXPIRED_EVENT, logout);
    }, [logout]);

    /** Logs the user out when the token expires while the application is open. */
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

    /** Stores the token and role, and marks the user as logged in. */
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
