import { useState, useEffect, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import type { Ingredient } from '../types/ingredient';
import { localizedName } from '../utils/localizedName';

/** Maximum number of search results shown at once. */
const MAX_RESULTS = 8;

/** CSS classes of the search field. */
const INPUT_CLASS =
    'w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500';

/** Ingredient excluded from the user's diet. */
export interface ExcludedIngredient {
    /** Id of the ingredient. */
    id: string;
    /** Polish name of the ingredient. */
    name: string;
    /** English name of the ingredient. */
    nameEn?: string | null;
}

/** Properties of the ingredient exclusion picker. */
interface IngredientExclusionPickerProps {
    /** Label shown above the field. */
    label: string;
    /** Ingredients that are already excluded. */
    selected: ExcludedIngredient[];
    /** Called with the ingredient to exclude. */
    onAdd: (ingredient: Ingredient) => void;
    /** Called with the id of the ingredient to remove from the exclusions. */
    onRemove: (ingredientId: string) => void;
}

/**
 * Search field for excluding single ingredients (e.g. chicken) in addition to whole tags.
 * Excluded ingredients are shown as removable chips above the search field.
 * The parent decides whether a change is saved right away or later.
 */
export default function IngredientExclusionPicker({
                                                      label,
                                                      selected,
                                                      onAdd,
                                                      onRemove,
                                                  }: IngredientExclusionPickerProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');

    const [ingredients, setIngredients] = useState<Ingredient[]>([]);
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState('');
    const [search, setSearch] = useState('');

    /** Loads the ingredients to search in. */
    useEffect(() => {
        const fetchIngredients = async () => {
            try {
                const response = await axiosClient.get<Ingredient[]>('/ingredients');
                setIngredients(response.data);
            } catch {
                setLoadError(t('dietProfile.ingredientsLoadError'));
            } finally {
                setLoading(false);
            }
        };

        fetchIngredients();
    }, [t]);

    /** Ids of the ingredients that are already excluded. */
    const selectedIds = useMemo(() => new Set(selected.map((s) => s.id)), [selected]);

    /** Ingredients that match the search text and are not excluded yet, verified ones first. */
    const results = useMemo(() => {
        const query = search.trim().toLowerCase();
        if (!query) return [];
        return ingredients
            .filter(
                (ing) =>
                    !selectedIds.has(ing.id) &&
                    (ing.name.toLowerCase().includes(query) ||
                        (ing.nameEn?.toLowerCase().includes(query) ?? false) ||
                        (ing.brand?.toLowerCase().includes(query) ?? false))
            )
            .sort((a, b) => Number(b.verified) - Number(a.verified))
            .slice(0, MAX_RESULTS);
    }, [ingredients, selectedIds, search]);

    /** Excludes the ingredient and clears the search field. */
    const handleAdd = (ingredient: Ingredient) => {
        onAdd(ingredient);
        setSearch('');
    };

    return (
        <div className="flex flex-col gap-2">
            <span className="block text-gray-700 text-sm font-semibold">{label}</span>

            {selected.length > 0 && (
                <div className="flex flex-wrap gap-2">
                    {selected.map((item) => (
                        <span
                            key={item.id}
                            className="inline-flex items-center gap-1 text-xs font-semibold px-2.5 py-1 rounded-full bg-red-100 text-red-700"
                        >
                            {localizedName(item.name, item.nameEn, isEn)}
                            <button
                                type="button"
                                onClick={() => onRemove(item.id)}
                                aria-label={t('dietProfile.removeExclusion')}
                                className="text-red-500 hover:text-red-800 leading-none cursor-pointer"
                            >
                                ×
                            </button>
                        </span>
                    ))}
                </div>
            )}

            <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                onKeyDown={(e) => {
                    if (e.key === 'Enter') e.preventDefault();
                }}
                placeholder={t('dietProfile.searchIngredientPlaceholder')}
                disabled={loading || Boolean(loadError)}
                className={INPUT_CLASS}
            />

            {loadError && <p className="text-red-500 text-xs">{loadError}</p>}

            {search.trim() !== '' && !loading && !loadError && (
                <div className="max-h-48 overflow-y-auto border border-gray-200 rounded-lg divide-y divide-gray-100">
                    {results.length === 0 ? (
                        <p className="p-3 text-xs text-gray-400 text-center">{t('addEntry.noIngredients')}</p>
                    ) : (
                        results.map((ing) => (
                            <button
                                key={ing.id}
                                type="button"
                                onClick={() => handleAdd(ing)}
                                className="w-full text-left px-3 py-2 text-sm flex items-center justify-between gap-2 hover:bg-red-50 transition cursor-pointer"
                            >
                                <span className="truncate text-gray-700">
                                    {localizedName(ing.name, ing.nameEn, isEn)}
                                    {ing.brand && (
                                        <span className="text-xs text-gray-500"> ({ing.brand})</span>
                                    )}
                                </span>
                                <span className="text-xs font-semibold text-red-600 shrink-0">
                                    + {t('dietProfile.excludeAction')}
                                </span>
                            </button>
                        ))
                    )}
                </div>
            )}
        </div>
    );
}
