import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import apiClient from '../api/client.js';
import { renderAt, signIn, stubNetwork } from './helpers.jsx';

const originalAdapter = apiClient.defaults.adapter;

const DOCUMENTS = [
  { id: 'd1', filename: 'policy.pdf', status: 'READY', sizeBytes: 1, createdAt: '2026-01-01' },
  { id: 'd2', filename: 'broken.pdf', status: 'FAILED', sizeBytes: 1, createdAt: '2026-01-01' },
];
const ANSWER = {
  answer: '24 days.',
  sources: [{ document: 'policy.pdf', page: 1, chunk: 1, score: 0.8 }],
  grounded: true,
  blocked: false,
  conversationId: 'c9',
};
const OLD = {
  id: 'c1',
  title: 'Old question',
  documentId: 'd1',
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-01T00:00:00Z',
};
const OLD_MESSAGES = [
  { id: 'm1', role: 'USER', content: 'Old question', sources: [], blocked: false },
  {
    id: 'm2',
    role: 'ASSISTANT',
    content: 'Old answer',
    sources: [{ document: 'notes.txt', page: null, chunk: 3, score: 0.7 }],
    blocked: false,
  },
];

/** reply(body) answers questions; it may return a promise. */
function stubBackend({ documents = DOCUMENTS, history = [], reply = () => ({ data: ANSWER }) } = {}) {
  const state = { history };
  const requests = stubNetwork(apiClient, async (config) => {
    if (config.method === 'post') {
      const body = JSON.parse(config.data);
      const result = await reply(body);
      if (!result.status && !body.conversationId) {
        const id = `c${9 + state.history.length}`;
        result.data = { ...result.data, conversationId: id };
        state.history = [{ ...OLD, id, title: body.question, documentId: null }, ...state.history];
      }
      return result;
    }
    if (config.url === '/api/documents') return { data: documents };
    if (config.url === '/api/chat/history') return { data: state.history };
    if (config.url === '/api/chat/history/c1') return { data: OLD_MESSAGES };
    const message = 'The conversation was not found.';
    return { status: 404, data: { code: 'CONVERSATION_NOT_FOUND', message } };
  });
  return {
    questions: () => requests.filter((r) => r.method === 'post').map((r) => JSON.parse(r.data)),
    messageLoads: () => requests.filter((r) => r.url.startsWith('/api/chat/history/')),
  };
}

const questionBox = () => screen.getByLabelText('Your question');
const conversation = () => within(screen.getByRole('region', { name: 'Conversation' }));
const pastConversations = () => within(screen.getByRole('navigation', { name: 'Past conversations' }));

function type(text) {
  fireEvent.change(questionBox(), { target: { value: text } });
}

function ask(text) {
  type(text);
  fireEvent.click(screen.getByRole('button', { name: 'Ask' }));
}

function deferred() {
  let resolve;
  const promise = new Promise((done) => {
    resolve = done;
  });
  return { promise, resolve };
}

beforeEach(() => {
  signIn();
});

afterEach(() => {
  apiClient.defaults.adapter = originalAdapter;
});

describe('asking', () => {
  it('shows the answer with its source and adds the conversation to the history', async () => {
    const backend = stubBackend();
    renderAt('/chat');
    expect(await screen.findByText('Your conversations will appear here.')).toBeInTheDocument();

    ask('  How many days?  ');

    expect(screen.getByText('Searching your documents…')).toBeInTheDocument();
    expect(await screen.findByText('24 days.')).toBeInTheDocument();
    expect(screen.getByText('policy.pdf, page 1')).toBeInTheDocument();
    expect(await pastConversations().findByText('How many days?')).toBeInTheDocument();
    expect(backend.questions()).toEqual([
      { question: 'How many days?', documentId: null, conversationId: null },
    ]);
    expect(backend.messageLoads()).toHaveLength(0);
  });

  it('continues the same conversation with a follow-up', async () => {
    const backend = stubBackend();
    renderAt('/chat');
    ask('First?');
    await screen.findByText('24 days.');

    ask('Second?');

    await waitFor(() => expect(screen.getAllByText('24 days.')).toHaveLength(2));
    expect(backend.questions()[1].conversationId).toBe('c9');
    expect(conversation().getByText('First?')).toBeInTheDocument();
  });

  it('searches only the chosen document and offers only ready ones', async () => {
    const backend = stubBackend();
    renderAt('/chat');
    await screen.findByRole('option', { name: 'policy.pdf' });
    expect(screen.queryByRole('option', { name: 'broken.pdf' })).not.toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Search in'), { target: { value: 'd1' } });
    ask('How many?');

    await screen.findByText('24 days.');
    expect(backend.questions()[0].documentId).toBe('d1');
  });

  it('shows no sources when nothing was found', async () => {
    const answer = 'I could not find this in your documents.';
    stubBackend({ reply: () => ({ data: { ...ANSWER, answer, sources: [], grounded: false } }) });
    renderAt('/chat');
    ask('Unknown?');

    expect(await screen.findByText(answer)).toBeInTheDocument();
    expect(screen.queryByText('Source')).not.toBeInTheDocument();
  });

  it('gives the question back when there is no answer', async () => {
    const data = { code: 'RATE_LIMITED', message: 'Please wait a minute and try again.' };
    stubBackend({ reply: () => ({ status: 429, data }) });
    renderAt('/chat');
    ask('How many days?');

    expect(await screen.findByRole('alert')).toHaveTextContent(data.message);
    expect(questionBox()).toHaveValue('How many days?');
    expect(conversation().queryByText('How many days?')).not.toBeInTheDocument();
  });

  it('refuses empty and overlong questions', () => {
    stubBackend();
    renderAt('/chat');
    const button = screen.getByRole('button', { name: 'Ask' });

    expect(button).toBeDisabled();
    type('   ');
    expect(button).toBeDisabled();
    type('x'.repeat(1000));
    expect(button).toBeEnabled();
    type('x'.repeat(1001));
    expect(button).toBeDisabled();
    expect(questionBox()).toBeInvalid();
  });

  it('sends with Enter, but not with Shift+Enter or while composing', async () => {
    const backend = stubBackend();
    renderAt('/chat');
    type('Question?');

    fireEvent.keyDown(questionBox(), { key: 'Enter', shiftKey: true });
    fireEvent.keyDown(questionBox(), { key: 'Enter', isComposing: true });
    expect(backend.questions()).toHaveLength(0);
    fireEvent.keyDown(questionBox(), { key: 'Enter' });

    expect(await screen.findByText('24 days.')).toBeInTheDocument();
    expect(backend.questions()).toHaveLength(1);
  });

  it('points to the documents page when no document is ready', async () => {
    stubBackend({ documents: [] });
    renderAt('/chat');

    expect(await screen.findByRole('link', { name: 'Go to documents' })).toBeInTheDocument();
  });
});

describe('history', () => {
  it('opens a past conversation and continues it with its document', async () => {
    const backend = stubBackend({ history: [OLD] });
    renderAt('/chat');
    fireEvent.click(await screen.findByRole('link', { name: /Old question/ }));

    expect(await screen.findByText('Old answer')).toBeInTheDocument();
    expect(screen.getByText('notes.txt, section 3')).toBeInTheDocument();
    await waitFor(() => expect(screen.getByLabelText('Search in')).toHaveValue('d1'));
    ask('More?');

    await screen.findByText('24 days.');
    expect(backend.questions()[0]).toEqual({
      question: 'More?',
      documentId: 'd1',
      conversationId: 'c1',
    });
  });

  it('starts over with a new conversation', async () => {
    const backend = stubBackend();
    renderAt('/chat');
    ask('First?');
    await screen.findByText('24 days.');

    fireEvent.click(screen.getByRole('link', { name: 'New conversation' }));

    expect(screen.queryByText('24 days.')).not.toBeInTheDocument();
    ask('Other?');
    await screen.findByText('24 days.');
    expect(backend.questions()[1].conversationId).toBeNull();
  });

  it('keeps a late answer out of another conversation', async () => {
    const late = deferred();
    stubBackend({ history: [OLD], reply: () => late.promise });
    renderAt('/chat');
    const link = await screen.findByRole('link', { name: /Old question/ });
    ask('Slow?');
    fireEvent.click(link);
    await screen.findByText('Old answer');

    await act(async () => late.resolve({ data: ANSWER }));

    expect(await pastConversations().findByText('Slow?')).toBeInTheDocument();
    expect(screen.getByText('Old answer')).toBeInTheDocument();
    expect(screen.queryByText('24 days.')).not.toBeInTheDocument();
  });

  it('explains when a conversation does not exist', async () => {
    stubBackend();
    renderAt('/chat/unknown');

    expect(await screen.findByRole('alert')).toHaveTextContent('The conversation was not found.');
    expect(screen.getByRole('link', { name: 'Start a new conversation' })).toBeInTheDocument();
  });
});

it('asks guests to log in', () => {
  sessionStorage.clear();
  renderAt('/chat');

  expect(screen.getByRole('heading', { name: 'Log in' })).toBeInTheDocument();
});
