export type Theme = 'light' | 'dark';

// Same key is read by the inline script in index.html, which applies the theme before the first paint
const STORAGE_KEY = 'theme';

const darkQuery = '(prefers-color-scheme: dark)';

/** Returns the theme chosen by the user, or null when the user has not chosen one yet. */
export function getStoredTheme(): Theme | null {
    const value = localStorage.getItem(STORAGE_KEY);
    return value === 'light' || value === 'dark' ? value : null;
}

/** Returns the theme set in the operating system or browser. */
export function getSystemTheme(): Theme {
    return window.matchMedia(darkQuery).matches ? 'dark' : 'light';
}

/** Returns the theme to show: the user's choice, otherwise the system preference. */
export function getInitialTheme(): Theme {
    return getStoredTheme() ?? getSystemTheme();
}

/** Switches the page to the given theme. */
export function applyTheme(theme: Theme): void {
    document.documentElement.classList.toggle('dark', theme === 'dark');
}

/** Remembers the user's choice, so it wins over the system preference on the next visit. */
export function saveTheme(theme: Theme): void {
    localStorage.setItem(STORAGE_KEY, theme);
}

/**
 * Calls the listener when the system theme changes.
 * Returns a function that stops listening.
 */
export function onSystemThemeChange(listener: (theme: Theme) => void): () => void {
    const media = window.matchMedia(darkQuery);
    const handleChange = (event: MediaQueryListEvent) => listener(event.matches ? 'dark' : 'light');
    media.addEventListener('change', handleChange);
    return () => media.removeEventListener('change', handleChange);
}
