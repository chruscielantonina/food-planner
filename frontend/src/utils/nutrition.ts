/**
 * Checks if an amount is over the target. Both values are rounded first, so equal displayed values are never
 * marked as exceeded.
 *
 * @param value - the consumed amount
 * @param target - the target amount
 * @returns true when the target is exceeded, and false when there is no target
 */
export function isOverTarget(value: number, target: number): boolean {
    if (!target || target <= 0) return false;
    return Math.round(value) > Math.round(target);
}

/**
 * Calculates the width of a progress bar.
 *
 * @param value - the consumed amount
 * @param target - the target amount
 * @returns the percentage of the target, not more than 100
 */
export function progressPercent(value: number, target: number): number {
    if (!target || target <= 0) return 0;
    return Math.min(100, Math.round((value / target) * 100));
}