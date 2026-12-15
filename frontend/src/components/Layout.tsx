import { Outlet, Link, NavLink, useLocation } from 'react-router-dom';
import { useContext, useEffect, useRef, useState } from 'react';
import { AuthContext } from '../context/AuthContext';
import { useTranslation } from 'react-i18next';
import LanguageSwitcher from './LanguageSwitcher';
import ThemeToggle from './ThemeToggle';
import UserMenu from './UserMenu';

// Pages grouped under the "Database" dropdown in the top bar
const databaseLinks = [
    { to: '/meals', key: 'meals' },
    { to: '/ingredients', key: 'ingredients' },
    { to: '/tags', key: 'tags' },
] as const;

const navLinkClass = ({ isActive }: { isActive: boolean }) =>
    `transition border-b-2 pb-0.5 ${
        isActive ? 'border-white font-semibold' : 'border-transparent hover:text-emerald-200'
    }`;

export default function Layout() {
    const authContext = useContext(AuthContext);
    const { t } = useTranslation();
    const location = useLocation();
    const isAdmin =
        authContext?.role === 'ADMIN' || authContext?.role === 'ROLE_ADMIN';

    const [databaseOpen, setDatabaseOpen] = useState(false);
    const databaseRef = useRef<HTMLDivElement>(null);

    const isDatabaseActive = databaseLinks.some((item) => location.pathname.startsWith(item.to));

    // Close the dropdown on a click or tap outside of it and on Escape
    useEffect(() => {
        if (!databaseOpen) return;

        const handlePointerDown = (event: PointerEvent) => {
            if (databaseRef.current && !databaseRef.current.contains(event.target as Node)) {
                setDatabaseOpen(false);
            }
        };

        const handleKeyDown = (event: KeyboardEvent) => {
            if (event.key === 'Escape') {
                setDatabaseOpen(false);
            }
        };

        document.addEventListener('pointerdown', handlePointerDown);
        document.addEventListener('keydown', handleKeyDown);
        return () => {
            document.removeEventListener('pointerdown', handlePointerDown);
            document.removeEventListener('keydown', handleKeyDown);
        };
    }, [databaseOpen]);

    return (
        <div className="min-h-screen bg-gray-50">
            <nav className="bg-emerald-600 dark:bg-emerald-900 text-white p-4 shadow-md flex justify-between items-center">
                <div className="flex items-center gap-6">
                    <Link to="/" className="text-xl font-bold flex items-center gap-2 hover:text-emerald-100 transition">
                        <span>🥗</span> FoodPlanner
                    </Link>

                    {authContext?.isAuthenticated && (
                        <div className="flex items-center gap-4">
                            <NavLink to="/" end className={navLinkClass}>
                                {isAdmin ? t('nav.admin') : t('nav.diary')}
                            </NavLink>
                            {isAdmin ? (
                                <NavLink to="/users" className={navLinkClass}>
                                    {t('nav.users')}
                                </NavLink>
                            ) : (
                                <>
                                    <NavLink to="/calendar" className={navLinkClass}>
                                        {t('nav.calendar')}
                                    </NavLink>
                                    <NavLink to="/shopping-lists" className={navLinkClass}>
                                        {t('nav.shoppingList')}
                                    </NavLink>
                                    <NavLink to="/pantry" className={navLinkClass}>
                                        {t('nav.pantry')}
                                    </NavLink>
                                </>
                            )}

                            <div className="relative" ref={databaseRef}>
                                <button
                                    type="button"
                                    onClick={() => setDatabaseOpen((prev) => !prev)}
                                    aria-haspopup="menu"
                                    aria-expanded={databaseOpen}
                                    className={`flex items-center gap-1 cursor-pointer ${navLinkClass({
                                        isActive: isDatabaseActive,
                                    })}`}
                                >
                                    {t('nav.database')}
                                    <span
                                        className={`text-xs transition-transform ${databaseOpen ? 'rotate-180' : ''}`}
                                        aria-hidden="true"
                                    >
                                        ▾
                                    </span>
                                </button>

                                {databaseOpen && (
                                    <div
                                        role="menu"
                                        className="absolute left-0 mt-2 w-48 bg-white rounded-xl shadow-lg border border-gray-200 py-2 z-50 text-gray-800"
                                    >
                                        {databaseLinks.map((item) => (
                                            <NavLink
                                                key={item.to}
                                                to={item.to}
                                                role="menuitem"
                                                onClick={() => setDatabaseOpen(false)}
                                                className={({ isActive }) =>
                                                    `block px-4 py-2 text-sm transition ${
                                                        isActive
                                                            ? 'bg-emerald-50 text-emerald-700 font-semibold'
                                                            : 'text-gray-700 hover:bg-emerald-50 hover:text-emerald-700'
                                                    }`
                                                }
                                            >
                                                {t(`nav.${item.key}`)}
                                            </NavLink>
                                        ))}
                                    </div>
                                )}
                            </div>
                        </div>
                    )}
                </div>

                <div className="flex items-center gap-4">
                    <ThemeToggle />
                    <LanguageSwitcher />
                    {authContext?.isAuthenticated ? (
                        <UserMenu />
                    ) : (
                        <Link
                            to="/login"
                            className="bg-emerald-700 px-4 py-2 rounded hover:bg-emerald-800 transition block"
                        >
                            {t('nav.login')}
                        </Link>
                    )}
                </div>
            </nav>

            <main className="p-6">
                <Outlet />
            </main>
        </div>
    );
}
