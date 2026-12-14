import { useContext } from 'react';
import { BrowserRouter, Routes, Route } from 'react-router-dom';
import Layout from './components/Layout';
import ProtectedRoute from './components/ProtectedRoute';
import { AuthContext, AuthProvider } from './context/AuthContext';
import Register from './components/Register';
import Login from './components/Login';
import MyProfile from './components/MyProfile';
import AccountSettings from './components/AccountSettings';
import DieteticProfile from './components/DieteticProfile';
import NutritionTargets from './components/NutritionTargets';
import Tags from './components/Tags';
import Ingredients from './components/Ingredients';
import Meals from './components/Meals';
import Diary from './components/Diary';
import Pantry from './components/Pantry';
import Calendar from './components/Calendar';
import ShoppingLists from './components/ShoppingLists';
import PeriodSummary from './components/PeriodSummary';
import Welcome from './components/Welcome';
import AdminPanel from './components/AdminPanel';
import AdminUsers from './components/AdminUsers';

const NotFound = () => <h1 className="text-2xl font-bold text-red-500">404 - Nie znaleziono</h1>;

function HomePage() {
    const authContext = useContext(AuthContext);
    if (!authContext?.isAuthenticated) {
        return <Welcome />;
    }
    const isAdmin =
        authContext.role === 'ADMIN' || authContext.role === 'ROLE_ADMIN';
    return isAdmin ? <AdminPanel /> : <Diary />;
}

function App() {
    return (
        <AuthProvider>
            <BrowserRouter>
                <Routes>
                    <Route path="/" element={<Layout />}>
                        <Route index element={<HomePage />} />
                        <Route path="login" element={<Login />} />
                        <Route path="register" element={<Register />} />

                        <Route element={<ProtectedRoute />}>
                            <Route path="meals" element={<Meals />} />
                            <Route path="ingredients" element={<Ingredients />} />
                            <Route path="tags" element={<Tags />} />
                            <Route path="profile" element={<MyProfile />} />
                            <Route path="profile/account" element={<AccountSettings />} />
                        </Route>

                        <Route element={<ProtectedRoute requiredRole="USER" />}>
                            <Route path="profile/diet" element={<DieteticProfile />} />
                            <Route path="profile/targets" element={<NutritionTargets />} />
                            <Route path="calendar" element={<Calendar />} />
                            <Route path="pantry" element={<Pantry />} />
                            <Route path="shopping-lists" element={<ShoppingLists />} />
                            <Route path="profile/summary" element={<PeriodSummary />} />
                        </Route>

                        <Route element={<ProtectedRoute requiredRole="ADMIN" />}>
                            <Route path="admin" element={<AdminPanel />} />
                            <Route path="users" element={<AdminUsers />} />
                        </Route>

                        <Route path="*" element={<NotFound />} />
                    </Route>
                </Routes>
            </BrowserRouter>
        </AuthProvider>
    );
}

export default App;