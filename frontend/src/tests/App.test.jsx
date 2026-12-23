import { fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App.jsx';
import apiClient, { ApiRequestError } from '../api/client.js';

function renderAt(path) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  );
}

function healthBody(ragStatus) {
  return { data: { components: { db: { status: 'UP' }, ragService: { status: ragStatus } } } };
}

function rowFor(label) {
  return within(screen.getByText(label).closest('li'));
}

describe('App', () => {
  let get;

  beforeEach(() => {
    get = vi.spyOn(apiClient, 'get');
  });

  it('shows which service is unavailable', async () => {
    get.mockResolvedValue(healthBody('DOWN'));
    renderAt('/');

    expect(screen.getByText('Checking services…')).toBeInTheDocument();
    await screen.findByText('Database');
    expect(rowFor('Database').getByText('Running')).toBeInTheDocument();
    expect(rowFor('Document assistant').getByText('Unavailable')).toBeInTheDocument();
  });

  it('shows an error and recovers when checked again', async () => {
    get.mockRejectedValueOnce(new ApiRequestError({ message: 'Cannot reach the server.' }));
    get.mockResolvedValueOnce(healthBody('UP'));
    renderAt('/');

    expect(await screen.findByRole('alert')).toHaveTextContent('Cannot reach the server.');
    fireEvent.click(screen.getByRole('button', { name: 'Check again' }));

    expect(await screen.findAllByText('Running')).toHaveLength(3);
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('shows a not found page for unknown addresses', () => {
    renderAt('/nowhere');

    expect(screen.getByRole('heading', { name: 'Page not found' })).toBeInTheDocument();
  });
});
