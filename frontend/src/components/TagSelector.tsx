import { useState, useEffect } from 'react';
import axiosClient from '../api/axiosClient';

export interface Tag {
    id: string;
    name: string;
}

interface TagSelectorProps {
    selectedTagIds: string[];
    onChange: (tagIds: string[]) => void;
    label?: string;
    variant?: 'default' | 'danger';
}

export default function TagSelector({
                                        selectedTagIds,
                                        onChange,
                                        label = 'Wybierz tagi',
                                        variant = 'default',
                                    }: TagSelectorProps) {
    const [tags, setTags] = useState<Tag[]>([]);
    const [search, setSearch] = useState('');
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');

    useEffect(() => {
        const fetchTags = async () => {
            try {
                const response = await axiosClient.get<Tag[]>('/tags');
                setTags(response.data);
            } catch {
                setError('Nie udało się pobrać listy tagów.');
            } finally {
                setLoading(false);
            }
        };
        fetchTags();
    }, []);

    const toggleTag = (id: string) => {
        if (selectedTagIds.includes(id)) {
            onChange(selectedTagIds.filter((tagId) => tagId !== id));
        } else {
            onChange([...selectedTagIds, id]);
        }
    };

    const filteredTags = tags.filter((tag) =>
        tag.name.toLowerCase().includes(search.toLowerCase())
    );

    const selectedClasses =
        variant === 'danger'
            ? 'bg-red-600 text-white border-red-600'
            : 'bg-emerald-600 text-white border-emerald-600';

    const unselectedClasses =
        'bg-white text-gray-700 border-gray-300 hover:border-emerald-500';

    return (
        <div className="flex flex-col gap-2">
            <span className="block text-gray-700 text-sm font-bold">{label}</span>

            <input
                type="text"
                placeholder="Szukaj tagu..."
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="w-full border border-gray-300 p-2 rounded text-sm focus:outline-none focus:border-emerald-500"
            />

            {loading && <p className="text-sm text-gray-500">Ładowanie tagów...</p>}
            {error && <p className="text-sm text-red-500">{error}</p>}

            {!loading && !error && (
                <div className="flex flex-wrap gap-2 mt-1">
                    {filteredTags.length === 0 ? (
                        <p className="text-sm text-gray-400">Brak pasujących tagów.</p>
                    ) : (
                        filteredTags.map((tag) => {
                            const isSelected = selectedTagIds.includes(tag.id);
                            return (
                                <button
                                    key={tag.id}
                                    type="button"
                                    onClick={() => toggleTag(tag.id)}
                                    className={`px-3 py-1 rounded-full text-sm border transition ${
                                        isSelected ? selectedClasses : unselectedClasses
                                    }`}
                                >
                                    {tag.name}
                                </button>
                            );
                        })
                    )}
                </div>
            )}
        </div>
    );
}