import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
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
    const [targets, setTargets] = useState<NutritionTargetsResponse | null>(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');

    useEffect(() => {
        const fetchTargets = async () => {
            try {
                const response = await axiosClient.get<NutritionTargetsResponse>('/profile/me');
                setTargets(response.data);
            } catch (err: any) {
                if (err.response && err.response.status !== 404) {
                    setError('Nie udało się pobrać celów żywieniowych.');
                }
            } finally {
                setLoading(false);
            }
        };

        fetchTargets();
    }, []);

    const formatUpdatedAt = (isoString?: string) => {
        if (!isoString) return null;
        const date = new Date(isoString);
        if (Number.isNaN(date.getTime())) return null;
        return new Intl.DateTimeFormat('pl-PL', {
            day: 'numeric',
            month: 'long',
            year: 'numeric',
        }).format(date);
    };

    const calcMacroPercent = (grams: number, kcalPerGram: number, totalCalories: number) => {
        if (!totalCalories || totalCalories <= 0) return 0;
        return Math.round(((grams * kcalPerGram) / totalCalories) * 100);
    };

    const vitamins = targets
        ? [
            { label: 'Witamina A', value: `${targets.targetVitaminAMcg} µg` },
            { label: 'Witamina C', value: `${targets.targetVitaminCMg} mg` },
            { label: 'Witamina D', value: `${targets.targetVitaminDMcg} µg` },
            { label: 'Witamina E', value: `${targets.targetVitaminEMg} mg` },
            { label: 'Witamina B12', value: `${targets.targetVitaminB12Mcg} µg` },
        ]
        : [];

    return (
        <div className="max-w-2xl mx-auto mt-10 pb-12 flex flex-col gap-5">
            <Link
                to="/profile"
                className="inline-flex items-center gap-1.5 text-sm font-medium text-emerald-700 hover:text-emerald-900 w-fit"
            >
                ← Wróć do Mojego Profilu
            </Link>

            <div className="flex flex-wrap items-baseline justify-between gap-2">
                <h1 className="text-3xl font-bold text-gray-800">Cele żywieniowe</h1>
                {targets?.updatedAt && formatUpdatedAt(targets.updatedAt) && (
                    <span className="text-xs text-gray-400">
            Aktualizacja: {formatUpdatedAt(targets.updatedAt)}
          </span>
                )}
            </div>

            {loading && (
                <div className="bg-white border border-gray-200 rounded-2xl p-6 text-sm text-gray-500">
                    Ładowanie wyliczonego zapotrzebowania...
                </div>
            )}

            {error && (
                <div className="bg-red-50 border border-red-200 text-red-700 text-sm font-medium px-4 py-3 rounded-xl">
                    {error}
                </div>
            )}

            {!loading && !error && !targets && (
                <div className="bg-white border border-gray-200 rounded-2xl p-6 shadow-sm flex flex-col items-start gap-3">
                    <h2 className="text-lg font-semibold text-gray-800">
                        Brak wyliczonego zapotrzebowania
                    </h2>
                    <p className="text-sm text-gray-500">
                        Uzupełnij swoje parametry w profilu dietetycznym, aby obliczyć dzienne cele kaloryczne i makroskładniki.
                    </p>
                    <Link
                        to="/profile/diet"
                        className="mt-1 bg-emerald-600 text-white text-sm font-bold px-4 py-2.5 rounded-xl hover:bg-emerald-700 transition"
                    >
                        Przejdź do profilu dietetycznego
                    </Link>
                </div>
            )}

            {!loading && targets && (
                <>
                    <div className="bg-emerald-50 border border-emerald-200 rounded-2xl p-6 flex flex-col gap-5">
                        <div className="flex items-baseline justify-between flex-wrap gap-2">
              <span className="text-sm font-bold text-emerald-800 uppercase tracking-wide">
                Dzienne zapotrzebowanie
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
                                <span className="block text-xs text-gray-500 font-semibold">Białko</span>
                                <span className="block text-xl font-bold text-gray-800 mt-1">
                  {targets.targetProteinG} g
                </span>
                                <span className="block text-xs text-blue-600 font-medium mt-0.5">
                  {calcMacroPercent(targets.targetProteinG, 4, targets.targetCalories)}% energii
                </span>
                            </div>

                            <div className="bg-white rounded-xl p-4 border border-emerald-100">
                                <span className="block text-xs text-gray-500 font-semibold">Tłuszcze</span>
                                <span className="block text-xl font-bold text-gray-800 mt-1">
                  {targets.targetFatsG} g
                </span>
                                <span className="block text-xs text-amber-600 font-medium mt-0.5">
                  {calcMacroPercent(targets.targetFatsG, 9, targets.targetCalories)}% energii
                </span>
                            </div>

                            <div className="bg-white rounded-xl p-4 border border-emerald-100">
                                <span className="block text-xs text-gray-500 font-semibold">Węglowodany</span>
                                <span className="block text-xl font-bold text-gray-800 mt-1">
                  {targets.targetCarbsG} g
                </span>
                                <span className="block text-xs text-emerald-600 font-medium mt-0.5">
                  {calcMacroPercent(targets.targetCarbsG, 4, targets.targetCalories)}% energii
                </span>
                            </div>
                        </div>
                    </div>

                    <div className="flex flex-col gap-2">
                        <h2 className="text-sm font-bold text-gray-500 uppercase tracking-wide px-1">
                            Dzienne cele witaminowe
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
                                        key={vit.label}
                                        className={`bg-white border border-gray-200 ${roundingClass} px-5 py-3.5 flex items-center justify-between`}
                                    >
                                        <span className="text-sm font-semibold text-gray-800">{vit.label}</span>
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
                            Edytuj parametry profilu dietetycznego →
                        </Link>
                    </div>
                </>
            )}
        </div>
    );
}