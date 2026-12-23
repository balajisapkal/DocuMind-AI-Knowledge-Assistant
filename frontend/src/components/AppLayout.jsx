import { Link, NavLink, Outlet } from 'react-router-dom';
import useAuth from '../hooks/useAuth.js';

const navClass = ({ isActive }) =>
  isActive ? 'font-semibold text-teal-800' : 'text-slate-600 hover:underline';

export default function AppLayout() {
  const { user, logout } = useAuth();

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-x-8 gap-y-2 px-4 py-3">
          <div className="flex items-center gap-6">
            <Link to="/" className="text-lg font-semibold text-teal-800">
              DocuMind
            </Link>
            {user && (
              <nav aria-label="Main" className="flex gap-4">
                <NavLink to="/" end className={navClass}>
                  Documents
                </NavLink>
                <NavLink to="/chat" className={navClass}>
                  Chat
                </NavLink>
              </nav>
            )}
          </div>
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
