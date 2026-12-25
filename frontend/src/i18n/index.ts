import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import LanguageDetector from 'i18next-browser-languagedetector';
import pl from './pl.json';
import en from './en.json';

/**
 * Configuration of the translations. The language is detected from the browser or from the earlier choice of the
 * user, and Polish is used when the detected one is not supported. Regional variants such as `en-US` use the
 * translations of their main language.
 */
i18n
    .use(LanguageDetector)
    .use(initReactI18next)
    .init({
        resources: {
            pl: { translation: pl },
            en: { translation: en },
        },
        fallbackLng: 'pl',
        supportedLngs: ['pl', 'en'],
        nonExplicitSupportedLngs: true,
        interpolation: { escapeValue: false },
    });

/** Keeps the `lang` attribute of the page in line with the chosen language, e.g. for screen readers. */
i18n.on('languageChanged', (lng) => {
    document.documentElement.lang = lng.split('-')[0];
});

export default i18n;