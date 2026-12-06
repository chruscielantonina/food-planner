import { Navigate, Outlet } from 'react-router-dom';
import { useContext } from 'react';
import { AuthContext } from '../context/AuthContext';

interface ProtectedRouteProps {
    requiredRole?: string;
}

export default function ProtectedRoute({ requiredRole }: ProtectedRouteProps) {
    const authContext = useContext(AuthContext);

    if (!authContext?.isAuthenticated) {
        return <Navigate to="/login" replace />;
    }

    const normalizedRole = authContext.role?.replace(/^ROLE_/, '');
    if (requiredRole && normalizedRole !== requiredRole) {
        return <Navigate to="/" replace />;
    }

    return <Outlet />;
}