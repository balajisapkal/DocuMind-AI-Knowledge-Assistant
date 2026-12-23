import { useCallback, useEffect, useState } from 'react';
import { listConversations } from '../api/chat.js';

/** The user's past conversations; null until loaded. */
export default function useConversations() {
  const [conversations, setConversations] = useState(null);
  const [error, setError] = useState(null);
  // Changing this value loads the list again.
  const [version, setVersion] = useState(0);
  const reload = useCallback(() => setVersion((current) => current + 1), []);

  useEffect(() => {
    const controller = new AbortController();
    listConversations(controller.signal)
      .then((loaded) => {
        if (controller.signal.aborted) return;
        setConversations(loaded);
        setError(null);
      })
      .catch((failure) => {
        if (!controller.signal.aborted) setError(failure);
      });
    return () => controller.abort();
  }, [version]);

  return { conversations, error, reload };
}
