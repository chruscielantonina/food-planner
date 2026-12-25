import { useState, useContext } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { AuthContext } from '../context/AuthContext';

/** Links to the parts of the profile. */
const profileLinks = [
    { to: '/profile/account', key: 'account' },
    { to: '/profile/diet', key: 'diet' },
    { to: '/profile/summary', key: 'summary' },
] as const;

/** Links shown only to regular users, because administrators have no dietary data. */
const userOnlyKeys: readonly string[] = ['diet', 'summary'];

/**
 * Profile page of the logged-in user. It leads to the account settings, the dietetic profile and the period
 * summary, and allows deleting the account after confirmation. Administrators see only the link to the account
 * settings.
 */
export default function MyProfile() {
    const { t } = useTranslation();

    const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
    const [deleteError, setDeleteError] = useState('');

    const authContext = useContext(AuthContext);
    const navigate = useNavigate();

    const isAdmin =
        authContext?.role === 'ADMIN' || authContext?.role === 'ROLE_ADMIN';

    /** Links available to the current user. */
    const visibleLinks = isAdmin
        ? profileLinks.filter((item) => !userOnlyKeys.includes(item.key))
        : profileLinks;

    /** Deletes the account, logs the user out and opens the registration page. */
    const handleDeleteAccount = async () => {
        setDeleteError('');
        try {
            await axiosClient.delete('/users/me');
            if (authContext) {
                authContext.logout();
            }
            navigate('/register');
        } catch {
            setDeleteError(t('myProfile.deleteError'));
            setShowDeleteConfirm(false);
        }
    };

    return (
        <div className="max-w-2xl mx-auto mt-10 flex flex-col gap-5">
            <h1 className="text-3xl font-bold text-gray-800">{t('myProfile.title')}</h1>

            <div className="flex flex-col gap-4">
                {visibleLinks.map((item) => (
                    <Link
                        key={item.to}
                        to={item.to}
                        className="group bg-white border border-gray-200 rounded-2xl px-6 py-5 shadow-sm hover:border-emerald-500 hover:shadow-md transition flex items-center justify-between gap-4"
                    >
                        <div>
                            <h2 className="text-lg font-semibold text-gray-800 group-hover:text-emerald-700 transition">
                                {t(`myProfile.${item.key}Title`)}
                            </h2>
                            <p className="text-sm text-gray-500 mt-0.5">
                                {t(`myProfile.${item.key}Description`)}
                            </p>
                        </div>
                        <span className="text-2xl text-gray-400 group-hover:text-emerald-600 group-hover:translate-x-1 transition">
                            →
                        </span>
                    </Link>
                ))}

                {!isAdmin && (
                    <>
                        {!showDeleteConfirm ? (
                            <button
                                type="button"
                                onClick={() => {
                                    setDeleteError('');
                                    setShowDeleteConfirm(true);
                                }}
                                className="group w-full text-left bg-white border border-red-200 rounded-2xl px-6 py-5 shadow-sm hover:border-red-400 hover:bg-red-50/40 hover:shadow-md transition flex items-center justify-between gap-4 cursor-pointer"
                            >
                                <div>
                                    <h2 className="text-lg font-semibold text-red-600 group-hover:text-red-700 transition">
                                        {t('myProfile.deleteTitle')}
                                    </h2>
                                    <p className="text-sm text-gray-500 mt-0.5">
                                        {t('myProfile.deleteDescription')}
                                    </p>
                                </div>
                                <span className="text-xl text-red-400 group-hover:text-red-600 transition">
                                    ✕
                                </span>
                            </button>
                        ) : (
                            <div className="bg-red-50 border border-red-300 rounded-2xl px-6 py-5 shadow-sm flex flex-col gap-3">
                                <div>
                                    <h2 className="text-base font-bold text-red-700">
                                        {t('myProfile.confirmTitle')}
                                    </h2>
                                    <p className="text-sm text-red-600 mt-0.5">
                                        {t('myProfile.confirmDescription')}
                                    </p>
                                </div>
                                <div className="flex flex-wrap gap-3 pt-1">
                                    <button
                                        type="button"
                                        onClick={handleDeleteAccount}
                                        className="bg-red-600 text-white text-sm font-bold py-2 px-4 rounded-lg hover:bg-red-700 transition cursor-pointer"
                                    >
                                        {t('myProfile.confirmYes')}
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => setShowDeleteConfirm(false)}
                                        className="bg-white border border-gray-300 text-gray-700 text-sm font-semibold py-2 px-4 rounded-lg hover:bg-gray-100 transition cursor-pointer"
                                    >
                                        {t('common.cancel')}
                                    </button>
                                </div>
                            </div>
                        )}

                        {deleteError && <p className="text-red-600 text-sm font-medium">{deleteError}</p>}
                    </>
                )}
            </div>
        </div>
    );
}