import { Outlet, Link } from 'react-router-dom';
import { useContext } from 'react';
import { AuthContext } from '../context/AuthContext';
import { useTranslation } from 'react-i18next';
import LanguageSwitcher from './LanguageSwitcher';
import UserMenu from './UserMenu';

export default function Layout() {
    const authContext = useContext(AuthContext);
    const { t } = useTranslation();
    const isAdmin =
        authContext?.role === 'ADMIN' || authContext?.role === 'ROLE_ADMIN';

    return (
        <div className="min-h-screen bg-gray-50">
            <nav className="bg-emerald-600 text-white p-4 shadow-md flex justify-between items-center">
                <div className="flex items-center gap-6">
                    <Link to="/" className="text-xl font-bold flex items-center gap-2 hover:text-emerald-100 transition">
                        <span>🥗</span> FoodPlanner
                    </Link>

                    {authContext?.isAuthenticated && (
                        <div className="flex gap-4">
                            <Link to="/" className="hover:text-emerald-200 transition font-semibold">
                                {isAdmin ? t('nav.admin') : t('nav.diary')}
                            </Link>
                            {!isAdmin && (
                                <>
                                    <Link to="/calendar" className="hover:text-emerald-200 transition">
                                        {t('nav.calendar')}
                                    </Link>
                                    <Link to="/pantry" className="hover:text-emerald-200 transition">
                                        {t('nav.pantry')}
                                    </Link>
                                    <Link to="/shopping-lists" className="hover:text-emerald-200 transition">
                                        {t('nav.shoppingList')}
                                    </Link>
                                    <Link to="/summary" className="hover:text-emerald-200 transition">
                                        {t('nav.summary')}
                                    </Link>
                                </>
                            )}
                            <Link to="/meals" className="hover:text-emerald-200 transition">
                                {t('nav.meals')}
                            </Link>
                            <Link to="/ingredients" className="hover:text-emerald-200 transition">
                                {t('nav.ingredients')}
                            </Link>
                            <Link to="/tags" className="hover:text-emerald-200 transition">
                                {t('nav.tags')}
                            </Link>
                            {isAdmin && (
                                <Link to="/users" className="hover:text-emerald-200 transition">
                                    {t('nav.users')}
                                </Link>
                            )}
                        </div>
                    )}
                </div>

                <div className="flex items-center gap-4">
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
