import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import axiosClient from '../api/axiosClient';

export default function Register() {
    const [firstName, setFirstName] = useState('');
    const [lastName, setLastName] = useState('');
    const [email, setEmail] = useState('');
    const [dateOfBirth, setDateOfBirth] = useState('');
    const [password, setPassword] = useState('');
    const [error, setError] = useState('');
    const navigate = useNavigate();

    const handleRegister = async (e: React.FormEvent) => {
        e.preventDefault();
        try {
            await axiosClient.post('/auth/register', {
                firstName,
                lastName,
                email,
                dateOfBirth,
                password
            });
            navigate('/login');
        } catch (err) {
            setError('Błąd rejestracji. Upewnij się, że dane są poprawne.');
        }
    };

    return (
        <div className="flex flex-col items-center justify-center mt-10 mb-10">
            <h2 className="text-3xl font-bold mb-6 text-emerald-600">Rejestracja</h2>
            <form onSubmit={handleRegister} className="flex flex-col gap-4 w-80">
                <input
                    type="text"
                    placeholder="Imię"
                    value={firstName}
                    onChange={(e) => setFirstName(e.target.value)}
                    className="border border-gray-300 p-2 rounded focus:outline-none focus:border-emerald-500"
                    required
                />
                <input
                    type="text"
                    placeholder="Nazwisko"
                    value={lastName}
                    onChange={(e) => setLastName(e.target.value)}
                    className="border border-gray-300 p-2 rounded focus:outline-none focus:border-emerald-500"
                    required
                />
                <input
                    type="email"
                    placeholder="Adres e-mail"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    className="border border-gray-300 p-2 rounded focus:outline-none focus:border-emerald-500"
                    required
                />
                <input
                    type="date"
                    value={dateOfBirth}
                    onChange={(e) => setDateOfBirth(e.target.value)}
                    className="border border-gray-300 p-2 rounded focus:outline-none focus:border-emerald-500"
                    required
                />
                <input
                    type="password"
                    placeholder="Hasło (min. 8 znaków)"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    className="border border-gray-300 p-2 rounded focus:outline-none focus:border-emerald-500"
                    required
                />
                <button type="submit" className="bg-emerald-600 text-white p-2 rounded hover:bg-emerald-700 transition mt-2">
                    Zarejestruj się
                </button>
            </form>
            {error && <p className="text-red-500 mt-4 text-center">{error}</p>}

            <p className="mt-6 text-gray-600">
                Masz już konto? <Link to="/login" className="text-emerald-600 hover:underline font-semibold">Zaloguj się</Link>
            </p>
        </div>
    );
}