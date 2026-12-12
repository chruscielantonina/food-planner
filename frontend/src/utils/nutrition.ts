/**
 * Returns true when the consumed amount exceeds the target.
 * Values are compared after rounding, so "80/80 g" is never shown as exceeded.
 */
export function isOverTarget(value: number, target: number): boolean {
    if (!target || target <= 0) return false;
    return Math.round(value) > Math.round(target);
}

/**
 * Bar width in percent, capped at 100.
 */
export function progressPercent(value: number, target: number): number {
    if (!target || target <= 0) return 0;
    return Math.min(100, Math.round((value / target) * 100));
}
