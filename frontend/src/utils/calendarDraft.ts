import type { GeneratedDayPlanResponse } from '../types/calendar';
import type { GenerationOptionsSnapshot } from '../components/GeneratePlanModal';

/** Key of the unsaved plan preview in `sessionStorage`. */
export const CALENDAR_DRAFT_KEY = 'calendar_draft';

/**
 * Unsaved plan preview from the calendar. It is kept for the browser tab, so it is not lost when the user
 * leaves the calendar page.
 */
export interface StoredCalendarDraft {
    /** Generated days that wait for approval, by date. */
    draftDays: Record<string, GeneratedDayPlanResponse>;
    /** Warnings returned by the plan generator. */
    draftWarnings: string[];
    /** Options used to generate the plan, needed to generate a single day again. */
    lastGenOptions: GenerationOptionsSnapshot | null;
    /** Ids of the meals already shown for each day, skipped when the day is generated again. */
    rerollSeen: Record<string, string[]>;
}

/**
 * Reads the stored plan preview.
 *
 * @returns the preview, or null when there is none or it cannot be read
 */
export function loadCalendarDraft(): StoredCalendarDraft | null {
    try {
        const raw = sessionStorage.getItem(CALENDAR_DRAFT_KEY);
        if (!raw) return null;
        const parsed = JSON.parse(raw) as Partial<StoredCalendarDraft>;
        if (!parsed.draftDays || Object.keys(parsed.draftDays).length === 0) return null;
        return {
            draftDays: parsed.draftDays,
            draftWarnings: parsed.draftWarnings ?? [],
            lastGenOptions: parsed.lastGenOptions ?? null,
            rerollSeen: parsed.rerollSeen ?? {},
        };
    } catch {
        return null;
    }
}

/**
 * Stores the plan preview, or removes it when no days wait for approval.
 *
 * @param draft - the preview to store
 */
export function saveCalendarDraft(draft: StoredCalendarDraft): void {
    try {
        if (Object.keys(draft.draftDays).length === 0) {
            sessionStorage.removeItem(CALENDAR_DRAFT_KEY);
        } else {
            sessionStorage.setItem(CALENDAR_DRAFT_KEY, JSON.stringify(draft));
        }
    } catch {
        /** Storage full or disabled: the preview just stays in memory. */
    }
}

/** Removes the stored plan preview. */
export function clearCalendarDraft(): void {
    sessionStorage.removeItem(CALENDAR_DRAFT_KEY);
}