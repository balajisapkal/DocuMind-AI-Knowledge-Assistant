import { useCallback, useEffect, useState } from 'react';
import * as documentsApi from '../api/documents.js';

const POLL_INTERVAL_MS = 2000;

/** Loads the documents and keeps checking while any of them is being processed. */
export default function useDocuments() {
  const [documents, setDocuments] = useState(null);
  const [error, setError] = useState(null);
  // Changing this value loads the list again.
  const [version, setVersion] = useState(0);
  const reload = useCallback(() => setVersion((current) => current + 1), []);

  useEffect(() => {
    const controller = new AbortController();
    let timer;

    async function load() {
      let keepPolling;
      try {
        const loaded = await documentsApi.listDocuments(controller.signal);
        if (controller.signal.aborted) return;
        setDocuments(loaded);
        setError(null);
        keepPolling = loaded.some(({ status }) => status === 'PROCESSING');
      } catch (failure) {
        if (controller.signal.aborted) return;
        setError(failure);
        keepPolling = false;
      }
      if (keepPolling) timer = setTimeout(load, POLL_INTERVAL_MS);
    }

    load();
    return () => {
      controller.abort();
      clearTimeout(timer);
    };
  }, [version]);

  const upload = useCallback(
    async (file) => {
      const created = await documentsApi.uploadDocument(file);
      setDocuments((current) => [created, ...(current ?? [])]);
      reload();
    },
    [reload],
  );

  const remove = useCallback(
    async (id) => {
      try {
        await documentsApi.deleteDocument(id);
      } catch (failure) {
        // Already gone, for example deleted in another tab.
        if (failure.status !== 404) throw failure;
      }
      setDocuments((current) => current?.filter((document) => document.id !== id));
      reload();
    },
    [reload],
  );

  return { documents, error, reload, upload, remove };
}
