import { Navigate, Outlet } from 'react-router-dom';
import { useContext } from 'react';
import { AuthContext } from '../context/AuthContext';

/** Properties of a protected route. */
interface ProtectedRouteProps {
    /** Role needed to open the page, without the `ROLE_` prefix. When not given, being logged in is enough. */
    requiredRole?: string;
}

/**
 * Guards pages that need a logged-in user, optionally with a given role. Users without access are redirected to
 * the main page.
 */
export default function ProtectedRoute({ requiredRole }: ProtectedRouteProps) {
    const authContext = useContext(AuthContext);

    if (!authContext?.isAuthenticated) {
        return <Navigate to="/" replace />;
    }

    /** Role of the user without the `ROLE_` prefix. */
    const normalizedRole = authContext.role?.replace(/^ROLE_/, '');
    if (requiredRole && normalizedRole !== requiredRole) {
        return <Navigate to="/" replace />;
    }

    return <Outlet />;
}
