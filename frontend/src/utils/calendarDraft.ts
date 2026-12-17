import type { GeneratedDayPlanResponse } from '../types/calendar';
import type { GenerationOptionsSnapshot } from '../components/GeneratePlanModal';

/** sessionStorage key of the unsaved plan preview shown in the Calendar. */
export const CALENDAR_DRAFT_KEY = 'calendar_draft';

/** Unsaved plan preview kept for the browser tab, so it survives leaving the Calendar page. */
export interface StoredCalendarDraft {
    draftDays: Record<string, GeneratedDayPlanResponse>;
    draftWarnings: string[];
    lastGenOptions: GenerationOptionsSnapshot | null;
    rerollSeen: Record<string, string[]>;
}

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

/** Stores the preview, or removes it once every day was approved or rejected. */
export function saveCalendarDraft(draft: StoredCalendarDraft): void {
    try {
        if (Object.keys(draft.draftDays).length === 0) {
            sessionStorage.removeItem(CALENDAR_DRAFT_KEY);
        } else {
            sessionStorage.setItem(CALENDAR_DRAFT_KEY, JSON.stringify(draft));
        }
    } catch {
        // storage full or disabled: the preview just stays in memory
    }
}

export function clearCalendarDraft(): void {
    sessionStorage.removeItem(CALENDAR_DRAFT_KEY);
}