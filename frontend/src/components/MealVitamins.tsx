import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import type { Meal } from '../types/meal';
import type { Ingredient } from '../types/ingredient';

/** Code of a vitamin tracked by the application. */
type VitaminCode = 'VITAMIN_A' | 'VITAMIN_C' | 'VITAMIN_D' | 'VITAMIN_E' | 'VITAMIN_B12';

/** Description of a vitamin: where its values come from and how they are shown. */
interface VitaminDefinition {
    /** Code of the vitamin. */
    code: VitaminCode;
    /** Unit of the amount, e.g. `mg`. */
    unit: string;
    /** Amount per 100 g of the ingredient. */
    per100g: (ingredient: Ingredient) => number | null;
    /** Key of the daily target in the dietetic profile. */
    targetKey: keyof VitaminTargets;
    /** Daily target used when the user has no profile (same values as the backend analytics). */
    defaultTarget: number;
}

/** Daily vitamin targets from the dietetic profile. */
interface VitaminTargets {
    /** Vitamin A target in micrograms. */
    targetVitaminAMcg?: number | null;
    /** Vitamin C target in milligrams. */
    targetVitaminCMg?: number | null;
    /** Vitamin D target in micrograms. */
    targetVitaminDMcg?: number | null;
    /** Vitamin E target in milligrams. */
    targetVitaminEMg?: number | null;
    /** Vitamin B12 target in micrograms. */
    targetVitaminB12Mcg?: number | null;
}

/** Vitamins shown in the meal details, with their default daily targets. */
const VITAMINS: VitaminDefinition[] = [
    { code: 'VITAMIN_A', unit: 'µg', per100g: (i) => i.vitaminA100g, targetKey: 'targetVitaminAMcg', defaultTarget: 900 },
    { code: 'VITAMIN_C', unit: 'mg', per100g: (i) => i.vitaminC100g, targetKey: 'targetVitaminCMg', defaultTarget: 90 },
    { code: 'VITAMIN_D', unit: 'µg', per100g: (i) => i.vitaminD100g, targetKey: 'targetVitaminDMcg', defaultTarget: 15 },
    { code: 'VITAMIN_E', unit: 'mg', per100g: (i) => i.vitaminE100g, targetKey: 'targetVitaminEMg', defaultTarget: 10 },
    { code: 'VITAMIN_B12', unit: 'µg', per100g: (i) => i.vitaminB12100g, targetKey: 'targetVitaminB12Mcg', defaultTarget: 2.4 },
];

/** Properties of the vitamin list. */
interface MealVitaminsProps {
    /** Meal whose vitamins are shown. */
    meal: Meal;
    /** Number of portions shown: 1 for a single portion, `defaultServings` for the whole meal. */
    portions: number;
}

/**
 * Formats an amount with fewer decimal places for larger numbers.
 *
 * @param value - the amount to format
 * @returns the rounded amount as text
 */
function formatAmount(value: number): string {
    if (value >= 100) return String(Math.round(value));
    if (value >= 10) return String(Math.round(value * 10) / 10);
    return String(Math.round(value * 100) / 100);
}

/**
 * Vitamin content of a meal, for one portion or the whole meal. Each amount is compared with the recommended
 * daily intake from the user's profile, or with the default one when there is no profile.
 */
export default function MealVitamins({ meal, portions }: MealVitaminsProps) {
    const { t } = useTranslation();
    /** Daily targets of the user, or null until they are loaded. */
    const [targets, setTargets] = useState<VitaminTargets | null>(null);

    /** Loads the daily targets; without a profile the default ones are used. */
    useEffect(() => {
        let active = true;
        axiosClient
            .get<VitaminTargets>('/profile/me')
            .then((response) => {
                if (active) setTargets(response.data ?? {});
            })
            .catch(() => {
                if (active) setTargets({});
            });
        return () => {
            active = false;
        };
    }, []);

    const servings = Math.max(1, meal.defaultServings || 1);
    /** Part of the whole meal that is shown. */
    const scale = portions / servings;

    /** True when some ingredients have no vitamin data, so the amounts may be too low. */
    const missingData = meal.ingredients.some((mi) =>
        VITAMINS.some((vit) => vit.per100g(mi.ingredient) == null)
    );

    /** Amount and percentage of the daily target for each vitamin. */
    const rows = VITAMINS.map((vit) => {
        const known = meal.ingredients.filter((mi) => vit.per100g(mi.ingredient) != null);
        const amount =
            known.reduce((sum, mi) => sum + (vit.per100g(mi.ingredient) ?? 0) * (mi.weightG / 100), 0) *
            scale;
        const profileTarget = targets?.[vit.targetKey];
        const target = profileTarget && profileTarget > 0 ? profileTarget : vit.defaultTarget;
        return {
            ...vit,
            hasData: known.length > 0,
            amount,
            percent: target > 0 ? (amount / target) * 100 : 0,
            target,
        };
    });

    if (meal.ingredients.length === 0) {
        return null;
    }

    /** True when no vitamin data is known for this meal. */
    const noDataAtAll = rows.every((row) => !row.hasData);

    return (
        <div className="border-t border-gray-100 pt-4">
            <div className="text-xs font-bold text-gray-500 uppercase tracking-wide mb-1">
                {t('meals.vitaminsTitle')}
            </div>
            {noDataAtAll ? (
                <p className="text-xs text-gray-400">{t('meals.vitaminsNone')}</p>
            ) : (
                <>
                    <p className="text-xs text-gray-400 mb-3">{t('meals.vitaminsHint')}</p>
                    <div className="flex flex-col gap-2.5">
                        {rows.map((row) => (
                            <div key={row.code}>
                                <div className="flex justify-between gap-2 text-xs text-gray-600 mb-1">
                                    <span className="font-semibold text-gray-800">
                                        {t(`summary.vitaminNames.${row.code}`)}
                                    </span>
                                    {row.hasData ? (
                                        <span>
                                            {formatAmount(row.amount)} {row.unit}{' '}
                                            <span className="text-gray-400">
                                                ({Math.round(row.percent)}% {t('meals.rws')})
                                            </span>
                                        </span>
                                    ) : (
                                        <span className="text-gray-400">{t('meals.vitaminNoData')}</span>
                                    )}
                                </div>
                                <div className="w-full h-1.5 bg-gray-200 rounded-full overflow-hidden">
                                    <div
                                        className="h-full bg-sky-500 transition-all"
                                        style={{ width: `${row.hasData ? Math.min(100, row.percent) : 0}%` }}
                                    />
                                </div>
                            </div>
                        ))}
                    </div>
                    {missingData && (
                        <p className="text-xs text-amber-600 mt-3">{t('meals.vitaminsPartial')}</p>
                    )}
                </>
            )}
        </div>
    );
}