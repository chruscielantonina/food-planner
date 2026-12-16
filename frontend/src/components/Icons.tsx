import type { SVGProps } from 'react';

/*
 * Small outline icons used instead of emoji. They take the current text color.
 * Shapes are based on the Lucide icon set (ISC license).
 */

type IconProps = SVGProps<SVGSVGElement>;

function Icon({ children, className = 'w-4 h-4', ...props }: IconProps) {
    return (
        <svg
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth={1.8}
            strokeLinecap="round"
            strokeLinejoin="round"
            aria-hidden="true"
            className={className}
            {...props}
        >
            {children}
        </svg>
    );
}

/** Dice: random meal recommendation */
export function DiceIcon(props: IconProps) {
    return (
        <Icon {...props}>
            <rect x="3" y="3" width="18" height="18" rx="3" />
            <circle cx="8" cy="8" r="0.6" fill="currentColor" />
            <circle cx="16" cy="8" r="0.6" fill="currentColor" />
            <circle cx="12" cy="12" r="0.6" fill="currentColor" />
            <circle cx="8" cy="16" r="0.6" fill="currentColor" />
            <circle cx="16" cy="16" r="0.6" fill="currentColor" />
        </Icon>
    );
}

/** Cooking pot: batch cooking (meal prep) */
export function PotIcon(props: IconProps) {
    return (
        <Icon {...props}>
            <path d="M2 12h20" />
            <path d="M20 12v8a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-8" />
            <path d="m4 8 16-4" />
            <path d="m8.86 6.78-.45-1.81a2 2 0 0 1 1.45-2.43l1.94-.48a2 2 0 0 1 2.43 1.46l.45 1.8" />
        </Icon>
    );
}

/** Sparkles: automatic plan generation */
export function SparklesIcon(props: IconProps) {
    return (
        <Icon {...props}>
            <path d="M9.94 15.5A2 2 0 0 0 8.5 14.06l-6.14-1.58a.5.5 0 0 1 0-.96L8.5 9.94A2 2 0 0 0 9.94 8.5l1.58-6.14a.5.5 0 0 1 .96 0l1.58 6.14a2 2 0 0 0 1.44 1.44l6.14 1.58a.5.5 0 0 1 0 .96l-6.14 1.58a2 2 0 0 0-1.44 1.44l-1.58 6.14a.5.5 0 0 1-.96 0z" />
            <path d="M20 3v4" />
            <path d="M22 5h-4" />
        </Icon>
    );
}

/** Clock: optional meal time */
export function ClockIcon(props: IconProps) {
    return (
        <Icon {...props}>
            <circle cx="12" cy="12" r="9" />
            <path d="M12 7v5l3 2" />
        </Icon>
    );
}
