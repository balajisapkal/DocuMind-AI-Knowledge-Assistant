import { useContext } from 'react';
import { AuthContext } from '../context/AuthContext.js';

/** Returns { user, expired, login, register, logout }; user is null when logged out. */
export default function useAuth() {
  const auth = useContext(AuthContext);
  if (!auth) throw new Error('useAuth must be used inside AuthProvider');
  return auth;
}
