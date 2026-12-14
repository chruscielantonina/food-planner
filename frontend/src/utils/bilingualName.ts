/**
 * Helpers for entities that have a main (Polish) name and an optional English name.
 *
 * A user of the English interface may give only the English name. The backend then stores it
 * as the main name as well, so `name === nameEn` means "only one name was given".
 */

export interface NameFieldValues {
    pl: string;
    en: string;
}

/**
 * Prepares the form fields when editing an entity. If both stored names are equal, only the
 * field of the current interface language is filled, so the other one shows as "not translated".
 */
export function initialNameFields(
    name: string | null | undefined,
    nameEn: string | null | undefined,
    isEn: boolean
): NameFieldValues {
    const pl = name ?? '';
    const en = nameEn ?? '';
    if (pl.trim() && en.trim() && pl.trim() === en.trim()) {
        return isEn ? { pl: '', en } : { pl, en: '' };
    }
    return { pl, en };
}

/**
 * Builds the request names: the Polish name falls back to the English one.
 * Returns null when neither name was given.
 */
export function toNamePayload(
    values: NameFieldValues
): { name: string; nameEn: string | null } | null {
    const pl = values.pl.trim();
    const en = values.en.trim();
    if (!pl && !en) {
        return null;
    }
    return { name: pl || en, nameEn: en || null };
}