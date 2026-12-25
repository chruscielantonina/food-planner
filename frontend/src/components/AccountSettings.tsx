import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';

/** Account data of the logged-in user, as returned by the backend. */
interface UserResponse {
    /** Unique identifier of the user. */
    id: string;
    /** Email address used to log in. */
    email: string;
    /** First name of the user. */
    firstName: string;
    /** Last name of the user. */
    lastName: string;
    /** Date of birth in the `YYYY-MM-DD` format. */
    dateOfBirth: string;
}

/** Edit window that is currently open: name, date of birth or none. */
type EditModalType = 'name' | 'dob' | null;

/**
 * Account settings page of the logged-in user. It shows the name, email and date of birth, and lets the user
 * edit the name and the date of birth in separate windows. The interface language can also be switched here.
 */
export default function AccountSettings() {
    const { t, i18n } = useTranslation();
    const isPolish = i18n.language.startsWith('pl');

    const [email, setEmail] = useState('');
    const [firstName, setFirstName] = useState('');
    const [lastName, setLastName] = useState('');
    const [dateOfBirth, setDateOfBirth] = useState('');
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState('');

    /** Edit window that is currently open, or null when both are closed. */
    const [editModal, setEditModal] = useState<EditModalType>(null);
    /** First name typed in the edit window, not saved yet. */
    const [formFirstName, setFormFirstName] = useState('');
    /** Last name typed in the edit window, not saved yet. */
    const [formLastName, setFormLastName] = useState('');
    /** Date of birth picked in the edit window, not saved yet. */
    const [formDateOfBirth, setFormDateOfBirth] = useState('');

    const [updateMsg, setUpdateMsg] = useState('');
    const [updateError, setUpdateError] = useState('');

    /** Loads the account data once, when the page opens. */
    useEffect(() => {
        const fetchMe = async () => {
            try {
                const response = await axiosClient.get<UserResponse>('/users/me');
                const data = response.data;
                setEmail(data.email ?? '');
                setFirstName(data.firstName ?? '');
                setLastName(data.lastName ?? '');
                setDateOfBirth(data.dateOfBirth ?? '');
            } catch {
                setLoadError(t('account.loadError'));
            } finally {
                setLoading(false);
            }
        };

        fetchMe();
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    /** Opens the name window filled with the current first and last name. */
    const openNameModal = () => {
        setFormFirstName(firstName);
        setFormLastName(lastName);
        setUpdateError('');
        setUpdateMsg('');
        setEditModal('name');
    };

    /** Opens the date of birth window filled with the current date. */
    const openDobModal = () => {
        setFormDateOfBirth(dateOfBirth);
        setUpdateError('');
        setUpdateMsg('');
        setEditModal('dob');
    };

    /** Saves the new first and last name; the date of birth is sent unchanged. */
    const handleSaveName = async (e: React.FormEvent) => {
        e.preventDefault();
        setUpdateError('');
        setUpdateMsg('');

        const nextFirstName = formFirstName.trim();
        const nextLastName = formLastName.trim();

        try {
            await axiosClient.put('/users/me', {
                firstName: nextFirstName,
                lastName: nextLastName,
                dateOfBirth,
            });
            setFirstName(nextFirstName);
            setLastName(nextLastName);
            setEditModal(null);
            setUpdateMsg(t('account.nameUpdated'));
        } catch {
            setUpdateError(t('account.nameUpdateError'));
        }
    };

    /** Saves the new date of birth; the first and last name are sent unchanged. */
    const handleSaveDob = async (e: React.FormEvent) => {
        e.preventDefault();
        setUpdateError('');
        setUpdateMsg('');

        try {
            await axiosClient.put('/users/me', {
                firstName,
                lastName,
                dateOfBirth: formDateOfBirth,
            });
            setDateOfBirth(formDateOfBirth);
            setEditModal(null);
            setUpdateMsg(t('account.dobUpdated'));
        } catch {
            setUpdateError(t('account.dobUpdateError'));
        }
    };

    /** Switches the interface between Polish and English. */
    const toggleLanguage = () => {
        i18n.changeLanguage(isPolish ? 'en' : 'pl');
    };

    /** Formats a `YYYY-MM-DD` date for the current language, or returns a "no data" label when it is empty. */
    const formatDate = (isoDate: string) => {
        if (!isoDate) return t('common.noData');
        const [year, month, day] = isoDate.split('-').map(Number);
        if (!year || !month || !day) return isoDate;
        return new Intl.DateTimeFormat(isPolish ? 'pl-PL' : 'en-US', {
            day: 'numeric',
            month: 'long',
            year: 'numeric',
        }).format(new Date(year, month - 1, day));
    };

    /** First and last name joined for display. */
    const fullName =
        firstName || lastName ? `${firstName} ${lastName}`.trim() : t('common.noData');

    /** Initials shown in the avatar, taken from the email when the name is missing. */
    const initials =
        firstName && lastName
            ? `${firstName[0]}${lastName[0]}`.toUpperCase()
            : (email.split('@')[0]?.slice(0, 2).toUpperCase() || 'U');

    /** Name of the language that is currently used. */
    const currentLanguageLabel = isPolish ? t('account.languagePl') : t('account.languageEn');

    return (
        <div className="max-w-2xl mx-auto mt-10 flex flex-col gap-5">
            <Link
                to="/profile"
                className="inline-flex items-center gap-1.5 text-sm font-medium text-emerald-700 hover:text-emerald-900 w-fit"
            >
                {t('account.back')}
            </Link>

            <h1 className="text-3xl font-bold text-gray-800">{t('account.title')}</h1>

            {loadError && (
                <div className="bg-red-50 border border-red-200 text-red-700 text-sm font-medium px-4 py-3 rounded-xl">
                    {loadError}
                </div>
            )}

            {updateMsg && (
                <div className="bg-emerald-50 border border-emerald-200 text-emerald-700 text-sm font-medium px-4 py-3 rounded-xl">
                    {updateMsg}
                </div>
            )}

            <div className="flex flex-col gap-1.5">
                <div className="bg-white border border-gray-200 rounded-t-2xl rounded-b-md px-5 py-4 flex items-center justify-between gap-4">
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-gray-500 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <path
                                strokeLinecap="round"
                                strokeLinejoin="round"
                                d="M3 8a2 2 0 0 1 2-2h2.2l1.2-1.6A1 1 0 0 1 9.2 4h5.6a1 1 0 0 1 .8.4L16.8 6H19a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8Z"
                            />
                            <circle cx="12" cy="13" r="3.5" />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">{t('account.photoTitle')}</p>
                            <p className="text-xs text-gray-500">{t('account.photoHint')}</p>
                        </div>
                    </div>
                    <div className="w-10 h-10 rounded-full bg-emerald-100 text-emerald-700 font-bold text-sm flex items-center justify-center shrink-0">
                        {initials}
                    </div>
                </div>

                <button
                    type="button"
                    onClick={openNameModal}
                    disabled={loading}
                    className="w-full text-left bg-white border border-gray-200 rounded-md px-5 py-4 hover:bg-gray-50 hover:border-emerald-400 transition flex items-center justify-between gap-4 cursor-pointer disabled:opacity-60"
                >
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-gray-500 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <rect x="4" y="3" width="16" height="18" rx="2" />
                            <circle cx="12" cy="10" r="2.5" />
                            <path strokeLinecap="round" d="M8 17c.8-2 2.2-3 4-3s3.2 1 4 3" />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">{t('account.nameLabel')}</p>
                            <p className="text-sm text-gray-500">
                                {loading ? t('common.loading') : fullName}
                            </p>
                        </div>
                    </div>
                    <span className="text-gray-400 text-lg">›</span>
                </button>

                <div className="bg-white border border-gray-200 rounded-md px-5 py-4 flex items-center gap-4">
                    <svg
                        className="w-5 h-5 text-gray-500 shrink-0"
                        fill="none"
                        stroke="currentColor"
                        strokeWidth={1.8}
                        viewBox="0 0 24 24"
                    >
                        <rect x="3" y="5" width="18" height="14" rx="2" />
                        <path strokeLinecap="round" strokeLinejoin="round" d="m4 7 8 6 8-6" />
                    </svg>
                    <div>
                        <p className="text-sm font-semibold text-gray-800">{t('account.emailLabel')}</p>
                        <p className="text-sm text-gray-500">
                            {loading ? t('common.loading') : email || t('account.noEmail')}
                        </p>
                    </div>
                </div>

                <button
                    type="button"
                    onClick={openDobModal}
                    disabled={loading}
                    className="w-full text-left bg-white border border-gray-200 rounded-md px-5 py-4 hover:bg-gray-50 hover:border-emerald-400 transition flex items-center justify-between gap-4 cursor-pointer disabled:opacity-60"
                >
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-gray-500 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <path
                                strokeLinecap="round"
                                strokeLinejoin="round"
                                d="M12 4v3M8 11h8a3 3 0 0 1 3 3v5H5v-5a3 3 0 0 1 3-3Z"
                            />
                            <path strokeLinecap="round" d="M5 15h14" />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">{t('account.dobLabel')}</p>
                            <p className="text-sm text-gray-500">
                                {loading ? t('common.loading') : formatDate(dateOfBirth)}
                            </p>
                        </div>
                    </div>
                    <span className="text-gray-400 text-lg">›</span>
                </button>

                <button
                    type="button"
                    onClick={toggleLanguage}
                    className="w-full text-left bg-white border border-gray-200 rounded-t-md rounded-b-2xl px-5 py-4 hover:bg-gray-50 hover:border-emerald-400 transition flex items-center justify-between gap-4 cursor-pointer"
                >
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-gray-500 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <circle cx="12" cy="12" r="9" />
                            <path d="M3.6 9h16.8M3.6 15h16.8M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18" />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">{t('account.languageLabel')}</p>
                            <p className="text-sm text-gray-500">{currentLanguageLabel}</p>
                        </div>
                    </div>
                    <span className="text-xs font-semibold text-emerald-700 bg-emerald-50 px-2.5 py-1 rounded-full">
                        {t('account.change')}
                    </span>
                </button>
            </div>

            {editModal === 'name' && (
                <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-xl w-full max-w-md overflow-hidden">
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                            <h2 className="text-lg font-bold text-gray-800">{t('account.editName')}</h2>
                            <button
                                type="button"
                                onClick={() => setEditModal(null)}
                                aria-label={t('common.cancel')}
                                className="text-gray-400 hover:text-gray-700 text-xl leading-none px-1 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <form onSubmit={handleSaveName} className="p-6 flex flex-col gap-4">
                            <label>
                                <span className="block text-gray-700 text-sm font-semibold mb-1">{t('account.firstName')}</span>
                                <input
                                    type="text"
                                    value={formFirstName}
                                    onChange={(e) => setFormFirstName(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                    required
                                />
                            </label>

                            <label>
                                <span className="block text-gray-700 text-sm font-semibold mb-1">{t('account.lastName')}</span>
                                <input
                                    type="text"
                                    value={formLastName}
                                    onChange={(e) => setFormLastName(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                    required
                                />
                            </label>

                            {updateError && <p className="text-red-500 text-sm">{updateError}</p>}

                            <div className="flex justify-end gap-2 pt-2">
                                <button
                                    type="button"
                                    onClick={() => setEditModal(null)}
                                    className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                                >
                                    {t('common.cancel')}
                                </button>
                                <button
                                    type="submit"
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                                >
                                    {t('common.save')}
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}

            {editModal === 'dob' && (
                <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-xl w-full max-w-md overflow-hidden">
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                            <h2 className="text-lg font-bold text-gray-800">{t('account.editDob')}</h2>
                            <button
                                type="button"
                                onClick={() => setEditModal(null)}
                                aria-label={t('common.cancel')}
                                className="text-gray-400 hover:text-gray-700 text-xl leading-none px-1 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <form onSubmit={handleSaveDob} className="p-6 flex flex-col gap-4">
                            <label>
                                <span className="block text-gray-700 text-sm font-semibold mb-1">{t('account.dobLabel')}</span>
                                <input
                                    type="date"
                                    value={formDateOfBirth}
                                    onChange={(e) => setFormDateOfBirth(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                    required
                                />
                            </label>

                            {updateError && <p className="text-red-500 text-sm">{updateError}</p>}

                            <div className="flex justify-end gap-2 pt-2">
                                <button
                                    type="button"
                                    onClick={() => setEditModal(null)}
                                    className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                                >
                                    {t('common.cancel')}
                                </button>
                                <button
                                    type="submit"
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                                >
                                    {t('common.save')}
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}
        </div>
    );
}