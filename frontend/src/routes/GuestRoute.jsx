import { Navigate, Outlet, useLocation } from 'react-router-dom';
import useAuth from '../hooks/useAuth.js';

/** Login and register pages. Once logged in, continues to the page first asked for. */
export default function GuestRoute() {
  const { user } = useAuth();
  const { state } = useLocation();
  return user ? <Navigate to={state?.from ?? '/'} replace /> : <Outlet />;
}
