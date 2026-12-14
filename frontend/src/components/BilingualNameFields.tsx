import { useTranslation } from 'react-i18next';
import type { NameFieldValues } from '../utils/bilingualName';

interface BilingualNameFieldsProps {
    values: NameFieldValues;
    onChange: (values: NameFieldValues) => void;
    /** Translation key of the placeholder; it is shown in the language of each field. */
    placeholderKey?: string;
    maxLength?: number;
    inputClassName: string;
    labelClassName: string;
}

/**
 * Polish and English name inputs. The field in the interface language comes first and is
 * marked as required; the other one is optional (the backend falls back to the given name).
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
    const order: Array<keyof NameFieldValues> = isEn ? ['en', 'pl'] : ['pl', 'en'];

    return (
        <div className="flex flex-col gap-3">
            {order.map((lang, index) => {
                const primary = index === 0;
                return (
                    <div key={lang} className="flex flex-col gap-1">
                        <label className={labelClassName}>
                            {t(lang === 'pl' ? 'nameFields.pl' : 'nameFields.en')}{' '}
                            {primary ? '*' : t('nameFields.optional')}
                        </label>
                        <input
                            type="text"
                            value={values[lang]}
                            onChange={(e) => onChange({ ...values, [lang]: e.target.value })}
                            placeholder={placeholderKey ? t(placeholderKey, { lng: lang }) : undefined}
                            maxLength={maxLength}
                            className={inputClassName}
                        />
                        {!primary && (
                            <span className="text-xs text-gray-400">
                                {t(isEn ? 'nameFields.plHint' : 'nameFields.enHint')}
                            </span>
                        )}
                    </div>
                );
            })}
        </div>
    );
}
