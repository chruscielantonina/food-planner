import { BrowserRouter, Routes, Route } from 'react-router-dom';
import Layout from './components/Layout';

const Home = () => <h1 className="text-2xl font-bold">Panel Główny</h1>;
const Meals = () => <h1 className="text-2xl font-bold">Zarządzanie Posiłkami</h1>;
const Ingredients = () => <h1 className="text-2xl font-bold">Baza Składników</h1>;
const NotFound = () => <h1 className="text-2xl font-bold text-red-500">404 - Nie znaleziono</h1>;

function App() {
  return (
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<Layout />}>
            <Route index element={<Home />} />
            <Route path="meals" element={<Meals />} />
            <Route path="ingredients" element={<Ingredients />} />
            <Route path="*" element={<NotFound />} />
          </Route>
        </Routes>
      </BrowserRouter>
  );
}

export default App;