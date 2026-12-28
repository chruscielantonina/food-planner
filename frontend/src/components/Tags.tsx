import { useState, useEffect, useContext, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import axiosClient from '../api/axiosClient';
import { AuthContext } from '../context/AuthContext';
import type { Tag } from './TagSelector';
import { localizedName } from '../utils/localizedName';
import { initialNameFields, toNamePayload, type NameFieldValues } from '../utils/bilingualName';

/** Empty Polish and English name, used to clear the forms. */
const EMPTY_NAMES: NameFieldValues = { pl: '', en: '' };

/**
 * Page with the tags that describe meals and ingredients. Every user can browse and add tags, while editing and
 * deleting them is available only to administrators.
 */
export default function Tags() {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');
    const authContext = useContext(AuthContext);
    const isAdmin =
        authContext?.role === 'ADMIN' || authContext?.role === 'ROLE_ADMIN';

    const [tags, setTags] = useState<Tag[]>([]);
    const [search, setSearch] = useState('');
    /** Names of the new tag typed in the form. */
    const [newNames, setNewNames] = useState<NameFieldValues>(EMPTY_NAMES);
    /** Id of the tag that is being edited. */
    const [editingId, setEditingId] = useState<string | null>(null);
    /** Names typed for the edited tag. */
    const [editingNames, setEditingNames] = useState<NameFieldValues>(EMPTY_NAMES);
    /** Id of the tag whose deletion waits for confirmation. */
    const [deletingId, setDeletingId] = useState<string | null>(null);
    const [error, setError] = useState('');
    const [successMsg, setSuccessMsg] = useState('');

    /** Loads all tags. */
    const fetchTags = useCallback(async () => {
        try {
            const response = await axiosClient.get<Tag[]>('/tags');
            setTags(response.data);
        } catch {
            setError(t('tags.loadError'));
        }
    }, [t]);

    /** Loads the tags when the page opens. */
    useEffect(() => {
        const loadTags = async () => {
            await fetchTags();
        };
        loadTags();
    }, [fetchTags]);

    /** Creates a new tag; one of the two names is enough. */
    const handleCreate = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        setSuccessMsg('');

        const payload = toNamePayload(newNames);
        if (!payload) {
            setError(t('tags.nameRequired'));
            return;
        }

        try {
            await axiosClient.post('/tags', payload);
            setNewNames(EMPTY_NAMES);
            setSuccessMsg(t('tags.created'));
            await fetchTags();
        } catch {
            setError(t('tags.createError'));
        }
    };

    /** Opens the edit form of a tag, filled with its names. */
    const startEditing = (tag: Tag) => {
        setEditingId(tag.id);
        setEditingNames(initialNameFields(tag.name, tag.nameEn, isEn));
        setDeletingId(null);
        setError('');
        setSuccessMsg('');
    };

    /** Saves the new names of a tag. */
    const handleUpdate = async (id: string) => {
        setError('');
        setSuccessMsg('');

        const payload = toNamePayload(editingNames);
        if (!payload) {
            setError(t('tags.nameRequired'));
            return;
        }

        try {
            await axiosClient.put(`/tags/${id}`, payload);
            setEditingId(null);
            setEditingNames(EMPTY_NAMES);
            setSuccessMsg(t('tags.updated'));
            await fetchTags();
        } catch {
            setError(t('tags.updateError'));
        }
    };

    /** Deletes a tag, unless it is still used in meals or exclusions. */
    const handleDelete = async (id: string) => {
        setError('');
        setSuccessMsg('');

        try {
            await axiosClient.delete(`/tags/${id}`);
            setDeletingId(null);
            setSuccessMsg(t('tags.deleted'));
            await fetchTags();
        } catch (err) {
            if (axios.isAxiosError(err) && err.response?.status === 409) {
                setError(t('tags.deleteConflict'));
            } else {
                setError(t('tags.deleteError'));
            }
        }
    };

    /** Order of the name fields, with the interface language first. */
    const nameOrder: Array<keyof NameFieldValues> = isEn ? ['en', 'pl'] : ['pl', 'en'];
    /** Returns the hint shown in the name field of the given language. */
    const namePlaceholder = (lang: keyof NameFieldValues) =>
        lang === 'pl' ? t('tags.namePlPlaceholder') : t('tags.nameEnPlaceholder');

    /** Returns the name in the other language, or a note that the tag has only one name. */
    const otherLanguageName = (tag: Tag) => {
        if (!tag.nameEn) return t('tags.nameEnMissing');
        if (tag.nameEn === tag.name) return t('tags.namePlMissing');
        return isEn ? tag.name : tag.nameEn;
    };

    /** Tags that match the search text, sorted by the displayed name. */
    const filteredTags = tags
        .filter((tag) => {
            const query = search.toLowerCase();
            return (
                tag.name.toLowerCase().includes(query) ||
                (tag.nameEn?.toLowerCase().includes(query) ?? false)
            );
        })
        .sort((a, b) =>
            localizedName(a.name, a.nameEn, isEn).localeCompare(localizedName(b.name, b.nameEn, isEn))
        );

    return (
        <div className="max-w-3xl mx-auto mt-10 p-6 bg-white rounded-lg shadow-md flex flex-col gap-6">
            <h2 className="text-2xl font-bold text-emerald-600">{t('tags.title')}</h2>

            <form onSubmit={handleCreate} className="flex flex-wrap gap-3">
                {nameOrder.map((lang) => (
                    <input
                        key={lang}
                        type="text"
                        placeholder={namePlaceholder(lang)}
                        value={newNames[lang]}
                        onChange={(e) => setNewNames({ ...newNames, [lang]: e.target.value })}
                        minLength={2}
                        maxLength={30}
                        className="flex-1 min-w-48 border border-gray-300 p-2 rounded focus:outline-none focus:border-emerald-500"
                    />
                ))}
                <button
                    type="submit"
                    className="bg-emerald-600 text-white font-bold px-5 py-2 rounded hover:bg-emerald-700 transition"
                >
                    {t('tags.add')}
                </button>
            </form>

            {error && <p className="text-red-500 text-sm">{error}</p>}
            {successMsg && <p className="text-emerald-600 text-sm font-bold">{successMsg}</p>}

            <input
                type="text"
                placeholder={t('tags.filterPlaceholder')}
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="w-full border border-gray-300 p-2 rounded text-sm focus:outline-none focus:border-emerald-500"
            />

            <div className="flex flex-col divide-y divide-gray-200 border border-gray-200 rounded">
                {filteredTags.length === 0 ? (
                    <p className="p-4 text-gray-500 text-sm text-center">{t('tags.empty')}</p>
                ) : (
                    filteredTags.map((tag) => (
                        <div
                            key={tag.id}
                            className="p-3 flex items-center justify-between gap-4"
                        >
                            {editingId === tag.id ? (
                                <div className="flex flex-1 flex-wrap items-center gap-2">
                                    {nameOrder.map((lang) => (
                                        <input
                                            key={lang}
                                            type="text"
                                            value={editingNames[lang]}
                                            onChange={(e) =>
                                                setEditingNames({ ...editingNames, [lang]: e.target.value })
                                            }
                                            placeholder={namePlaceholder(lang)}

                                            minLength={2}
                                            maxLength={30}
                                            className="flex-1 min-w-36 border border-gray-300 p-1.5 rounded text-sm focus:outline-none focus:border-emerald-500"
                                        />
                                    ))}
                                    <button
                                        type="button"
                                        onClick={() => handleUpdate(tag.id)}
                                        className="bg-emerald-600 text-white text-sm px-3 py-1.5 rounded hover:bg-emerald-700 transition"
                                    >
                                        {t('common.save')}
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => setEditingId(null)}
                                        className="bg-gray-200 text-gray-700 text-sm px-3 py-1.5 rounded hover:bg-gray-300 transition"
                                    >
                                        {t('common.cancel')}
                                    </button>
                                </div>
                            ) : (
                                <>
                                    <span className="flex flex-wrap items-baseline gap-2">
                                        <span className="font-medium text-gray-800">
                                            {localizedName(tag.name, tag.nameEn, isEn)}
                                        </span>
                                        <span className="text-xs text-gray-400">
                                            {otherLanguageName(tag)}
                                        </span>
                                    </span>

                                    {isAdmin && (
                                        <div className="flex items-center gap-2">
                                            {deletingId === tag.id ? (
                                                <>
                                                    <span className="text-xs text-red-600 font-semibold">
                                                        {t('tags.confirmDelete')}
                                                    </span>
                                                    <button
                                                        type="button"
                                                        onClick={() => handleDelete(tag.id)}
                                                        className="bg-red-600 text-white text-sm px-3 py-1 rounded hover:bg-red-700 transition"
                                                    >
                                                        {t('tags.yes')}
                                                    </button>
                                                    <button
                                                        type="button"
                                                        onClick={() => setDeletingId(null)}
                                                        className="bg-gray-200 text-gray-700 text-sm px-3 py-1 rounded hover:bg-gray-300 transition"
                                                    >
                                                        {t('tags.no')}
                                                    </button>
                                                </>
                                            ) : (
                                                <>
                                                    <button
                                                        type="button"
                                                        onClick={() => startEditing(tag)}
                                                        className="text-sm text-emerald-700 hover:underline font-medium"
                                                    >
                                                        {t('tags.edit')}
                                                    </button>
                                                    <button
                                                        type="button"
                                                        onClick={() => setDeletingId(tag.id)}
                                                        className="text-sm text-red-600 hover:underline font-medium"
                                                    >
                                                        {t('tags.delete')}
                                                    </button>
                                                </>
                                            )}
                                        </div>
                                    )}
                                </>
                            )}
                        </div>
                    ))
                )}
            </div>
        </div>
    );
}