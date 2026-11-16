import { Link, Outlet } from 'react-router-dom';

export default function Layout() {
    return (
        <div className="min-h-screen bg-gray-50">
            <nav className="bg-emerald-600 text-white shadow-md">
                <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
                    <div className="flex justify-between h-16 items-center">
                        <div className="flex space-x-8">
                            <Link to="/" className="font-bold text-xl tracking-wider">
                                🥗 FoodPlanner
                            </Link>
                            <div className="flex space-x-4 items-center">
                                <Link to="/meals" className="hover:text-emerald-200 transition">
                                    Posiłki
                                </Link>
                                <Link to="/ingredients" className="hover:text-emerald-200 transition">
                                    Składniki
                                </Link>
                            </div>
                        </div>
                        <div>
                            <button className="text-sm bg-emerald-700 hover:bg-emerald-800 px-3 py-2 rounded-md transition">
                                Wyloguj
                            </button>
                        </div>
                    </div>
                </div>
            </nav>

            <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
                <Outlet />
            </main>
        </div>
    );
}