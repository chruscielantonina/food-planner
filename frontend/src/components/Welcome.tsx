import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';

/**
 * Start page for visitors who are not logged in. It shortly describes the application and leads to the login
 * and registration pages.
 */
export default function Welcome() {
    const { t } = useTranslation();

    return (
        <div className="max-w-2xl mx-auto mt-16 p-8 bg-white rounded-xl shadow-sm border border-gray-200 text-center flex flex-col items-center gap-5">
            <h1 className="text-3xl font-bold text-emerald-700">{t('welcome.title')}</h1>
            <p className="text-gray-600">{t('welcome.description')}</p>
            <div className="flex gap-3 mt-2">
                <Link
                    to="/login"
                    className="bg-emerald-600 text-white font-bold px-6 py-2.5 rounded-lg hover:bg-emerald-700 transition"
                >
                    {t('login.submit')}
                </Link>
                <Link
                    to="/register"
                    className="bg-gray-100 text-gray-800 font-bold px-6 py-2.5 rounded-lg hover:bg-gray-200 transition"
                >
                    {t('welcome.createAccount')}
                </Link>
            </div>
        </div>
    );
}