import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ClockIcon } from './Icons';

/** Properties of the optional time field. */
interface OptionalTimeFieldProps {
    /** Time in the `HH:mm` format, or empty text when not set. */
    value: string;
    /** Called with the new time, or with empty text when it is removed. */
    onChange: (value: string) => void;
}

/**
 * Optional time for a calendar entry. Shows a small "add time" button while empty,
 * so it is clear that the time is not required; once set it can be changed or removed.
 */
export default function OptionalTimeField({ value, onChange }: OptionalTimeFieldProps) {
    const { t } = useTranslation();
    /** True after the user chooses to add a time. */
    const [editing, setEditing] = useState(false);
    /** True when the time field is shown instead of the button. */
    const showInput = editing || value !== '';

    return (
        <div className="flex flex-wrap items-center gap-x-3 gap-y-1.5">
            <span className="text-xs font-bold text-gray-600">
                {t('calendar.slot.timeOptional')}
            </span>

            {showInput ? (
                <div className="flex items-center gap-1.5">
                    <input
                        type="time"
                        value={value}
                        autoFocus={editing && value === ''}
                        onChange={(e) => onChange(e.target.value)}
                        className="border border-gray-300 bg-white px-2 py-1 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                    />
                    <button
                        type="button"
                        onClick={() => {
                            onChange('');
                            setEditing(false);
                        }}
                        title={t('calendar.slot.clearTime')}
                        aria-label={t('calendar.slot.clearTime')}
                        className="px-2 py-1 rounded text-gray-400 hover:text-red-600 hover:bg-red-50 transition cursor-pointer"
                    >
                        ×
                    </button>
                </div>
            ) : (
                <button
                    type="button"
                    onClick={() => setEditing(true)}
                    className="px-2.5 py-1 rounded-lg border border-dashed border-gray-300 text-xs font-semibold text-gray-500 hover:border-emerald-500 hover:text-emerald-700 transition cursor-pointer inline-flex items-center gap-1.5"
                >
                    <ClockIcon className="w-3.5 h-3.5" />
                    {t('calendar.slot.addTime')}
                </button>
            )}

            <span className="basis-full text-[11px] text-gray-400">
                {t('calendar.slot.timeHint')}
            </span>
        </div>
    );
}
