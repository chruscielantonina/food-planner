import { useTranslation } from 'react-i18next';
import type { NameFieldValues } from '../utils/bilingualName';

/** Properties of the bilingual name fields. */
interface BilingualNameFieldsProps {
    /** Current Polish and English name. */
    values: NameFieldValues;
    /** Called with both names after either of them changes. */
    onChange: (values: NameFieldValues) => void;
    /** Translation key of the placeholder; it is shown in the language of each field. */
    placeholderKey?: string;
    /** Maximum length of each name. */
    maxLength?: number;
    /** CSS classes of the text fields. */
    inputClassName: string;
    /** CSS classes of the labels. */
    labelClassName: string;
}

/**
 * Two text fields for the Polish and the English name. The field in the interface language comes first. One of
 * the two names is enough, because the backend uses it in place of the missing one.
 */
export default function BilingualNameFields({
                                                values,
                                                onChange,
                                                placeholderKey,
                                                maxLength,
                                                inputClassName,
                                                labelClassName,
                                            }: BilingualNameFieldsProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');
    /** Order of the fields, with the interface language first. */
    const order: Array<keyof NameFieldValues> = isEn ? ['en', 'pl'] : ['pl', 'en'];

    return (
        <div className="flex flex-col gap-3">
            {order.map((lang) => {
                return (
                    <div key={lang} className="flex flex-col gap-1">
                        <label className={labelClassName}>
                            {t(lang === 'pl' ? 'nameFields.pl' : 'nameFields.en')}
                        </label>

                        <input
                            type="text"
                            value={values[lang]}
                            onChange={(e) => onChange({ ...values, [lang]: e.target.value })}
                            placeholder={placeholderKey ? t(placeholderKey, { lng: lang }) : undefined}
                            maxLength={maxLength}
                            className={inputClassName}
                        />
                    </div>
                );
            })}
        </div>
    );
}
