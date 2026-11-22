import { useState, useEffect, useContext } from 'react';
import axiosClient from '../api/axiosClient';
import { AuthContext } from '../context/AuthContext';
import type { Tag } from './TagSelector';

export default function Tags() {
    const authContext = useContext(AuthContext);
    const isAdmin =
        authContext?.role === 'ADMIN' || authContext?.role === 'ROLE_ADMIN';

    const [tags, setTags] = useState<Tag[]>([]);
    const [search, setSearch] = useState('');
    const [newTagName, setNewTagName] = useState('');
    const [editingId, setEditingId] = useState<string | null>(null);
    const [editingName, setEditingName] = useState('');
    const [deletingId, setDeletingId] = useState<string | null>(null);
    const [error, setError] = useState('');
    const [successMsg, setSuccessMsg] = useState('');

    const fetchTags = async () => {
        try {
            const response = await axiosClient.get<Tag[]>('/tags');
            setTags(response.data);
        } catch {
            setError('Nie udało się pobrać tagów.');
        }
    };

    useEffect(() => {
        fetchTags();
    }, []);

    const handleCreate = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        setSuccessMsg('');

        try {
            await axiosClient.post('/tags', { name: newTagName.trim() });
            setNewTagName('');
            setSuccessMsg('Tag został dodany.');
            await fetchTags();
        } catch {
            setError('Nie udało się dodać tagu. Sprawdź długość nazwy (2–30 znaków) lub czy tag już nie istnieje.');
        }
    };

    const startEditing = (tag: Tag) => {
        setEditingId(tag.id);
        setEditingName(tag.name);
        setDeletingId(null);
        setError('');
        setSuccessMsg('');
    };

    const handleUpdate = async (id: string) => {
        setError('');
        setSuccessMsg('');

        try {
            await axiosClient.put(`/tags/${id}`, { name: editingName.trim() });
            setEditingId(null);
            setEditingName('');
            setSuccessMsg('Tag został zaktualizowany.');
            await fetchTags();
        } catch {
            setError('Nie udało się zaktualizować tagu.');
        }
    };

    const handleDelete = async (id: string) => {
        setError('');
        setSuccessMsg('');

        try {
            await axiosClient.delete(`/tags/${id}`);
            setDeletingId(null);
            setSuccessMsg('Tag został usunięty.');
            await fetchTags();
        } catch {
            setError('Nie udało się usunąć tagu.');
        }
    };

    const filteredTags = tags.filter((tag) =>
        tag.name.toLowerCase().includes(search.toLowerCase())
    );

    return (
        <div className="max-w-3xl mx-auto mt-10 p-6 bg-white rounded-lg shadow-md flex flex-col gap-6">
            <h2 className="text-2xl font-bold text-emerald-600">Tagi</h2>

            <form onSubmit={handleCreate} className="flex gap-3">
                <input
                    type="text"
                    placeholder="Nazwa nowego tagu (2–30 znaków)"
                    value={newTagName}
                    onChange={(e) => setNewTagName(e.target.value)}
                    minLength={2}
                    maxLength={30}
                    className="flex-1 border border-gray-300 p-2 rounded focus:outline-none focus:border-emerald-500"
                    required
                />
                <button
                    type="submit"
                    className="bg-emerald-600 text-white font-bold px-5 py-2 rounded hover:bg-emerald-700 transition"
                >
                    Dodaj tag
                </button>
            </form>

            {error && <p className="text-red-500 text-sm">{error}</p>}
            {successMsg && <p className="text-emerald-600 text-sm font-bold">{successMsg}</p>}

            <input
                type="text"
                placeholder="Filtruj dostępne tagi..."
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="w-full border border-gray-300 p-2 rounded text-sm focus:outline-none focus:border-emerald-500"
            />

            <div className="flex flex-col divide-y divide-gray-200 border border-gray-200 rounded">
                {filteredTags.length === 0 ? (
                    <p className="p-4 text-gray-500 text-sm text-center">Brak tagów do wyświetlenia.</p>
                ) : (
                    filteredTags.map((tag) => (
                        <div
                            key={tag.id}
                            className="p-3 flex items-center justify-between gap-4"
                        >
                            {editingId === tag.id ? (
                                <div className="flex flex-1 items-center gap-2">
                                    <input
                                        type="text"
                                        value={editingName}
                                        onChange={(e) => setEditingName(e.target.value)}
                                        minLength={2}
                                        maxLength={30}
                                        className="flex-1 border border-gray-300 p-1.5 rounded text-sm focus:outline-none focus:border-emerald-500"
                                    />
                                    <button
                                        type="button"
                                        onClick={() => handleUpdate(tag.id)}
                                        className="bg-emerald-600 text-white text-sm px-3 py-1.5 rounded hover:bg-emerald-700 transition"
                                    >
                                        Zapisz
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => setEditingId(null)}
                                        className="bg-gray-200 text-gray-700 text-sm px-3 py-1.5 rounded hover:bg-gray-300 transition"
                                    >
                                        Anuluj
                                    </button>
                                </div>
                            ) : (
                                <>
                                    <span className="font-medium text-gray-800">{tag.name}</span>

                                    {isAdmin && (
                                        <div className="flex items-center gap-2">
                                            {deletingId === tag.id ? (
                                                <>
                                                    <span className="text-xs text-red-600 font-semibold">Usunąć?</span>
                                                    <button
                                                        type="button"
                                                        onClick={() => handleDelete(tag.id)}
                                                        className="bg-red-600 text-white text-sm px-3 py-1 rounded hover:bg-red-700 transition"
                                                    >
                                                        Tak
                                                    </button>
                                                    <button
                                                        type="button"
                                                        onClick={() => setDeletingId(null)}
                                                        className="bg-gray-200 text-gray-700 text-sm px-3 py-1 rounded hover:bg-gray-300 transition"
                                                    >
                                                        Nie
                                                    </button>
                                                </>
                                            ) : (
                                                <>
                                                    <button
                                                        type="button"
                                                        onClick={() => startEditing(tag)}
                                                        className="text-sm text-emerald-700 hover:underline font-medium"
                                                    >
                                                        Edytuj
                                                    </button>
                                                    <button
                                                        type="button"
                                                        onClick={() => setDeletingId(tag.id)}
                                                        className="text-sm text-red-600 hover:underline font-medium"
                                                    >
                                                        Usuń
                                                    </button>
                                                </>
                                            )}
                                        </div>
                                    )}
                                </>
                            )}
                        </div>
                    ))
                )}
            </div>
        </div>
    );
}