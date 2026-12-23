const STORAGE_KEY = 'documind.session';

/**
 * A session is { token, user, expiresAt }. It lives in sessionStorage, so it survives a
 * reload but ends with the tab.
 */
export function saveSession({ token, expiresIn, user }) {
  const session = { token, user, expiresAt: Date.now() + expiresIn * 1000 };
  sessionStorage.setItem(STORAGE_KEY, JSON.stringify(session));
  return session;
}

export function loadSession() {
  try {
    const session = JSON.parse(sessionStorage.getItem(STORAGE_KEY));
    if (session?.token && session.user && session.expiresAt > Date.now()) return session;
  } catch {
    // Unreadable data is treated as no session.
  }
  clearSession();
  return null;
}

export function clearSession() {
  sessionStorage.removeItem(STORAGE_KEY);
}
