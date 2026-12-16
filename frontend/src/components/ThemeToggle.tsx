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

export default function ThemeToggle() {
    const { t } = useTranslation();
    const [theme, setTheme] = useState<Theme>(getInitialTheme);

    useEffect(() => {
        applyTheme(theme);
    }, [theme]);

    // Follow the system theme until the user picks one with the button
    useEffect(() => {
        if (getStoredTheme()) return;
        return onSystemThemeChange((systemTheme) => {
            if (!getStoredTheme()) {
                setTheme(systemTheme);
            }
        });
    }, []);

    const handleToggle = () => {
        const next: Theme = theme === 'dark' ? 'light' : 'dark';
        saveTheme(next);
        setTheme(next);
    };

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
