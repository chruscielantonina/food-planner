import { useState } from 'react';
import DieteticProfile from './DieteticProfile';
import AccountSettings from './AccountSettings';

type ProfileTab = 'diet' | 'account';

interface MyProfileProps {
    defaultTab?: ProfileTab;
}

export default function MyProfile({ defaultTab = 'diet' }: MyProfileProps) {
    const [activeTab, setActiveTab] = useState<ProfileTab>(defaultTab);

    return (
        <div className="max-w-5xl mx-auto mt-4">
            <div className="flex gap-2 border-b border-gray-200 mb-6">
                <button
                    type="button"
                    onClick={() => setActiveTab('diet')}
                    className={`px-5 py-3 text-sm font-bold border-b-2 transition ${
                        activeTab === 'diet'
                            ? 'border-emerald-600 text-emerald-700'
                            : 'border-transparent text-gray-500 hover:text-gray-800'
                    }`}
                >
                    Profil dietetyczny
                </button>

                <button
                    type="button"
                    onClick={() => setActiveTab('account')}
                    className={`px-5 py-3 text-sm font-bold border-b-2 transition ${
                        activeTab === 'account'
                            ? 'border-emerald-600 text-emerald-700'
                            : 'border-transparent text-gray-500 hover:text-gray-800'
                    }`}
                >
                    Dane konta i usunięcie
                </button>
            </div>

            {activeTab === 'diet' ? <DieteticProfile /> : <AccountSettings />}
        </div>
    );
}