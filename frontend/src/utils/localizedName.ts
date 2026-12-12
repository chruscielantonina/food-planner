/**
 * Returns the English name when the UI is in English and a translation exists,
 * otherwise falls back to the default (Polish) name.
 */
export function localizedName(
    name: string,
    nameEn: string | null | undefined,
    isEn: boolean
): string {
    return isEn && nameEn && nameEn.trim() ? nameEn : name;
}
