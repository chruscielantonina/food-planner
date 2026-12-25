import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';

/**
 * Start page of the administrator. It shows cards that lead to the management of ingredients, meals, tags and
 * users.
 */
export default function AdminPanel() {
    const { t } = useTranslation();

    /** Cards shown on the page: the target address, title and description of each one. */
    const cards = [
        {
            to: '/ingredients',
            title: t('admin.cards.ingredientsTitle'),
            description: t('admin.cards.ingredientsDesc'),
        },
        {
            to: '/meals',
            title: t('admin.cards.mealsTitle'),
            description: t('admin.cards.mealsDesc'),
        },
        {
            to: '/tags',
            title: t('admin.cards.tagsTitle'),
            description: t('admin.cards.tagsDesc'),
        },
        {
            to: '/users',
            title: t('admin.cards.usersTitle'),
            description: t('admin.cards.usersDesc'),
        },
    ];

    return (
        <div className="max-w-3xl mx-auto mt-10 mb-10 px-4">
            <h1 className="text-3xl font-bold text-gray-900 mb-6">
                {t('admin.title')}
            </h1>

            <div className="flex flex-col gap-4">
                {cards.map((card) => (
                    <Link
                        key={card.to}
                        to={card.to}
                        className="bg-white rounded-2xl border border-gray-200 shadow-sm px-6 py-5 flex items-center justify-between gap-4 hover:border-emerald-300 hover:shadow-md transition"
                    >
                        <div>
                            <h2 className="text-lg font-semibold text-gray-900">
                                {card.title}
                            </h2>
                            <p className="text-sm text-gray-500 mt-1">
                                {card.description}
                            </p>
                        </div>
                        <span className="text-gray-400 text-xl shrink-0" aria-hidden="true">
                            →
                        </span>
                    </Link>
                ))}
            </div>
        </div>
    );
}