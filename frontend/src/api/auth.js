import apiClient from './client.js';

/** Both return { token, expiresIn, user }. */
export async function login({ email, password }) {
  const { data } = await apiClient.post('/api/auth/login', { email, password });
  return data;
}

export async function register({ name, email, password }) {
  const { data } = await apiClient.post('/api/auth/register', { name, email, password });
  return data;
}
