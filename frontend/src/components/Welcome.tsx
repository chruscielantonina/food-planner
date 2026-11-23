import { Link } from 'react-router-dom';

export default function Welcome() {
    return (
        <div className="max-w-2xl mx-auto mt-16 p-8 bg-white rounded-xl shadow-sm border border-gray-200 text-center flex flex-col items-center gap-5">
            <span className="text-5xl">🥗</span>
            <h1 className="text-3xl font-bold text-emerald-700">Witaj w FoodPlanner</h1>
            <p className="text-gray-600">
                Planuj codzienne posiłki, kontroluj kalorie i makroskładniki oraz pilnuj swoich
                wykluczeń dietetycznych w jednym miejscu.
            </p>
            <div className="flex gap-3 mt-2">
                <Link
                    to="/login"
                    className="bg-emerald-600 text-white font-bold px-6 py-2.5 rounded-lg hover:bg-emerald-700 transition"
                >
                    Zaloguj się
                </Link>
                <Link
                    to="/register"
                    className="bg-gray-100 text-gray-800 font-bold px-6 py-2.5 rounded-lg hover:bg-gray-200 transition"
                >
                    Załóż konto
                </Link>
            </div>
        </div>
    );
}