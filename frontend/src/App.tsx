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
import Tags from './components/Tags';
import Diary from './components/Diary';
import Welcome from './components/Welcome';

const Meals = () => <h1 className="text-2xl font-bold">Zarządzanie Posiłkami</h1>;
const Ingredients = () => <h1 className="text-2xl font-bold">Baza Składników</h1>;
const NotFound = () => <h1 className="text-2xl font-bold text-red-500">404 - Nie znaleziono</h1>;

function HomePage() {
    const authContext = useContext(AuthContext);
    return authContext?.isAuthenticated ? <Diary /> : <Welcome />;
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
                            <Route path="profile/diet" element={<DieteticProfile />} />
                        </Route>

                        <Route path="*" element={<NotFound />} />
                    </Route>
                </Routes>
            </BrowserRouter>
        </AuthProvider>
    );
}

export default App;