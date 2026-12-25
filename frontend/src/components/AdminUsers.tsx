import { useState, useEffect, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import axiosClient from '../api/axiosClient';

/** User account shown on the administrator's list. */
interface AdminUser {
    /** Unique identifier of the user. */
    id: string;
    /** Email address of the user. */
    email: string;
    /** First name of the user. */
    firstName: string;
    /** Last name of the user. */
    lastName: string;
    /** Date of birth in the `YYYY-MM-DD` format, or null when missing. */
    dateOfBirth: string | null;
    /** Role of the user, with or without the `ROLE_` prefix. */
    role: string;
}

/**
 * Reads the error message from a backend response.
 *
 * @param err - the error caught during a request
 * @param fallback - the message used when the response does not contain one
 * @returns the message to show to the administrator
 */
function extractApiError(err: unknown, fallback: string): string {
    if (axios.isAxiosError(err)) {
        const data = err.response?.data as
            | { detail?: string; message?: string }
            | string
            | undefined;
        if (typeof data === 'string' && data.trim()) return data;
        if (data && typeof data === 'object') {
            if (data.detail?.trim()) return data.detail;
            if (data.message?.trim()) return data.message;
        }
    }
    return fallback;
}

/**
 * User management page for administrators. It lists all accounts, lets the administrator search them by name or
 * email, and delete an account after confirmation. Administrator accounts cannot be deleted, so they have no
 * delete button.
 */
export default function AdminUsers() {
    const { t } = useTranslation();

    const [users, setUsers] = useState<AdminUser[]>([]);
    const [loading, setLoading] = useState(true);
    const [search, setSearch] = useState('');
    /** Id of the user whose deletion waits for confirmation. */
    const [deletingUserId, setDeletingUserId] = useState<string | null>(null);
    const [error, setError] = useState('');
    const [successMsg, setSuccessMsg] = useState('');

    /** Loads the list of users. */
    useEffect(() => {
        const fetchUsers = async () => {
            setLoading(true);
            setError('');
            try {
                const response = await axiosClient.get<AdminUser[]>('/users');
                setUsers(response.data);
            } catch (err) {
                setError(extractApiError(err, t('admin.users.loadError')));
            } finally {
                setLoading(false);
            }
        };

        fetchUsers();
    }, [t]);

    /** Deletes the user and removes them from the list. */
    const handleDeleteUser = async (id: string) => {
        setError('');
        setSuccessMsg('');
        try {
            await axiosClient.delete(`/users/${id}`);
            setDeletingUserId(null);
            setUsers((prev) => prev.filter((u) => u.id !== id));
            setSuccessMsg(t('admin.users.deleted'));
        } catch (err) {
            setDeletingUserId(null);
            if (axios.isAxiosError(err) && err.response?.status === 400) {
                setError(t('admin.users.cannotDeleteAdmin'));
            } else {
                setError(extractApiError(err, t('admin.users.deleteError')));
            }
        }
    };

    /** Users whose email, first name or last name matches the search text. */
    const filteredUsers = useMemo(() => {
        const query = search.trim().toLowerCase();
        if (!query) return users;
        return users.filter(
            (u) =>
                u.email.toLowerCase().includes(query) ||
                u.firstName.toLowerCase().includes(query) ||
                u.lastName.toLowerCase().includes(query)
        );
    }, [users, search]);

    return (
        <div className="max-w-3xl mx-auto mt-10 mb-10 p-6 bg-white rounded-lg shadow-md flex flex-col gap-6">
            <h2 className="text-2xl font-bold text-emerald-600">
                {t('admin.users.title')}
            </h2>

            {error && <p className="text-red-500 text-sm">{error}</p>}
            {successMsg && <p className="text-emerald-600 text-sm font-bold">{successMsg}</p>}

            <input
                type="text"
                placeholder={t('admin.users.searchPlaceholder')}
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="w-full border border-gray-300 p-2 rounded text-sm focus:outline-none focus:border-emerald-500"
            />

            <div className="flex flex-col divide-y divide-gray-200 border border-gray-200 rounded">
                {loading ? (
                    <p className="p-4 text-gray-500 text-sm text-center">
                        {t('common.loading')}
                    </p>
                ) : filteredUsers.length === 0 ? (
                    <p className="p-4 text-gray-500 text-sm text-center">
                        {t('admin.users.empty')}
                    </p>
                ) : (
                    filteredUsers.map((user) => {
                        const isUserAdmin =
                            user.role === 'ADMIN' || user.role === 'ROLE_ADMIN';
                        return (
                            <div
                                key={user.id}
                                className="p-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
                            >
                                <div className="flex flex-col gap-0.5">
                                    <div className="flex flex-wrap items-center gap-2">
                                        <span className="font-medium text-gray-800">
                                            {user.firstName} {user.lastName}
                                        </span>
                                        <span
                                            className={`text-xs px-2 py-0.5 rounded-full font-semibold ${
                                                isUserAdmin
                                                    ? 'bg-emerald-100 text-emerald-800'
                                                    : 'bg-gray-100 text-gray-600'
                                            }`}
                                        >
                                            {isUserAdmin
                                                ? t('admin.users.roleAdmin')
                                                : t('admin.users.roleUser')}
                                        </span>
                                    </div>
                                    <span className="text-xs text-gray-500">
                                        {user.email}
                                    </span>
                                </div>

                                {!isUserAdmin && (
                                    <div className="flex items-center gap-3 self-end sm:self-center shrink-0">
                                        {deletingUserId === user.id ? (
                                            <>
                                                <span className="text-xs text-red-600 font-semibold">
                                                    {t('admin.users.confirmDelete')}
                                                </span>
                                                <button
                                                    type="button"
                                                    onClick={() => handleDeleteUser(user.id)}
                                                    className="bg-red-600 text-white text-sm px-3 py-1 rounded hover:bg-red-700 transition"
                                                >
                                                    {t('tags.yes')}
                                                </button>
                                                <button
                                                    type="button"
                                                    onClick={() => setDeletingUserId(null)}
                                                    className="bg-gray-200 text-gray-700 text-sm px-3 py-1 rounded hover:bg-gray-300 transition"
                                                >
                                                    {t('tags.no')}
                                                </button>
                                            </>
                                        ) : (
                                            <button
                                                type="button"
                                                onClick={() => {
                                                    setError('');
                                                    setSuccessMsg('');
                                                    setDeletingUserId(user.id);
                                                }}
                                                className="text-sm text-red-600 hover:underline font-medium"
                                            >
                                                {t('admin.users.delete')}
                                            </button>
                                        )}
                                    </div>
                                )}
                            </div>
                        );
                    })
                )}
            </div>
        </div>
    );
}