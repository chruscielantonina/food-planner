/**
 * Values of the form fields with the Polish and English name. Only one name is required; when just the English
 * one is given, it is also saved as the main name. Two equal names therefore mean that only one was given.
 */
export interface NameFieldValues {
    /** Polish name, which is the main one. */
    pl: string;
    /** English name. */
    en: string;
}

/**
 * Prepares the name fields for editing. When both stored names are equal, only the field of the current
 * interface language is filled, so the other one is shown as missing.
 *
 * @param name - the main name
 * @param nameEn - the English name
 * @param isEn - true when the interface is in English
 * @returns the values of both fields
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
 * Prepares the names for a request. The English name is used as the main one when the Polish name is empty.
 *
 * @param values - the values of the name fields
 * @returns the names to send, or null when both fields are empty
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