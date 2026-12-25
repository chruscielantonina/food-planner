import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import {
    applyTheme,
    getInitialTheme,
    getStoredTheme,
    onSystemThemeChange,
    saveTheme,
    type Theme,
} from '../utils/theme';
import { MoonIcon, SunIcon } from './Icons';

/**
 * Button that switches between the light and the dark theme. Until the user picks a theme with it, the
 * application follows the theme of the operating system. The choice is remembered in the browser.
 */
export default function ThemeToggle() {
    const { t } = useTranslation();
    const [theme, setTheme] = useState<Theme>(getInitialTheme);

    /** Applies the theme to the page after every change. */
    useEffect(() => {
        applyTheme(theme);
    }, [theme]);

    /** Follows the system theme until the user picks one with the button. */
    useEffect(() => {
        if (getStoredTheme()) return;
        return onSystemThemeChange((systemTheme) => {
            if (!getStoredTheme()) {
                setTheme(systemTheme);
            }
        });
    }, []);

    /** Switches to the other theme and saves the choice. */
    const handleToggle = () => {
        const next: Theme = theme === 'dark' ? 'light' : 'dark';
        saveTheme(next);
        setTheme(next);
    };

    /** Description of the button: the theme it switches to. */
    const label = theme === 'dark' ? t('nav.themeLight') : t('nav.themeDark');

    return (
        <button
            type="button"
            onClick={handleToggle}
            aria-label={label}
            title={label}
            className="h-7 w-8 flex items-center justify-center rounded bg-emerald-700 hover:bg-emerald-800 transition cursor-pointer"
        >
            {theme === 'dark' ? <SunIcon className="w-4 h-4" /> : <MoonIcon className="w-4 h-4" />}
        </button>
    );
}
