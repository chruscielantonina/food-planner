import { Outlet, Link, useNavigate } from 'react-router-dom';
import { useContext } from 'react';
import { AuthContext } from '../context/AuthContext';

export default function Layout() {
    const authContext = useContext(AuthContext);
    const navigate = useNavigate();

    const handleLogout = () => {
        if (authContext) {
            authContext.logout();
            navigate('/login');
        }
    };

    return (
        <div className="min-h-screen bg-gray-50">
            <nav className="bg-emerald-600 text-white p-4 shadow-md flex justify-between items-center">
                <div className="flex items-center gap-6">
                    <Link to="/" className="text-xl font-bold flex items-center gap-2 hover:text-emerald-100 transition">
                        <span>🥗</span> FoodPlanner
                    </Link>
                    <div className="flex gap-4">
                        <Link to="/meals" className="hover:text-emerald-200 transition">Posiłki</Link>
                        <Link to="/ingredients" className="hover:text-emerald-200 transition">Składniki</Link>
                        <Link to="/tags" className="hover:text-emerald-200 transition">Tagi</Link>

                        {authContext?.isAuthenticated && (
                            <Link to="/profile" className="hover:text-emerald-200 transition font-semibold">Profil Dietetyczny</Link>
                        )}

                        {authContext?.isAuthenticated && (
                            <>
                                <Link to="/profile" className="hover:text-emerald-200 transition font-semibold">Profil</Link>
                                <Link to="/settings" className="hover:text-emerald-200 transition font-semibold">Ustawienia</Link>
                            </>
                        )}
                    </div>
                </div>

                <div>
                    {authContext?.isAuthenticated ? (
                        <button
                            onClick={handleLogout}
                            className="bg-emerald-700 px-4 py-2 rounded hover:bg-emerald-800 transition"
                        >
                            Wyloguj
                        </button>
                    ) : (
                        <Link
                            to="/login"
                            className="bg-emerald-700 px-4 py-2 rounded hover:bg-emerald-800 transition block"
                        >
                            Zaloguj
                        </Link>
                    )}
                </div>
            </nav>

            <main className="p-6">
                <Outlet />
            </main>
        </div>
    );
}