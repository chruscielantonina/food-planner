import { useState, useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { localizedName } from '../utils/localizedName';
import { toNamePayload, type NameFieldValues } from '../utils/bilingualName';

export interface Tag {
    id: string;
    name: string;
    nameEn?: string | null;
}

interface TagSelectorProps {
    selectedTagIds: string[];
    onChange: (tagIds: string[]) => void;
    label?: string;
    variant?: 'default' | 'danger';
    /** Shows "+ Add tag" so the user can create a tag in place (UC-9.2); the new tag is selected */
    allowCreate?: boolean;
}

const TAG_MIN_LENGTH = 2;
const TAG_MAX_LENGTH = 30;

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

    const [creating, setCreating] = useState(false);
    const [newNames, setNewNames] = useState<NameFieldValues>({ pl: '', en: '' });
    const [createError, setCreateError] = useState('');
    const [savingTag, setSavingTag] = useState(false);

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

    const toggleTag = (id: string) => {
        if (selectedTagIds.includes(id)) {
            onChange(selectedTagIds.filter((tagId) => tagId !== id));
        } else {
            onChange([...selectedTagIds, id]);
        }
    };

    const openCreate = () => {
        // Prefill with the search text, since that is usually the missing tag
        setNewNames(isEn ? { pl: '', en: search.trim() } : { pl: search.trim(), en: '' });
        setCreateError('');
        setCreating(true);
    };

    const closeCreate = () => {
        setCreating(false);
        setNewNames({ pl: '', en: '' });
        setCreateError('');
    };

    const handleCreateTag = async () => {
        const payload = toNamePayload(newNames);
        const lengths = [newNames.pl.trim(), newNames.en.trim()].filter(Boolean).map((n) => n.length);
        if (!payload || lengths.some((len) => len < TAG_MIN_LENGTH || len > TAG_MAX_LENGTH)) {
            setCreateError(t('tagSelector.invalidLength'));
            return;
        }

        // If a tag with either name already exists (in any language), just select it instead of creating a duplicate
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

    const handleCreateKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
        // Enter must create the tag, not submit the surrounding form
        if (e.key === 'Enter') {
            e.preventDefault();
            handleCreateTag();
        } else if (e.key === 'Escape') {
            e.preventDefault();
            e.stopPropagation();
            closeCreate();
        }
    };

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

    const selectedClasses =
        variant === 'danger'
            ? 'bg-red-600 text-white border-red-600'
            : 'bg-emerald-600 text-white border-emerald-600';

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
                        {/* The name in the interface language comes first; the other one is optional */}
                        {(isEn ? (['en', 'pl'] as const) : (['pl', 'en'] as const)).map((lang, index) => (
                            <input
                                key={lang}
                                type="text"
                                autoFocus={index === 0}
                                value={newNames[lang]}
                                maxLength={TAG_MAX_LENGTH}
                                placeholder={
                                    index === 0
                                        ? t('tagSelector.newPlaceholder')
                                        : t(isEn ? 'tagSelector.newPlPlaceholder' : 'tagSelector.newEnPlaceholder')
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