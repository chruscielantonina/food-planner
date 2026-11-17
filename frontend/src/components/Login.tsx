import { useState, useContext } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import { AuthContext } from '../context/AuthContext';

export default function Login() {
    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [error, setError] = useState('');

    const navigate = useNavigate();
    const authContext = useContext(AuthContext);

    const handleLogin = async (e: React.FormEvent) => {
        e.preventDefault();
        try {
            // Zmieniliśmy 'username' na 'email', aby pasowało do backendu
            const response = await axiosClient.post('/auth/login', {
                email,
                password
            });

            const token = response.data.token;
            const role = response.data.role;

            if (authContext) {
                authContext.login(token, role);
            }

            navigate('/meals');
        } catch (err) {
            setError('Błąd logowania. Sprawdź login i hasło.');
        }
    };

    return (
        <div className="flex flex-col items-center justify-center mt-20">
            <h2 className="text-3xl font-bold mb-6 text-emerald-600">Logowanie</h2>
            <form onSubmit={handleLogin} className="flex flex-col gap-4 w-80">
                <input
                    type="email"
                    placeholder="Adres e-mail"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    className="border border-gray-300 p-2 rounded focus:outline-none focus:border-emerald-500"
                    required
                />
                <input
                    type="password"
                    placeholder="Hasło"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    className="border border-gray-300 p-2 rounded focus:outline-none focus:border-emerald-500"
                    required
                />
                <button type="submit" className="bg-emerald-600 text-white p-2 rounded hover:bg-emerald-700 transition">
                    Zaloguj się
                </button>
            </form>
            {error && <p className="text-red-500 mt-4 text-center">{error}</p>}

            <p className="mt-6 text-gray-600">
                Nie masz konta? <Link to="/register" className="text-emerald-600 hover:underline font-semibold">Zarejestruj się</Link>
            </p>
        </div>
    );
}