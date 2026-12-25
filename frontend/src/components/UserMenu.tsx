import { useState, useEffect, useRef, useContext } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { AuthContext } from '../context/AuthContext';

/** Data read from the login token. */
interface JwtPayload {
    /** Subject of the token, used when the email is missing. */
    sub?: string;
    /** Email address of the user. */
    email?: string;
    /** First name of the user. */
    firstName?: string;
    /** Last name of the user. */
    lastName?: string;
}

/**
 * Reads the email and initials of the user from the stored login token.
 *
 * @returns the email and initials; an empty email and `U` when the token is missing or invalid
 */
function getUserInfoFromToken(): { email: string; initials: string } {
    const token = localStorage.getItem('jwt_token');
    if (!token) return { email: '', initials: 'U' };

    try {
        const payloadBase64 = token.split('.')[1];
        const normalized = payloadBase64.replace(/-/g, '+').replace(/_/g, '/');
        const payload = JSON.parse(atob(normalized)) as JwtPayload;

        const email = payload.email ?? payload.sub ?? '';
        if (payload.firstName && payload.lastName) {
            return {
                email,
                initials: `${payload.firstName[0]}${payload.lastName[0]}`.toUpperCase(),
            };
        }

        const prefix = email.split('@')[0] ?? '';
        const initials = prefix.slice(0, 2).toUpperCase() || 'U';
        return { email, initials };
    } catch {
        return { email: '', initials: 'U' };
    }
}

/**
 * Menu of the logged-in user, opened with the round button in the top bar. It shows the email address and lets
 * the user open the profile or log out. A click outside the menu or the Escape key closes it.
 */
export default function UserMenu() {
    const [open, setOpen] = useState(false);
    /** Element of the menu, used to detect clicks outside of it. */
    const menuRef = useRef<HTMLDivElement>(null);
    const authContext = useContext(AuthContext);
    const navigate = useNavigate();
    const { t } = useTranslation();

    /** Data from the token, used until the account data is loaded. */
    const tokenInfo = getUserInfoFromToken();
    const user = authContext?.user;

    const email = user?.email || tokenInfo.email;
    /** Initials shown on the button. */
    const initials =
        user?.firstName && user?.lastName
            ? `${user.firstName[0]}${user.lastName[0]}`.toUpperCase()
            : tokenInfo.initials;

    /** Closes the menu on a click outside of it or on Escape. */
    useEffect(() => {
        const handleClickOutside = (event: MouseEvent) => {
            if (menuRef.current && !menuRef.current.contains(event.target as Node)) {
                setOpen(false);
            }
        };

        const handleKeyDown = (event: KeyboardEvent) => {
            if (event.key === 'Escape') {
                setOpen(false);
            }
        };

        document.addEventListener('mousedown', handleClickOutside);
        document.addEventListener('keydown', handleKeyDown);
        return () => {
            document.removeEventListener('mousedown', handleClickOutside);
            document.removeEventListener('keydown', handleKeyDown);
        };
    }, []);

    /** Logs the user out and opens the login page. */
    const handleLogout = () => {
        setOpen(false);
        if (authContext) {
            authContext.logout();
            navigate('/login');
        }
    };

    return (
        <div className="relative" ref={menuRef}>
            <button
                type="button"
                onClick={() => setOpen((prev) => !prev)}
                className="w-10 h-10 rounded-full bg-white text-emerald-700 font-bold text-sm flex items-center justify-center shadow-sm hover:bg-emerald-50 ring-2 ring-emerald-400/60 transition cursor-pointer"
                aria-label={t('userMenu.ariaLabel')}
                aria-expanded={open}
            >
                {initials}
            </button>

            {open && (
                <div className="absolute right-0 mt-2 w-60 bg-white rounded-xl shadow-lg border border-gray-200 py-2 z-50 text-gray-800">
                    {email && (
                        <div className="px-4 py-2.5 border-b border-gray-100">
                            <p className="text-xs text-gray-400">{t('userMenu.signedInAs')}</p>
                            <p className="text-sm font-semibold text-gray-800 truncate">{email}</p>
                        </div>
                    )}

                    <div className="py-1">
                        <Link
                            to="/profile"
                            onClick={() => setOpen(false)}
                            className="block px-4 py-2 text-sm text-gray-700 hover:bg-emerald-50 hover:text-emerald-700 transition"
                        >
                            {t('myProfile.title')}
                        </Link>
                    </div>

                    <div className="border-t border-gray-100 pt-1">
                        <button
                            type="button"
                            onClick={handleLogout}
                            className="w-full text-left px-4 py-2 text-sm text-red-600 hover:bg-red-50 transition font-medium"
                        >
                            {t('nav.logout')}
                        </button>
                    </div>
                </div>
            )}
        </div>
    );
}