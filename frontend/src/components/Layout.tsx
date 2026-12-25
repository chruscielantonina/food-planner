import { Outlet, Link, NavLink, useLocation } from 'react-router-dom';
import { useContext, useEffect, useRef, useState } from 'react';
import { AuthContext } from '../context/AuthContext';
import { useTranslation } from 'react-i18next';
import LanguageSwitcher from './LanguageSwitcher';
import ThemeToggle from './ThemeToggle';
import UserMenu from './UserMenu';
import { CloseIcon, MenuIcon } from './Icons';

/** Pages grouped under the "Database" drop-down menu in the top bar. */
const databaseLinks = [
    { to: '/meals', key: 'meals' },
    { to: '/ingredients', key: 'ingredients' },
    { to: '/tags', key: 'tags' },
] as const;

/** Returns the CSS classes of a link in the top bar; the active one is underlined. */
const navLinkClass = ({ isActive }: { isActive: boolean }) =>
    `whitespace-nowrap transition border-b-2 pb-0.5 ${
        isActive ? 'border-white font-semibold' : 'border-transparent hover:text-emerald-200'
    }`;

/** Returns the CSS classes of a link in the menu that replaces the top bar links on phones and tablets. */
const mobileLinkClass = ({ isActive }: { isActive: boolean }) =>
    `block rounded-lg px-3 py-2.5 transition ${
        isActive ? 'bg-emerald-700 font-semibold' : 'hover:bg-emerald-700/60'
    }`;

/**
 * Frame shared by all pages: the top bar with navigation and the area for the current page. The links depend on
 * the role of the logged-in user. On phones and tablets they are moved to a menu opened with a button.
 */
export default function Layout() {
    const authContext = useContext(AuthContext);
    const { t } = useTranslation();
    const location = useLocation();
    const isAdmin =
        authContext?.role === 'ADMIN' || authContext?.role === 'ROLE_ADMIN';

    /** True when the "Database" menu is open. */
    const [databaseOpen, setDatabaseOpen] = useState(false);
    /** Element of the "Database" menu, used to detect clicks outside of it. */
    const databaseRef = useRef<HTMLDivElement>(null);

    /** True when the menu for small screens is open. */
    const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
    /** Closes the menu for small screens. */
    const closeMobileMenu = () => setMobileMenuOpen(false);

    /** True when one of the pages from the "Database" menu is open. */
    const isDatabaseActive = databaseLinks.some((item) => location.pathname.startsWith(item.to));

    /** Main links, shared by the top bar and the menu for small screens. */
    const mainLinks = isAdmin
        ? [
            { to: '/', label: t('nav.admin'), end: true },
            { to: '/users', label: t('nav.users'), end: false },
        ]
        : [
            { to: '/', label: t('nav.diary'), end: true },
            { to: '/calendar', label: t('nav.calendar'), end: false },
            { to: '/shopping-lists', label: t('nav.shoppingList'), end: false },
            { to: '/pantry', label: t('nav.pantry'), end: false },
        ];

    /** Closes the "Database" menu on a click outside of it or on Escape. */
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
            <nav className="bg-emerald-600 dark:bg-emerald-900 text-white shadow-md relative z-40">
                <div className="px-4 py-3 lg:p-4 flex justify-between items-center gap-3">
                    <div className="flex items-center gap-2 lg:gap-6 min-w-0">
                        {authContext?.isAuthenticated && (
                            <button
                                type="button"
                                onClick={() => setMobileMenuOpen((prev) => !prev)}
                                aria-label={t('nav.menu')}
                                aria-expanded={mobileMenuOpen}
                                className="lg:hidden -ml-1.5 h-9 w-9 shrink-0 flex items-center justify-center rounded-lg hover:bg-emerald-700 transition cursor-pointer"
                            >
                                {mobileMenuOpen ? (
                                    <CloseIcon className="w-6 h-6" />
                                ) : (
                                    <MenuIcon className="w-6 h-6" />
                                )}
                            </button>
                        )}

                        <Link
                            to="/"
                            onClick={closeMobileMenu}
                            className="text-lg sm:text-xl font-bold flex items-center gap-2 hover:text-emerald-100 transition"
                        >
                            FoodPlanner
                        </Link>

                        {authContext?.isAuthenticated && (
                            <div className="hidden lg:flex items-center gap-4">
                                {mainLinks.map((link) => (
                                    <NavLink key={link.to} to={link.to} end={link.end} className={navLinkClass}>
                                        {link.label}
                                    </NavLink>
                                ))}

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

                    <div className="flex items-center gap-2 sm:gap-4 shrink-0">
                        <ThemeToggle />
                        <LanguageSwitcher />
                        {authContext?.isAuthenticated ? (
                            <UserMenu />
                        ) : (
                            <Link
                                to="/login"
                                className="bg-emerald-700 px-3 sm:px-4 py-2 rounded hover:bg-emerald-800 transition block whitespace-nowrap"
                            >
                                {t('nav.login')}
                            </Link>
                        )}
                    </div>
                </div>

                {authContext?.isAuthenticated && mobileMenuOpen && (
                    <div className="lg:hidden border-t border-white/15 px-4 pt-2 pb-4">
                        {mainLinks.map((link) => (
                            <NavLink
                                key={link.to}
                                to={link.to}
                                end={link.end}
                                onClick={closeMobileMenu}
                                className={mobileLinkClass}
                            >
                                {link.label}
                            </NavLink>
                        ))}

                        <p className="px-3 pt-3 pb-1 text-xs font-semibold uppercase tracking-wide text-white/60">
                            {t('nav.database')}
                        </p>
                        {databaseLinks.map((item) => (
                            <NavLink
                                key={item.to}
                                to={item.to}
                                onClick={closeMobileMenu}
                                className={mobileLinkClass}
                            >
                                {t(`nav.${item.key}`)}
                            </NavLink>
                        ))}
                    </div>
                )}
            </nav>

            <main className="p-4 sm:p-6">
                <Outlet />
            </main>
        </div>
    );
}
