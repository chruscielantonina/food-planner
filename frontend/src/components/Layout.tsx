import { Outlet, Link, useNavigate } from 'react-router-dom';
import { useContext } from 'react';
import { AuthContext } from '../context/AuthContext';
import { useTranslation } from 'react-i18next';
import LanguageSwitcher from './LanguageSwitcher';

export default function Layout() {
    const authContext = useContext(AuthContext);
    const navigate = useNavigate();
    const { t } = useTranslation();

    const handleLogout = () => {
        if (authContext) {
            authContext.logout();
            navigate('/login');
        }
    };

    return (
        <div className="min-h-screen bg-gray-50">
            <nav className="bg-emerald-600 text-white p-4 shadow-md flex justify-between items-center">
                <div className="flex items-center gap-6">
                    <Link to="/" className="text-xl font-bold flex items-center gap-2 hover:text-emerald-100 transition">
                        <span>🥗</span> FoodPlanner
                    </Link>

                    {authContext?.isAuthenticated && (
                        <div className="flex gap-4">
                            <Link to="/" className="hover:text-emerald-200 transition font-semibold">{t('nav.diary')}</Link>
                            <Link to="/meals" className="hover:text-emerald-200 transition">{t('nav.meals')}</Link>
                            <Link to="/ingredients" className="hover:text-emerald-200 transition">{t('nav.ingredients')}</Link>
                            <Link to="/tags" className="hover:text-emerald-200 transition">{t('nav.tags')}</Link>
                            <Link to="/profile" className="hover:text-emerald-200 transition font-semibold">{t('nav.profile')}</Link>
                            <Link to="/settings" className="hover:text-emerald-200 transition font-semibold">{t('nav.settings')}</Link>
                        </div>
                    )}
                </div>

                <div className="flex items-center gap-4">
                    <LanguageSwitcher />
                    {authContext?.isAuthenticated ? (
                        <button
                            onClick={handleLogout}
                            className="bg-emerald-700 px-4 py-2 rounded hover:bg-emerald-800 transition"
                        >
                            {t('nav.logout')}
                        </button>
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