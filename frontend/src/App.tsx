import { BrowserRouter, Routes, Route } from 'react-router-dom';
import Layout from './components/Layout';
import ProtectedRoute from './components/ProtectedRoute';
import { AuthProvider } from './context/AuthContext';
import Register from './components/Register';
import Login from './components/Login';
import DietProfile from './components/DieteticProfile';
import AccountSettings from './components/AccountSettings';
import Tags from './components/Tags';


const Home = () => <h1 className="text-2xl font-bold">Panel Główny</h1>;
const Meals = () => <h1 className="text-2xl font-bold">Zarządzanie Posiłkami</h1>;
const Ingredients = () => <h1 className="text-2xl font-bold">Baza Składników</h1>;

const NotFound = () => <h1 className="text-2xl font-bold text-red-500">404 - Nie znaleziono</h1>;

function App() {
    return (
        <AuthProvider>
            <BrowserRouter>
                <Routes>
                    <Route path="/" element={<Layout />}>
                        <Route index element={<Home />} />
                        <Route path="login" element={<Login />} />
                        <Route path="register" element={<Register />} />

                        <Route element={<ProtectedRoute />}>
                            <Route path="meals" element={<Meals />} />
                            <Route path="ingredients" element={<Ingredients />} />
                            <Route path="tags" element={<Tags />} />

                            <Route path="profile" element={<DietProfile />} />
                            <Route path="settings" element={<AccountSettings/>} />
                        </Route>

                        <Route path="*" element={<NotFound />} />
                    </Route>
                </Routes>
            </BrowserRouter>
        </AuthProvider>
    );
}

export default App;