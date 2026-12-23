import { act, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import apiClient from '../api/client.js';
import { renderAt, signIn, stubNetwork } from './helpers.jsx';

const originalAdapter = apiClient.defaults.adapter;

function makeDocument(overrides = {}) {
  return {
    id: 'd1',
    filename: 'policy.pdf',
    contentType: 'application/pdf',
    sizeBytes: 2048,
    status: 'READY',
    chunkCount: 2,
    errorMessage: null,
    createdAt: '2026-01-02T03:04:05Z',
    ...overrides,
  };
}

/** A small stand-in for the backend that remembers its documents. */
function stubBackend(initial, overrides = {}) {
  const state = { documents: initial };
  const requests = stubNetwork(apiClient, (config) => {
    if (overrides[config.method]) return overrides[config.method](config, state);
    if (config.method === 'post') {
      const created = makeDocument({
        id: 'new',
        filename: config.data.get('file').name,
        status: 'PROCESSING',
      });
      state.documents = [created, ...state.documents];
      return { status: 202, data: created };
    }
    if (config.method === 'delete') {
      state.documents = state.documents.filter(({ id }) => !config.url.endsWith(id));
      return { status: 204 };
    }
    return { data: state.documents };
  });
  return { state, requests };
}

function choose(name, content = 'text') {
  const file = new File([content], name);
  fireEvent.change(screen.getByLabelText('Choose a document'), { target: { files: [file] } });
}

beforeEach(() => {
  signIn();
});

afterEach(() => {
  apiClient.defaults.adapter = originalAdapter;
  vi.useRealTimers();
});

describe('document list', () => {
  it('explains what to do when there are no documents', async () => {
    stubBackend([]);
    renderAt('/');

    expect(screen.getByText('Loading documents…')).toBeInTheDocument();
    expect(await screen.findByText(/You have no documents yet/)).toBeInTheDocument();
  });

  it('shows the status and why a document failed', async () => {
    stubBackend([
      makeDocument(),
      makeDocument({ id: 'd2', filename: 'scan.pdf', status: 'FAILED', errorMessage: 'No text.' }),
    ]);
    renderAt('/');

    expect(await screen.findByText('Ready')).toBeInTheDocument();
    expect(screen.getByText('Failed')).toBeInTheDocument();
    expect(screen.getByText('No text.')).toBeInTheDocument();
  });

  it('can be loaded again after an error', async () => {
    let failing = true;
    stubBackend([makeDocument()], {
      get: (_, state) =>
        failing ? { status: 500, data: '<html>' } : { status: 200, data: state.documents },
    });
    renderAt('/');

    expect(await screen.findByRole('alert')).toHaveTextContent('Something went wrong');
    failing = false;
    fireEvent.click(screen.getByRole('button', { name: 'Load documents again' }));

    expect(await screen.findByText('policy.pdf')).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('checks again while a document is processing and stops afterwards', async () => {
    vi.useFakeTimers();
    const { state, requests } = stubBackend([makeDocument({ status: 'PROCESSING' })]);
    renderAt('/');
    await act(() => vi.advanceTimersByTimeAsync(10));
    expect(screen.getByText('Processing')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Delete policy.pdf' })).toBeDisabled();

    state.documents = [makeDocument()];
    await act(() => vi.advanceTimersByTimeAsync(2000));
    expect(screen.getByText('Ready')).toBeInTheDocument();

    const count = requests.length;
    await act(() => vi.advanceTimersByTimeAsync(10_000));
    expect(requests).toHaveLength(count);
  });
});

describe('upload', () => {
  it('sends the file and shows it as processing', async () => {
    const { requests } = stubBackend([]);
    renderAt('/');
    await screen.findByText(/You have no documents yet/);
    choose('notes.txt');

    expect(await screen.findByText('notes.txt')).toBeInTheDocument();
    expect(screen.getByText('Processing')).toBeInTheDocument();
    expect(requests.find(({ method }) => method === 'post').url).toBe('/api/documents');
  });

  it.each([
    ['photo.png', 'x', 'Only PDF and TXT files are supported.'],
    ['empty.txt', '', 'The file is empty.'],
    ['big.pdf', new Uint8Array(10 * 1024 * 1024 + 1), 'The file is too large. The limit is 10 MB.'],
  ])('refuses %s without sending it', async (name, content, message) => {
    const { requests } = stubBackend([]);
    renderAt('/');
    choose(name, content);

    expect(await screen.findByRole('alert')).toHaveTextContent(message);
    expect(requests.some(({ method }) => method === 'post')).toBe(false);
  });

  it('shows why the backend refused a file', async () => {
    stubBackend([], {
      post: () => ({ status: 503, data: { code: 'INGESTION_BUSY', message: 'Too many documents.' } }),
    });
    renderAt('/');
    choose('notes.txt');

    expect(await screen.findByRole('alert')).toHaveTextContent('Too many documents.');
    expect(screen.getByRole('button', { name: 'Upload document' })).toBeEnabled();
  });
});

describe('delete', () => {
  it('asks first and can be cancelled', async () => {
    const { requests } = stubBackend([makeDocument()]);
    renderAt('/');
    fireEvent.click(await screen.findByRole('button', { name: 'Delete policy.pdf' }));
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));

    expect(screen.getByRole('button', { name: 'Delete policy.pdf' })).toBeInTheDocument();
    expect(requests.some(({ method }) => method === 'delete')).toBe(false);
  });

  it('removes the document after confirmation', async () => {
    stubBackend([makeDocument()]);
    renderAt('/');
    fireEvent.click(await screen.findByRole('button', { name: 'Delete policy.pdf' }));
    fireEvent.click(screen.getByRole('button', { name: 'Delete permanently' }));

    await waitFor(() => expect(screen.queryByText('policy.pdf')).not.toBeInTheDocument());
  });

  it('keeps the document and explains when deleting fails', async () => {
    stubBackend([makeDocument()], {
      delete: () => ({ status: 503, data: { code: 'X', message: 'Temporarily unavailable.' } }),
    });
    renderAt('/');
    fireEvent.click(await screen.findByRole('button', { name: 'Delete policy.pdf' }));
    fireEvent.click(screen.getByRole('button', { name: 'Delete permanently' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Temporarily unavailable.');
    expect(screen.getByText('policy.pdf')).toBeInTheDocument();
  });
});
