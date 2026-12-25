/** Color theme of the application. */
export type Theme = 'light' | 'dark';

/**
 * Key of the chosen theme in `localStorage`. The script in `index.html` reads the same key to set the theme
 * before the page is shown.
 */
const STORAGE_KEY = 'theme';

/** Media query that checks if the system uses the dark theme. */
const darkQuery = '(prefers-color-scheme: dark)';

/**
 * Reads the theme chosen by the user.
 *
 * @returns the theme, or null when the user has not chosen one
 */
export function getStoredTheme(): Theme | null {
    const value = localStorage.getItem(STORAGE_KEY);
    return value === 'light' || value === 'dark' ? value : null;
}

/**
 * Reads the theme set in the operating system or browser.
 *
 * @returns the system theme
 */
export function getSystemTheme(): Theme {
    return window.matchMedia(darkQuery).matches ? 'dark' : 'light';
}

/**
 * Chooses the theme to show at the start. The user's choice is more important than the system theme.
 *
 * @returns the theme to show
 */
export function getInitialTheme(): Theme {
    return getStoredTheme() ?? getSystemTheme();
}

/**
 * Switches the page to the given theme.
 *
 * @param theme - the theme to show
 */
export function applyTheme(theme: Theme): void {
    document.documentElement.classList.toggle('dark', theme === 'dark');
}

/**
 * Stores the theme chosen by the user, so it is used on the next visit.
 *
 * @param theme - the chosen theme
 */
export function saveTheme(theme: Theme): void {
    localStorage.setItem(STORAGE_KEY, theme);
}

/**
 * Watches for changes of the system theme.
 *
 * @param listener - the function called with the new theme
 * @returns a function that stops watching
 */
export function onSystemThemeChange(listener: (theme: Theme) => void): () => void {
    const media = window.matchMedia(darkQuery);
    const handleChange = (event: MediaQueryListEvent) => listener(event.matches ? 'dark' : 'light');
    media.addEventListener('change', handleChange);
    return () => media.removeEventListener('change', handleChange);
}