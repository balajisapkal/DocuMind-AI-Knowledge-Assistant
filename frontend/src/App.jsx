import { Route, Routes } from 'react-router-dom';
import AppLayout from './components/AppLayout.jsx';
import NotFoundPage from './pages/NotFoundPage.jsx';
import StatusPage from './pages/StatusPage.jsx';

export default function App() {
  return (
    <Routes>
      <Route element={<AppLayout />}>
        <Route index element={<StatusPage />} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
