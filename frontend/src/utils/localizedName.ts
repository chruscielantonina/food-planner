/**
 * Chooses the name in the interface language. The main name is used when there is no English one.
 *
 * @param name - the main name
 * @param nameEn - the English name
 * @param isEn - true when the interface is in English
 * @returns the name to display
 */
export function localizedName(
    name: string,
    nameEn: string | null | undefined,
    isEn: boolean
): string {
    return isEn && nameEn && nameEn.trim() ? nameEn : name;
}