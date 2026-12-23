import { useCallback, useEffect, useMemo, useState } from 'react';
import * as authApi from '../api/auth.js';
import { setSessionRejectedHandler } from '../api/client.js';
import { clearSession, loadSession, saveSession } from '../api/session.js';
import { AuthContext } from './AuthContext.js';

export default function AuthProvider({ children }) {
  const [session, setSession] = useState(loadSession);
  const [expired, setExpired] = useState(false);

  const start = useCallback((response) => {
    setSession(saveSession(response));
    setExpired(false);
  }, []);

  const end = useCallback((hasExpired) => {
    clearSession();
    setSession(null);
    setExpired(hasExpired);
  }, []);

  useEffect(() => {
    setSessionRejectedHandler(() => end(true));
    return () => setSessionRejectedHandler(() => {});
  }, [end]);

  useEffect(() => {
    if (!session) return undefined;
    const timer = setTimeout(() => end(true), session.expiresAt - Date.now());
    return () => clearTimeout(timer);
  }, [session, end]);

  const value = useMemo(
    () => ({
      user: session?.user ?? null,
      expired,
      login: async (credentials) => start(await authApi.login(credentials)),
      register: async (details) => start(await authApi.register(details)),
      logout: () => end(false),
    }),
    [session, expired, start, end],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
