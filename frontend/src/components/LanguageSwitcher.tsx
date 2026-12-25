import { useTranslation } from 'react-i18next';

/** Languages available in the application. */
const languages = ['pl', 'en'] as const;

/**
 * Pair of buttons that switches the interface between Polish and English. The current language is highlighted.
 */
export default function LanguageSwitcher() {
    const { i18n } = useTranslation();

    return (
        <div className="flex gap-1">
            {languages.map((lng) => (
                <button
                    key={lng}
                    type="button"
                    onClick={() => i18n.changeLanguage(lng)}
                    aria-pressed={i18n.resolvedLanguage === lng}
                    className={`px-2 py-1 rounded text-sm font-semibold transition ${
                        i18n.resolvedLanguage === lng
                            ? 'bg-white text-emerald-700 dark:bg-emerald-500 dark:text-white'
                            : 'bg-emerald-700 hover:bg-emerald-800'
                    }`}
                >
                    {lng.toUpperCase()}
                </button>
            ))}
        </div>
    );
}