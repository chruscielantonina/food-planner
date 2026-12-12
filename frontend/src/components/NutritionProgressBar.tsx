import { isOverTarget, progressPercent } from '../utils/nutrition';

interface NutritionProgressBarProps {
    label: string;
    value: number;
    target: number;
    unit: string;
    /** Tailwind background class used while the value is within the target */
    barClassName: string;
}

/**
 * Progress bar for calories and macronutrients. Every value is treated the same way:
 * once the target is exceeded, the numbers and the bar turn red.
 */
export default function NutritionProgressBar({
                                                 label,
                                                 value,
                                                 target,
                                                 unit,
                                                 barClassName,
                                             }: NutritionProgressBarProps) {
    const over = isOverTarget(value, target);
    const separator = unit === 'kcal' ? ' ' : '';

    return (
        <div>
            <div className="flex justify-between gap-2 text-xs text-gray-600 mb-1.5">
                <span className="font-semibold text-gray-800">{label}</span>
                <span className={over ? 'text-red-600 font-semibold' : ''}>
                    {Math.round(value)}/{Math.round(target)}
                    {separator}
                    {unit}
                </span>
            </div>
            <div className="w-full h-1.5 bg-gray-200 rounded-full overflow-hidden">
                <div
                    className={`h-full transition-all ${over ? 'bg-red-500' : barClassName}`}
                    style={{ width: `${progressPercent(value, target)}%` }}
                />
            </div>
        </div>
    );
}