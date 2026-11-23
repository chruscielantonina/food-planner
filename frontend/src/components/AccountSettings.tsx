import { useState, useContext } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import { AuthContext } from '../context/AuthContext';

export default function AccountSettings() {
    const [firstName, setFirstName] = useState('');
    const [lastName, setLastName] = useState('');
    const [dateOfBirth, setDateOfBirth] = useState('');

    const [updateMsg, setUpdateMsg] = useState('');
    const [updateError, setUpdateError] = useState('');

    const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
    const [deleteError, setDeleteError] = useState('');

    const authContext = useContext(AuthContext);
    const navigate = useNavigate();

    const handleUpdate = async (e: React.FormEvent) => {
        e.preventDefault();
        setUpdateMsg('');
        setUpdateError('');

        try {
            await axiosClient.put('/users/me', {
                firstName,
                lastName,
                dateOfBirth,
            });
            setUpdateMsg('Dane konta zostały pomyślnie zaktualizowane!');
            setFirstName('');
            setLastName('');
            setDateOfBirth('');
        } catch {
            setUpdateError('Nie udało się zaktualizować danych. Sprawdź poprawność formularza.');
        }
    };

    const handleDeleteAccount = async () => {
        try {
            await axiosClient.delete('/users/me');

            if (authContext) {
                authContext.logout();
            }
            navigate('/register');
        } catch {
            setDeleteError('Wystąpił błąd podczas usuwania konta.');
            setShowDeleteConfirm(false);
        }
    };

    return (
        <div className="max-w-3xl mx-auto mt-10 p-6 flex flex-col gap-10">
            <Link
                to="/profile"
                className="inline-flex items-center gap-1.5 text-sm font-medium text-emerald-700 hover:text-emerald-900 w-fit"
            >
                ← Wróć do Mojego Profilu
            </Link>

            <div className="bg-white p-6 rounded-lg shadow-md border border-gray-100">
                <h2 className="text-2xl font-bold text-emerald-600 mb-6">Ustawienia Konta</h2>

                <form onSubmit={handleUpdate} className="flex flex-col gap-4">
                    <div className="flex gap-4">
                        <label className="flex-1">
                            <span className="block text-gray-700 text-sm font-bold mb-1">Nowe imię</span>
                            <input
                                type="text"
                                value={firstName}
                                onChange={(e) => setFirstName(e.target.value)}
                                className="w-full border p-2 rounded focus:outline-none focus:border-emerald-500"
                                required
                            />
                        </label>
                        <label className="flex-1">
                            <span className="block text-gray-700 text-sm font-bold mb-1">Nowe nazwisko</span>
                            <input
                                type="text"
                                value={lastName}
                                onChange={(e) => setLastName(e.target.value)}
                                className="w-full border p-2 rounded focus:outline-none focus:border-emerald-500"
                                required
                            />
                        </label>
                    </div>

                    <label>
                        <span className="block text-gray-700 text-sm font-bold mb-1">Nowa data urodzenia</span>
                        <input
                            type="date"
                            value={dateOfBirth}
                            onChange={(e) => setDateOfBirth(e.target.value)}
                            className="w-full border p-2 rounded focus:outline-none focus:border-emerald-500"
                            required
                        />
                    </label>

                    <button
                        type="submit"
                        className="mt-4 bg-emerald-600 text-white font-bold py-2 px-4 rounded hover:bg-emerald-700 w-48 transition"
                    >
                        Zaktualizuj dane
                    </button>

                    {updateError && <p className="text-red-500 text-sm">{updateError}</p>}
                    {updateMsg && <p className="text-emerald-600 text-sm font-bold">{updateMsg}</p>}
                </form>
            </div>

            <div className="bg-red-50 p-6 rounded-lg border border-red-200">
                <h3 className="text-xl font-bold text-red-700 mb-2">Strefa Niebezpieczna</h3>
                <p className="text-red-600 mb-4 text-sm">
                    Usunięcie konta jest nieodwracalne. Tracisz wszystkie swoje dane, zapisane posiłki oraz profil dietetyczny.
                </p>

                {!showDeleteConfirm ? (
                    <button
                        onClick={() => setShowDeleteConfirm(true)}
                        className="bg-red-600 text-white font-bold py-2 px-4 rounded hover:bg-red-700 transition"
                    >
                        Usuń moje konto
                    </button>
                ) : (
                    <div className="bg-white p-4 rounded border border-red-300 flex flex-col gap-3">
            <span className="font-bold text-red-700">
              Czy na pewno chcesz usunąć konto? Tej operacji nie można cofnąć!
            </span>
                        <div className="flex gap-3">
                            <button
                                onClick={handleDeleteAccount}
                                className="bg-red-600 text-white font-bold py-2 px-4 rounded hover:bg-red-700 transition"
                            >
                                Tak, usuń bezpowrotnie
                            </button>
                            <button
                                onClick={() => setShowDeleteConfirm(false)}
                                className="bg-gray-200 text-gray-800 font-bold py-2 px-4 rounded hover:bg-gray-300 transition"
                            >
                                Anuluj
                            </button>
                        </div>
                    </div>
                )}

                {deleteError && <p className="text-red-600 text-sm mt-3 font-bold">{deleteError}</p>}
            </div>
        </div>
    );
}