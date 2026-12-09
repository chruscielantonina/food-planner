import type { TFunction } from 'i18next';
import type { MealSource } from '../types/calendar';
import type { Meal } from '../types/meal';

export const MEAL_SOURCES: MealSource[] = ['ALL', 'OWN', 'FAVORITES', 'OWN_AND_FAVORITES'];

const STORAGE_KEY = 'foodplanner_meal_source';

/**
 * Returns the meal source last chosen by the user (UI preference stored in the browser).
 */
export function loadPreferredMealSource(): MealSource {
    const stored = localStorage.getItem(STORAGE_KEY);
    return MEAL_SOURCES.includes(stored as MealSource) ? (stored as MealSource) : 'ALL';
}

export function savePreferredMealSource(source: MealSource): void {
    localStorage.setItem(STORAGE_KEY, source);
}

/**
 * Counts how many meals visible to the user end up in the pool for each source.
 * Mirrors the filtering in RecommendationService.filterByMealSource.
 */
export function countMealsBySource(
    meals: Meal[],
    currentUserId: string | null | undefined
): Record<MealSource, number> {
    const isOwn = (m: Meal) => Boolean(currentUserId) && m.userId === currentUserId;
    return {
        ALL: meals.length,
        OWN: meals.filter(isOwn).length,
        FAVORITES: meals.filter((m) => m.isFavorite).length,
        OWN_AND_FAVORITES: meals.filter((m) => isOwn(m) || m.isFavorite).length,
    };
}

/**
 * The backend returns generator errors and warnings in English.
 * Known messages are translated to the UI language, unknown ones are returned unchanged.
 */
const ERROR_KEYS: Record<string, string> = {
    'No meals found for the selected meal source.': 'calendar.backend.noMealsForSource',
    'No available meals found to generate a plan.': 'calendar.backend.noMealsAvailable',
    'No available meals found to recommend.': 'calendar.backend.noMealsAvailable',
    'No eligible meals remain after applying user exclusions.': 'calendar.backend.allExcluded',
    'dateFrom cannot be after dateTo.': 'calendar.generate.invalidRange',
};

export function translateBackendMessage(message: string, t: TFunction): string {
    const key = ERROR_KEYS[message.trim()];
    if (key) return t(key);

    const rangeMatch = message.match(/^Plan generation range cannot exceed (\d+) days\.$/);
    if (rangeMatch) return t('calendar.backend.rangeTooLong', { days: rangeMatch[1] });

    return message;
}

export function translatePlanWarning(warning: string, t: TFunction): string {
    let m = warning.match(/^(\d{4}-\d{2}-\d{2}): no combination within calorie tolerance/);
    if (m) return t('calendar.warnings.tolerance', { date: m[1] });

    m = warning.match(/^(\d{4}-\d{2}-\d{2}): not enough meals with distinct leading ingredients/);
    if (m) return t('calendar.warnings.leadingRepeated', { date: m[1] });

    m = warning.match(/^(\d{4}-\d{2}-\d{2}): not enough distinct meals/);
    if (m) return t('calendar.warnings.mealRepeated', { date: m[1] });

    m = warning.match(/^No meals matched tags for slot (\w+);/);
    if (m) return t('calendar.warnings.noTagMatch', { slot: t(`mealTypes.${m[1]}`) });

    m = warning.match(/^No unused alternative meals available for slot (\w+);/);
    if (m) return t('calendar.warnings.noAlternatives', { slot: t(`mealTypes.${m[1]}`) });

    if (warning.startsWith('All alternative meals share a leading ingredient')) {
        return t('calendar.warnings.sharedLeading');
    }
    if (warning.startsWith('DieteticProfile not configured')) {
        return t('calendar.warnings.noProfile');
    }
    return warning;
}
