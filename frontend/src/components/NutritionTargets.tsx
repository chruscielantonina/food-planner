import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import axiosClient from '../api/axiosClient';

interface NutritionTargetsResponse {
    targetCalories: number;
    targetProteinG: number;
    targetFatsG: number;
    targetCarbsG: number;
    targetVitaminAMcg: number;
    targetVitaminCMg: number;
    targetVitaminDMcg: number;
    targetVitaminEMg: number;
    targetVitaminB12Mcg: number;
    updatedAt?: string;
}

export default function NutritionTargets() {
    const { t, i18n } = useTranslation();
    const locale = i18n.language.startsWith('pl') ? 'pl-PL' : 'en-US';

    const [targets, setTargets] = useState<NutritionTargetsResponse | null>(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');

    useEffect(() => {
        const fetchTargets = async () => {
            try {
                const response = await axiosClient.get<NutritionTargetsResponse>('/profile/me');
                setTargets(response.data);
            } catch (err) {
                if (axios.isAxiosError(err) && err.response && err.response.status !== 404) {
                    setError(t('targets.loadError'));
                }
            } finally {
                setLoading(false);
            }
        };

        fetchTargets();
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    const formatUpdatedAt = (isoString?: string) => {
        if (!isoString) return null;
        const date = new Date(isoString);
        if (Number.isNaN(date.getTime())) return null;
        return new Intl.DateTimeFormat(locale, {
            day: 'numeric',
            month: 'long',
            year: 'numeric',
        }).format(date);
    };

    const calcMacroPercent = (grams: number, kcalPerGram: number, totalCalories: number) => {
        if (!totalCalories || totalCalories <= 0) return 0;
        return Math.round(((grams * kcalPerGram) / totalCalories) * 100);
    };

    const updatedAtLabel = formatUpdatedAt(targets?.updatedAt);

    const vitamins = targets
        ? [
            { name: 'A', value: `${targets.targetVitaminAMcg} µg` },
            { name: 'C', value: `${targets.targetVitaminCMg} mg` },
            { name: 'D', value: `${targets.targetVitaminDMcg} µg` },
            { name: 'E', value: `${targets.targetVitaminEMg} mg` },
            { name: 'B12', value: `${targets.targetVitaminB12Mcg} µg` },
        ]
        : [];

    return (
        <div className="max-w-2xl mx-auto mt-10 pb-12 flex flex-col gap-5">
            <Link
                to="/profile"
                className="inline-flex items-center gap-1.5 text-sm font-medium text-emerald-700 hover:text-emerald-900 w-fit"
            >
                {t('account.back')}
            </Link>

            <div className="flex flex-wrap items-baseline justify-between gap-2">
                <h1 className="text-3xl font-bold text-gray-800">{t('targets.title')}</h1>
                {updatedAtLabel && (
                    <span className="text-xs text-gray-400">
                        {t('targets.updated', { date: updatedAtLabel })}
                    </span>
                )}
            </div>

            {loading && (
                <div className="bg-white border border-gray-200 rounded-2xl p-6 text-sm text-gray-500">
                    {t('targets.loading')}
                </div>
            )}

            {error && (
                <div className="bg-red-50 border border-red-200 text-red-700 text-sm font-medium px-4 py-3 rounded-xl">
                    {error}
                </div>
            )}

            {!loading && !error && !targets && (
                <div className="bg-white border border-gray-200 rounded-2xl p-6 shadow-sm flex flex-col items-start gap-3">
                    <h2 className="text-lg font-semibold text-gray-800">{t('targets.emptyTitle')}</h2>
                    <p className="text-sm text-gray-500">{t('targets.emptyHint')}</p>
                    <Link
                        to="/profile/diet"
                        className="mt-1 bg-emerald-600 text-white text-sm font-bold px-4 py-2.5 rounded-xl hover:bg-emerald-700 transition"
                    >
                        {t('targets.goToProfile')}
                    </Link>
                </div>
            )}

            {!loading && targets && (
                <>
                    <div className="bg-emerald-50 border border-emerald-200 rounded-2xl p-6 flex flex-col gap-5">
                        <div className="flex items-baseline justify-between flex-wrap gap-2">
                            <span className="text-sm font-bold text-emerald-800 uppercase tracking-wide">
                                {t('targets.dailyRequirement')}
                            </span>
                            <div>
                                <span className="text-4xl font-extrabold text-emerald-700">
                                    {targets.targetCalories}
                                </span>
                                <span className="text-base font-semibold text-emerald-800 ml-1.5">kcal</span>
                            </div>
                        </div>

                        <div className="grid grid-cols-3 gap-3 text-center">
                            <div className="bg-white rounded-xl p-4 border border-emerald-100">
                                <span className="block text-xs text-gray-500 font-semibold">
                                    {t('targets.protein')}
                                </span>
                                <span className="block text-xl font-bold text-gray-800 mt-1">
                                    {Math.round(targets.targetProteinG)} g
                                </span>
                                <span className="block text-xs text-blue-600 font-medium mt-0.5">
                                    {t('targets.energyPercent', {
                                        percent: calcMacroPercent(targets.targetProteinG, 4, targets.targetCalories),
                                    })}
                                </span>
                            </div>

                            <div className="bg-white rounded-xl p-4 border border-emerald-100">
                                <span className="block text-xs text-gray-500 font-semibold">
                                    {t('targets.fat')}
                                </span>
                                <span className="block text-xl font-bold text-gray-800 mt-1">
                                    {Math.round(targets.targetFatsG)} g
                                </span>
                                <span className="block text-xs text-amber-600 font-medium mt-0.5">
                                    {t('targets.energyPercent', {
                                        percent: calcMacroPercent(targets.targetFatsG, 9, targets.targetCalories),
                                    })}
                                </span>
                            </div>

                            <div className="bg-white rounded-xl p-4 border border-emerald-100">
                                <span className="block text-xs text-gray-500 font-semibold">
                                    {t('targets.carbohydrates')}
                                </span>
                                <span className="block text-xl font-bold text-gray-800 mt-1">
                                    {Math.round(targets.targetCarbsG)} g
                                </span>
                                <span className="block text-xs text-emerald-600 font-medium mt-0.5">
                                    {t('targets.energyPercent', {
                                        percent: calcMacroPercent(targets.targetCarbsG, 4, targets.targetCalories),
                                    })}
                                </span>
                            </div>
                        </div>
                    </div>

                    <div className="flex flex-col gap-2">
                        <h2 className="text-sm font-bold text-gray-500 uppercase tracking-wide px-1">
                            {t('targets.vitaminsTitle')}
                        </h2>

                        <div className="flex flex-col gap-1.5">
                            {vitamins.map((vit, index) => {
                                const isFirst = index === 0;
                                const isLast = index === vitamins.length - 1;
                                const roundingClass = isFirst
                                    ? 'rounded-t-2xl rounded-b-md'
                                    : isLast
                                        ? 'rounded-t-md rounded-b-2xl'
                                        : 'rounded-md';

                                return (
                                    <div
                                        key={vit.name}
                                        className={`bg-white border border-gray-200 ${roundingClass} px-5 py-3.5 flex items-center justify-between`}
                                    >
                                        <span className="text-sm font-semibold text-gray-800">
                                            {t('targets.vitamin', { name: vit.name })}
                                        </span>
                                        <span className="text-sm font-bold text-emerald-700">{vit.value}</span>
                                    </div>
                                );
                            })}
                        </div>
                    </div>

                    <div className="pt-1 flex justify-end">
                        <Link
                            to="/profile/diet"
                            className="text-sm font-semibold text-emerald-700 hover:text-emerald-900 transition"
                        >
                            {t('targets.editProfile')}
                        </Link>
                    </div>
                </>
            )}
        </div>
    );
}