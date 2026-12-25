import type { SVGProps } from 'react';

/** Properties of an icon: any attributes of the `svg` element. */
type IconProps = SVGProps<SVGSVGElement>;

/**
 * Base of all icons: a small outline drawing in the current text color. The shapes are based on the Lucide icon
 * set (ISC license).
 */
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

/** Dice: random meal recommendation. */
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

/** Cooking pot: batch cooking. */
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

/** Clock: optional meal time. */
export function ClockIcon(props: IconProps) {
    return (
        <Icon {...props}>
            <circle cx="12" cy="12" r="9" />
            <path d="M12 7v5l3 2" />
        </Icon>
    );
}

/** Sun: switch to the light theme. */
export function SunIcon(props: IconProps) {
    return (
        <Icon {...props}>
            <circle cx="12" cy="12" r="4" />
            <path d="M12 2v2" />
            <path d="M12 20v2" />
            <path d="m4.93 4.93 1.41 1.41" />
            <path d="m17.66 17.66 1.41 1.41" />
            <path d="M2 12h2" />
            <path d="M20 12h2" />
            <path d="m6.34 17.66-1.41 1.41" />
            <path d="m19.07 4.93-1.41 1.41" />
        </Icon>
    );
}

/** Moon: switch to the dark theme. */
export function MoonIcon(props: IconProps) {
    return (
        <Icon {...props}>
            <path d="M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z" />
        </Icon>
    );
}

/** Three lines: open the navigation menu on small screens. */
export function MenuIcon(props: IconProps) {
    return (
        <Icon {...props}>
            <path d="M4 6h16" />
            <path d="M4 12h16" />
            <path d="M4 18h16" />
        </Icon>
    );
}

/** Cross: close the navigation menu on small screens. */
export function CloseIcon(props: IconProps) {
    return (
        <Icon {...props}>
            <path d="M18 6 6 18" />
            <path d="m6 6 12 12" />
        </Icon>
    );
}
