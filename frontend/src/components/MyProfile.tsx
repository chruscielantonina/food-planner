import { Link } from 'react-router-dom';

const profileLinks = [
    {
        to: '/profile/account',
        title: 'Moje dane',
        description: 'Edycja danych osobowych oraz usunięcie konta',
    },
    {
        to: '/profile/diet',
        title: 'Profil dietetyczny',
        description: 'Zapotrzebowanie kaloryczne, makroskładniki i wykluczenia',
    },
];

export default function MyProfile() {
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
            </div>
        </div>
    );
}