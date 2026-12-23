import { useCallback, useEffect, useState } from 'react';
import { getSystemHealth } from '../api/health.js';

const LOADING = { status: 'loading', health: null, error: null };

export default function useSystemHealth() {
  const [state, setState] = useState(LOADING);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    getSystemHealth(controller.signal)
      .then((health) => {
        if (!controller.signal.aborted) setState({ status: 'ready', health, error: null });
      })
      .catch((error) => {
        if (!controller.signal.aborted) setState({ status: 'error', health: null, error });
      });
    return () => controller.abort();
  }, [attempt]);

  const refresh = useCallback(() => {
    setState(LOADING);
    setAttempt((current) => current + 1);
  }, []);

  return { ...state, refresh };
}
