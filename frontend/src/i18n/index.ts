import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import LanguageDetector from 'i18next-browser-languagedetector';
import pl from './pl.json';
import en from './en.json';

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

i18n.on('languageChanged', (lng) => {
    document.documentElement.lang = lng.split('-')[0];
});

export default i18n;