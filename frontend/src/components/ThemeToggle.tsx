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
            className="px-2 py-1 rounded text-sm bg-emerald-700 hover:bg-emerald-800 transition cursor-pointer"
        >
            <span aria-hidden="true">{theme === 'dark' ? '☀️' : '🌙'}</span>
        </button>
    );
}
