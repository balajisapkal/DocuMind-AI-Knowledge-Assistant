import apiClient, { ApiRequestError } from './client.js';

/** Returns { backend, database, ragService }, each true when healthy. */
export async function getSystemHealth(signal) {
  const { data } = await apiClient.get('/actuator/health', {
    signal,
    // Actuator answers 503 with a normal body when one component is down.
    validateStatus: (status) => status === 200 || status === 503,
  });
  if (!data?.components) {
    throw new ApiRequestError({ message: 'The server sent an unexpected response.' });
  }
  const isUp = (name) => data.components[name]?.status === 'UP';
  return { backend: true, database: isUp('db'), ragService: isUp('ragService') };
}
