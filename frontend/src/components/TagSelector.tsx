import { useState, useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { localizedName } from '../utils/localizedName';
import { toNamePayload, type NameFieldValues } from '../utils/bilingualName';

/** Tag that describes a meal or an ingredient, e.g. "vegan". */
export interface Tag {
    /** Unique identifier of the tag. */
    id: string;
    /** Polish name of the tag. */
    name: string;
    /** English name of the tag. */
    nameEn?: string | null;
}

/** Properties of the tag selector. */
interface TagSelectorProps {
    /** Ids of the selected tags. */
    selectedTagIds: string[];
    /** Called with the new list of selected ids. */
    onChange: (tagIds: string[]) => void;
    /** Label shown above the list. */
    label?: string;
    /** Color of the selected tags: green by default, red (`danger`) for exclusions. */
    variant?: 'default' | 'danger';
    /** Shows a button for creating a new tag, which is selected right after it is saved. */
    allowCreate?: boolean;
}

/** Minimum length of a tag name. */
const TAG_MIN_LENGTH = 2;
/** Maximum length of a tag name. */
const TAG_MAX_LENGTH = 30;

/**
 * List of tags with a search field, in which the user can select any number of tags. It is used to describe
 * meals, filter them and choose dietary exclusions. If allowed, a missing tag can be created without leaving
 * the form.
 */
export default function TagSelector({
                                        selectedTagIds,
                                        onChange,
                                        label,
                                        variant = 'default',
                                        allowCreate = false,
                                    }: TagSelectorProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');

    const [tags, setTags] = useState<Tag[]>([]);
    const [search, setSearch] = useState('');
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');

    /** True when the form for a new tag is open. */
    const [creating, setCreating] = useState(false);
    const [newNames, setNewNames] = useState<NameFieldValues>({ pl: '', en: '' });
    const [createError, setCreateError] = useState('');
    const [savingTag, setSavingTag] = useState(false);

    /** Loads all tags once. */
    useEffect(() => {
        const fetchTags = async () => {
            try {
                const response = await axiosClient.get<Tag[]>('/tags');
                setTags(response.data);
            } catch {
                setError(t('tagSelector.loadError'));
            } finally {
                setLoading(false);
            }
        };
        fetchTags();
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    /** Selects or unselects a tag. */
    const toggleTag = (id: string) => {
        if (selectedTagIds.includes(id)) {
            onChange(selectedTagIds.filter((tagId) => tagId !== id));
        } else {
            onChange([...selectedTagIds, id]);
        }
    };

    /** Opens the form for a new tag, filled with the search text, because it is usually the missing tag. */
    const openCreate = () => {
        setNewNames(isEn ? { pl: '', en: search.trim() } : { pl: search.trim(), en: '' });
        setCreateError('');
        setCreating(true);
    };

    /** Closes the form for a new tag and clears it. */
    const closeCreate = () => {
        setCreating(false);
        setNewNames({ pl: '', en: '' });
        setCreateError('');
    };

    /**
     * Creates a tag and selects it. If a tag with the same name already exists in either language, it is
     * selected instead.
     */
    const handleCreateTag = async () => {
        const payload = toNamePayload(newNames);
        if (!payload) {
            setCreateError(t('tagSelector.nameRequired'));
            return;
        }
        const lengths = [newNames.pl.trim(), newNames.en.trim()].filter(Boolean).map((n) => n.length);
        if (lengths.some((len) => len < TAG_MIN_LENGTH || len > TAG_MAX_LENGTH)) {
            setCreateError(t('tagSelector.invalidLength'));
            return;
        }

        const wanted = [payload.name, payload.nameEn]
            .filter((n): n is string => Boolean(n))
            .map((n) => n.toLowerCase());
        const existing = tags.find(
            (tag) =>
                wanted.includes(tag.name.toLowerCase()) ||
                (tag.nameEn != null && wanted.includes(tag.nameEn.toLowerCase()))
        );
        if (existing) {
            if (!selectedTagIds.includes(existing.id)) {
                onChange([...selectedTagIds, existing.id]);
            }
            setSearch('');
            closeCreate();
            return;
        }

        setSavingTag(true);
        setCreateError('');
        try {
            const response = await axiosClient.post<Tag>('/tags', payload);
            const created = response.data;
            setTags((prev) =>
                [...prev, created].sort((a, b) => a.name.localeCompare(b.name))
            );
            onChange([...selectedTagIds, created.id]);
            setSearch('');
            closeCreate();
        } catch {
            setCreateError(t('tagSelector.createError'));
        } finally {
            setSavingTag(false);
        }
    };

    /** Creates the tag on Enter, without submitting the surrounding form, and closes the form on Escape. */
    const handleCreateKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
        if (e.key === 'Enter') {
            e.preventDefault();
            handleCreateTag();
        } else if (e.key === 'Escape') {
            e.preventDefault();
            e.stopPropagation();
            closeCreate();
        }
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

    /** CSS classes of a selected tag. */
    const selectedClasses =
        variant === 'danger'
            ? 'bg-red-600 text-white border-red-600'
            : 'bg-emerald-600 text-white border-emerald-600';

    /** CSS classes of an unselected tag. */
    const unselectedClasses =
        variant === 'danger'
            ? 'bg-white text-gray-700 border-gray-300 hover:border-red-400'
            : 'bg-white text-gray-700 border-gray-300 hover:border-emerald-500';

    return (
        <div className="flex flex-col gap-2">
            <span className="block text-gray-700 text-sm font-bold">
                {label ?? t('tagSelector.defaultLabel')}
            </span>

            <input
                type="text"
                placeholder={t('tagSelector.searchPlaceholder')}
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="w-full border border-gray-300 p-2 rounded text-sm focus:outline-none focus:border-emerald-500"
            />

            {allowCreate && !creating && (
                <button
                    type="button"
                    onClick={openCreate}
                    className="self-end text-xs font-semibold text-emerald-700 hover:underline cursor-pointer"
                >
                    + {t('tagSelector.add')}
                </button>
            )}

            {allowCreate && creating && (
                <div className="flex flex-col gap-1 bg-gray-50 border border-gray-200 rounded p-2">
                    <div className="flex flex-wrap gap-2">
                        {(isEn ? (['en', 'pl'] as const) : (['pl', 'en'] as const)).map((lang, index) => (
                            <input
                                key={lang}
                                type="text"
                                autoFocus={index === 0}
                                value={newNames[lang]}
                                maxLength={TAG_MAX_LENGTH}
                                placeholder={
                                    lang === 'pl' ? t('tagSelector.newPlPlaceholder') : t('tagSelector.newEnPlaceholder')
                                }

                                onChange={(e) => setNewNames({ ...newNames, [lang]: e.target.value })}
                                onKeyDown={handleCreateKeyDown}
                                className="flex-1 min-w-36 border border-gray-300 bg-white p-1.5 rounded text-sm focus:outline-none focus:border-emerald-500"
                            />
                        ))}
                        <button
                            type="button"
                            onClick={handleCreateTag}
                            disabled={savingTag}
                            className="px-3 py-1.5 rounded text-xs font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition disabled:opacity-50 cursor-pointer"
                        >
                            {t('tagSelector.create')}
                        </button>
                        <button
                            type="button"
                            onClick={closeCreate}
                            className="px-3 py-1.5 rounded text-xs font-medium text-gray-700 bg-gray-200 hover:bg-gray-300 transition cursor-pointer"
                        >
                            {t('common.cancel')}
                        </button>
                    </div>
                    {createError && <p className="text-xs text-red-600">{createError}</p>}
                </div>
            )}

            {loading && <p className="text-sm text-gray-500">{t('tagSelector.loading')}</p>}
            {error && <p className="text-sm text-red-500">{error}</p>}

            {!loading && !error && (
                <div className="flex flex-wrap gap-2 mt-1">
                    {filteredTags.length === 0 ? (
                        <p className="text-sm text-gray-400">{t('tagSelector.empty')}</p>
                    ) : (
                        filteredTags.map((tag) => {
                            const isSelected = selectedTagIds.includes(tag.id);
                            return (
                                <button
                                    key={tag.id}
                                    type="button"
                                    onClick={() => toggleTag(tag.id)}
                                    aria-pressed={isSelected}
                                    className={`px-3 py-1 rounded-full text-sm border transition ${
                                        isSelected ? selectedClasses : unselectedClasses
                                    }`}
                                >
                                    {localizedName(tag.name, tag.nameEn, isEn)}
                                </button>
                            );
                        })
                    )}
                </div>
            )}
        </div>
    );
}