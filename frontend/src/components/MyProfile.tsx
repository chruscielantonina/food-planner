import { useState, useContext } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import { AuthContext } from '../context/AuthContext';

const profileLinks = [
    {
        to: '/profile/account',
        title: 'Moje dane',
        description: 'Imię, nazwisko, e-mail, data urodzenia oraz język',
    },
    {
        to: '/profile/diet',
        title: 'Profil dietetyczny',
        description: 'Zapotrzebowanie kaloryczne, makroskładniki i wykluczenia',
    },
];

export default function MyProfile() {
    const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
    const [deleteError, setDeleteError] = useState('');

    const authContext = useContext(AuthContext);
    const navigate = useNavigate();

    const handleDeleteAccount = async () => {
        setDeleteError('');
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
        <div className="max-w-2xl mx-auto mt-10 flex flex-col gap-5">
            <h1 className="text-3xl font-bold text-gray-800">Mój Profil</h1>

            <div className="flex flex-col gap-4">
                {profileLinks.map((item) => (
                    <Link
                        key={item.to}
                        to={item.to}
                        className="group bg-white border border-gray-200 rounded-2xl px-6 py-5 shadow-sm hover:border-emerald-500 hover:shadow-md transition flex items-center justify-between gap-4"
                    >
                        <div>
                            <h2 className="text-lg font-semibold text-gray-800 group-hover:text-emerald-700 transition">
                                {item.title}
                            </h2>
                            <p className="text-sm text-gray-500 mt-0.5">{item.description}</p>
                        </div>
                        <span className="text-2xl text-gray-400 group-hover:text-emerald-600 group-hover:translate-x-1 transition">
              →
            </span>
                    </Link>
                ))}

                {!showDeleteConfirm ? (
                    <button
                        type="button"
                        onClick={() => {
                            setDeleteError('');
                            setShowDeleteConfirm(true);
                        }}
                        className="group w-full text-left bg-white border border-red-200 rounded-2xl px-6 py-5 shadow-sm hover:border-red-400 hover:bg-red-50/40 hover:shadow-md transition flex items-center justify-between gap-4 cursor-pointer"
                    >
                        <div>
                            <h2 className="text-lg font-semibold text-red-600 group-hover:text-red-700 transition">
                                Usuń konto
                            </h2>
                            <p className="text-sm text-gray-500 mt-0.5">
                                Trwale usuń konto oraz wszystkie zapisane dane i profil dietetyczny
                            </p>
                        </div>
                        <span className="text-xl text-red-400 group-hover:text-red-600 transition">
              ✕
            </span>
                    </button>
                ) : (
                    <div className="bg-red-50 border border-red-300 rounded-2xl px-6 py-5 shadow-sm flex flex-col gap-3">
                        <div>
                            <h2 className="text-base font-bold text-red-700">
                                Czy na pewno chcesz usunąć konto?
                            </h2>
                            <p className="text-sm text-red-600 mt-0.5">
                                Tej operacji nie można cofnąć. Stracisz wszystkie swoje dane, posiłki i profil dietetyczny.
                            </p>
                        </div>
                        <div className="flex flex-wrap gap-3 pt-1">
                            <button
                                type="button"
                                onClick={handleDeleteAccount}
                                className="bg-red-600 text-white text-sm font-bold py-2 px-4 rounded-lg hover:bg-red-700 transition cursor-pointer"
                            >
                                Tak, usuń bezpowrotnie
                            </button>
                            <button
                                type="button"
                                onClick={() => setShowDeleteConfirm(false)}
                                className="bg-white border border-gray-300 text-gray-700 text-sm font-semibold py-2 px-4 rounded-lg hover:bg-gray-100 transition cursor-pointer"
                            >
                                Anuluj
                            </button>
                        </div>
                    </div>
                )}

                {deleteError && <p className="text-red-600 text-sm font-medium">{deleteError}</p>}
            </div>
        </div>
    );
}