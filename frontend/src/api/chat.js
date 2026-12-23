import apiClient from './client.js';

/**
 * documentId null searches all documents; conversationId null starts a conversation.
 * Returns { answer, sources, grounded, blocked, reason, conversationId }.
 */
export async function askQuestion({ question, documentId, conversationId }) {
  const { data } = await apiClient.post('/api/chat', { question, documentId, conversationId });
  return data;
}

export async function listConversations(signal) {
  const { data } = await apiClient.get('/api/chat/history', { signal });
  return data;
}

export async function listMessages(conversationId, signal) {
  const { data } = await apiClient.get(`/api/chat/history/${conversationId}`, { signal });
  return data;
}
