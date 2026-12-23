import { render } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import App from '../App.jsx';
import { saveSession } from '../api/session.js';

export const AUTH_RESPONSE = {
  token: 'token-1',
  expiresIn: 3600,
  user: { id: '1', name: 'Asha', email: 'asha@example.com' },
};

export const HEALTHY = { components: { db: { status: 'UP' }, ragService: { status: 'UP' } } };

export function signIn(overrides = {}) {
  return saveSession({ ...AUTH_RESPONSE, ...overrides });
}

export function renderAt(path) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  );
}

/** Replaces the network. handler(config) returns { status, data }. */
export function stubNetwork(apiClient, handler) {
  const requests = [];
  apiClient.defaults.adapter = async (config) => {
    requests.push(config);
    const { status = 200, data } = await handler(config);
    const response = { status, data, config, headers: {} };
    if (!config.validateStatus(status)) {
      throw Object.assign(new Error('Request failed'), { response, config });
    }
    return response;
  };
  return requests;
}
