import { Link, Outlet } from 'react-router-dom';
import useAuth from '../hooks/useAuth.js';

export default function AppLayout() {
  const { user, logout } = useAuth();

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between gap-4 px-4 py-3">
          <Link to="/" className="text-lg font-semibold text-teal-800">
            DocuMind
          </Link>
          {user && (
            <div className="flex min-w-0 items-center gap-4">
              <span className="truncate text-slate-600">{user.name}</span>
              <button type="button" onClick={logout} className="shrink-0 text-teal-800 underline">
                Log out
              </button>
            </div>
          )}
        </div>
      </header>
      <main className="mx-auto max-w-5xl px-4 py-8">
        <Outlet />
      </main>
      <footer className="mx-auto max-w-5xl px-4 py-6 text-sm">
        <Link to="/status" className="text-slate-600 underline">
          System status
        </Link>
      </footer>
    </div>
  );
}
