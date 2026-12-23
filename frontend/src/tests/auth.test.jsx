import { act, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import apiClient from '../api/client.js';
import { loadSession } from '../api/session.js';
import { AUTH_RESPONSE, HEALTHY, renderAt, signIn, stubNetwork } from './helpers.jsx';

const originalAdapter = apiClient.defaults.adapter;

afterEach(() => {
  apiClient.defaults.adapter = originalAdapter;
  vi.useRealTimers();
});

function fill(label, value) {
  fireEvent.change(screen.getByLabelText(label), { target: { value } });
}

function submitLogin() {
  fill('Email', 'asha@example.com');
  fill('Password', 'password1');
  fireEvent.click(screen.getByRole('button', { name: 'Log in' }));
}

describe('login', () => {
  it('sends visitors to the login page, then on to the page they wanted', async () => {
    const requests = stubNetwork(apiClient, ({ url }) => ({
      data: url === '/api/auth/login' ? AUTH_RESPONSE : HEALTHY,
    }));
    renderAt('/');

    expect(screen.getByRole('heading', { name: 'Log in' })).toBeInTheDocument();
    submitLogin();

    expect(await screen.findByRole('heading', { name: 'System status' })).toBeInTheDocument();
    expect(screen.getByText('Asha')).toBeInTheDocument();
    expect(JSON.parse(requests[0].data)).toEqual({
      email: 'asha@example.com',
      password: 'password1',
    });
    await waitFor(() => expect(requests).toHaveLength(2));
    expect(requests[0].headers.Authorization).toBeUndefined();
    expect(requests[1].headers.Authorization).toBe('Bearer token-1');
  });

  it('shows why a login failed and allows another try', async () => {
    stubNetwork(apiClient, () => ({
      status: 401,
      data: { code: 'INVALID_CREDENTIALS', message: 'Email or password is incorrect.' },
    }));
    renderAt('/login');
    submitLogin();

    expect(await screen.findByRole('alert')).toHaveTextContent('Email or password is incorrect.');
    expect(screen.getByRole('button', { name: 'Log in' })).toBeEnabled();
    expect(loadSession()).toBeNull();
  });
});

describe('registration', () => {
  it('creates an account and logs in', async () => {
    const requests = stubNetwork(apiClient, ({ url }) =>
      url === '/api/auth/register' ? { status: 201, data: AUTH_RESPONSE } : { data: HEALTHY },
    );
    renderAt('/register');
    fill('Name', 'Asha');
    fill('Email', 'asha@example.com');
    fill('Password', 'password1');
    fireEvent.click(screen.getByRole('button', { name: 'Create account' }));

    expect(await screen.findByRole('heading', { name: 'System status' })).toBeInTheDocument();
    expect(JSON.parse(requests[0].data).name).toBe('Asha');
  });

  it('shows a backend field error next to its field', async () => {
    const message = 'Enter a valid email address.';
    stubNetwork(apiClient, () => ({
      status: 400,
      data: { code: 'VALIDATION_FAILED', message, fieldErrors: [{ field: 'email', message }] },
    }));
    renderAt('/register');
    fill('Name', 'Asha');
    fill('Email', 'asha@example');
    fill('Password', 'password1');
    fireEvent.click(screen.getByRole('button', { name: 'Create account' }));

    expect(await screen.findByText(message)).toBeInTheDocument();
    expect(screen.getByLabelText('Email')).toBeInvalid();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});

describe('session', () => {
  it('ends when the user logs out', async () => {
    stubNetwork(apiClient, () => ({ data: HEALTHY }));
    signIn();
    renderAt('/');
    fireEvent.click(screen.getByRole('button', { name: 'Log out' }));

    expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument();
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
    expect(loadSession()).toBeNull();
  });

  it('ends when the backend rejects the token', async () => {
    stubNetwork(apiClient, () => ({
      status: 401,
      data: { code: 'UNAUTHORIZED', message: 'Please log in to continue.' },
    }));
    signIn();
    renderAt('/');

    expect(await screen.findByRole('status')).toHaveTextContent('Your session has expired');
    expect(loadSession()).toBeNull();
  });

  it('ends by itself when the token expires', () => {
    vi.useFakeTimers();
    stubNetwork(apiClient, () => new Promise(() => {}));
    signIn({ expiresIn: 60 });
    renderAt('/');
    expect(screen.getByRole('heading', { name: 'System status' })).toBeInTheDocument();

    act(() => vi.advanceTimersByTime(60_000));

    expect(screen.getByRole('status')).toHaveTextContent('Your session has expired');
  });

  it('is not restored from expired or unreadable storage', () => {
    signIn({ expiresIn: -1 });
    expect(loadSession()).toBeNull();

    sessionStorage.setItem('documind.session', '{broken');
    expect(loadSession()).toBeNull();
  });
});
