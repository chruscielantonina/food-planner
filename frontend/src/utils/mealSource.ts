import type { TFunction } from 'i18next';
import type { MealSource } from '../types/calendar';
import type { Meal } from '../types/meal';

/** All meal sources, in the order in which they are shown. */
export const MEAL_SOURCES: MealSource[] = ['ALL', 'OWN', 'FAVORITES', 'OWN_AND_FAVORITES'];

/** Key of the last chosen meal source in `localStorage`. */
const STORAGE_KEY = 'foodplanner_meal_source';

/**
 * Reads the meal source last chosen by the user.
 *
 * @returns the stored source, or `ALL` when there is none
 */
export function loadPreferredMealSource(): MealSource {
    const stored = localStorage.getItem(STORAGE_KEY);
    return MEAL_SOURCES.includes(stored as MealSource) ? (stored as MealSource) : 'ALL';
}

/**
 * Stores the meal source chosen by the user.
 *
 * @param source - the chosen source
 */
export function savePreferredMealSource(source: MealSource): void {
    localStorage.setItem(STORAGE_KEY, source);
}

/**
 * Counts the meals available in each source. The rules are the same as in the plan generator on the backend.
 *
 * @param meals - the meals visible to the user
 * @param currentUserId - the id of the logged-in user
 * @returns the number of meals in each source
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

/** Translation keys of the known error messages, which the backend returns in English. */
const ERROR_KEYS: Record<string, string> = {
    'No meals found for the selected meal source.': 'calendar.backend.noMealsForSource',
    'No available meals found to generate a plan.': 'calendar.backend.noMealsAvailable',
    'No available meals found to recommend.': 'calendar.backend.noMealsAvailable',
    'No eligible meals remain after applying user exclusions.': 'calendar.backend.allExcluded',
    'dateFrom cannot be after dateTo.': 'calendar.generate.invalidRange',
};

/**
 * Translates an error message of the plan generator to the interface language.
 *
 * @param message - the message from the backend
 * @param t - the translation function
 * @returns the translated message, or the original one when it is not known
 */
export function translateBackendMessage(message: string, t: TFunction): string {
    const key = ERROR_KEYS[message.trim()];
    if (key) return t(key);

    const rangeMatch = message.match(/^Plan generation range cannot exceed (\d+) days\.$/);
    if (rangeMatch) return t('calendar.backend.rangeTooLong', { days: rangeMatch[1] });

    return message;
}

/**
 * Translates a warning of the plan generator to the interface language.
 *
 * @param warning - the warning from the backend
 * @param t - the translation function
 * @returns the translated warning, or the original one when it is not known
 */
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