import { createContext, useState, type ReactNode } from 'react';

interface AuthContextType {
    isAuthenticated: boolean;
    role: string | null;
    login: (token: string, userRole: string) => void;
    logout: () => void;
}

export const AuthContext = createContext<AuthContextType | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {

    const [isAuthenticated, setIsAuthenticated] = useState<boolean>(!!localStorage.getItem('jwt_token'));
    const [role, setRole] = useState<string | null>(localStorage.getItem('user_role'));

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
    };

    return (
        <AuthContext.Provider value={{ isAuthenticated, role, login, logout }}>
    {children}
    </AuthContext.Provider>
);
}