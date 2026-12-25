import { useState, useContext } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import { AuthContext } from '../context/AuthContext';
import axios from 'axios';
import { useTranslation } from 'react-i18next';
import { emailProblemKey, getEmailProblem } from '../utils/email';

/**
 * Login page. It checks that the form is filled in and the email address is complete, and then sends the data
 * to the backend. After a successful login the token and role are stored and the user is taken to the main
 * page.
 */
export default function Login() {
    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [error, setError] = useState('');
    const { t } = useTranslation();

    const navigate = useNavigate();
    const authContext = useContext(AuthContext);

    /** Validates the form and logs the user in. */
    const handleLogin = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');

        if (!email.trim() || !password) {
            setError(t('login.errorRequired'));
            return;
        }

        const emailProblem = getEmailProblem(email);
        if (emailProblem) {
            setError(t(emailProblemKey(emailProblem)));
            return;
        }

        try {
            const response = await axiosClient.post('/auth/login', {
                email: email.trim(),
                password
            });

            const token = response.data.token;
            const role = response.data.role;

            if (authContext) {
                authContext.login(token, role);
            }

            navigate('/');
        } catch (err) {
            if (axios.isAxiosError(err)) {
                if (!err.response) {
                    setError(t('login.errorNetwork'));
                } else if (err.response.status >= 500) {
                    setError(t('login.errorServer'));
                } else {
                    setError(t('login.errorInvalid'));
                }
            } else {
                setError(t('login.errorServer'));
            }
        }
    };

    return (
        <div className="flex flex-col items-center justify-center mt-20">
            <h2 className="text-3xl font-bold mb-6 text-emerald-600">{t('login.title')}</h2>
            <form onSubmit={handleLogin} noValidate className="flex flex-col gap-4 w-80">
                <input
                    type="email"
                    placeholder={t('login.email')}
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    className="border border-gray-300 p-2 rounded focus:outline-none focus:border-emerald-500"
                    required
                />
                <input
                    type="password"
                    placeholder={t('login.password')}
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    className="border border-gray-300 p-2 rounded focus:outline-none focus:border-emerald-500"
                    required
                />
                <button type="submit" className="bg-emerald-600 text-white p-2 rounded hover:bg-emerald-700 transition">
                    {t('login.submit')}
                </button>
            </form>
            {error && <p className="text-red-500 mt-4 text-center max-w-80">{error}</p>}

            <p className="mt-6 text-gray-600">
                {t('login.noAccount')} <Link to="/register" className="text-emerald-600 hover:underline font-semibold">{t('login.registerLink')}</Link>
            </p>
        </div>
    );
}