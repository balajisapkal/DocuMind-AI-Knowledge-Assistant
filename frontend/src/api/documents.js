import apiClient from './client.js';

// Uploading 10 MB over a slow connection takes longer than the default timeout.
const UPLOAD_TIMEOUT_MS = 5 * 60_000;

export async function listDocuments(signal) {
  const { data } = await apiClient.get('/api/documents', { signal });
  return data;
}

export async function uploadDocument(file) {
  const body = new FormData();
  body.append('file', file);
  const { data } = await apiClient.post('/api/documents', body, { timeout: UPLOAD_TIMEOUT_MS });
  return data;
}

export async function deleteDocument(id) {
  await apiClient.delete(`/api/documents/${id}`);
}
