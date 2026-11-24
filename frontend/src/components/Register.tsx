import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import axiosClient from '../api/axiosClient';

const INPUT_CLASS =
    'border border-gray-300 p-2 rounded focus:outline-none focus:border-emerald-500';

function todayKey(): string {
    const now = new Date();
    const month = String(now.getMonth() + 1).padStart(2, '0');
    const day = String(now.getDate()).padStart(2, '0');
    return `${now.getFullYear()}-${month}-${day}`;
}

export default function Register() {
    const { t } = useTranslation();

    const [firstName, setFirstName] = useState('');
    const [lastName, setLastName] = useState('');
    const [email, setEmail] = useState('');
    const [dateOfBirth, setDateOfBirth] = useState('');
    const [password, setPassword] = useState('');
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);
    const navigate = useNavigate();

    const handleRegister = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        setLoading(true);

        try {
            await axiosClient.post('/auth/register', {
                firstName,
                lastName,
                email,
                dateOfBirth,
                password,
            });
            navigate('/login');
        } catch (err) {
            if (axios.isAxiosError(err)) {
                if (!err.response) {
                    setError(t('register.errorNetwork'));
                } else if (err.response.status === 409) {
                    setError(t('register.errorEmailTaken'));
                } else if (err.response.status >= 500) {
                    setError(t('register.errorServer'));
                } else {
                    setError(t('register.errorInvalid'));
                }
            } else {
                setError(t('register.errorServer'));
            }
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="flex flex-col items-center justify-center mt-10 mb-10">
            <h2 className="text-3xl font-bold mb-6 text-emerald-600">{t('register.title')}</h2>
            <form onSubmit={handleRegister} className="flex flex-col gap-4 w-80">
                <input
                    type="text"
                    placeholder={t('register.firstName')}
                    value={firstName}
                    onChange={(e) => setFirstName(e.target.value)}
                    className={INPUT_CLASS}
                    required
                />
                <input
                    type="text"
                    placeholder={t('register.lastName')}
                    value={lastName}
                    onChange={(e) => setLastName(e.target.value)}
                    className={INPUT_CLASS}
                    required
                />
                <input
                    type="email"
                    placeholder={t('register.email')}
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    className={INPUT_CLASS}
                    required
                />
                <input
                    type="date"
                    aria-label={t('register.dateOfBirth')}
                    value={dateOfBirth}
                    max={todayKey()}
                    onChange={(e) => setDateOfBirth(e.target.value)}
                    className={INPUT_CLASS}
                    required
                />
                <input
                    type="password"
                    placeholder={t('register.password')}
                    value={password}
                    minLength={8}
                    onChange={(e) => setPassword(e.target.value)}
                    className={INPUT_CLASS}
                    required
                />
                <button
                    type="submit"
                    disabled={loading}
                    className="bg-emerald-600 text-white p-2 rounded hover:bg-emerald-700 transition mt-2 disabled:opacity-60"
                >
                    {loading ? t('register.submitting') : t('register.submit')}
                </button>
            </form>
            {error && <p className="text-red-500 mt-4 text-center">{error}</p>}

            <p className="mt-6 text-gray-600">
                {t('register.haveAccount')}{' '}
                <Link to="/login" className="text-emerald-600 hover:underline font-semibold">
                    {t('register.loginLink')}
                </Link>
            </p>
        </div>
    );
}