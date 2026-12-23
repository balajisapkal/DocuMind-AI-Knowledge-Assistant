import { useEffect, useRef } from 'react';
import { Link } from 'react-router-dom';
import useConversation from '../hooks/useConversation.js';
import useDocuments from '../hooks/useDocuments.js';
import ChatMessage from './ChatMessage.jsx';
import QuestionForm from './QuestionForm.jsx';

export default function Conversation({ initialId, lastDocumentId, onAnswered, onCreated }) {
  const { messages, loadError, pendingQuestion, ask } = useConversation({
    initialId,
    onAnswered,
    onCreated,
  });
  const { documents, error: documentsError } = useDocuments();
  const ready = documents?.filter(({ status }) => status === 'READY') ?? [];
  const scrollArea = useRef(null);

  useEffect(() => {
    const area = scrollArea.current;
    if (area) area.scrollTop = area.scrollHeight;
  }, [messages, pendingQuestion]);

  if (loadError) {
    return (
      <div role="alert" className="rounded-md bg-red-50 px-4 py-3 text-red-800">
        <p>{loadError.message}</p>
        <Link to="/chat" className="mt-1 inline-block underline">
          Start a new conversation
        </Link>
      </div>
    );
  }
  if (!messages) return <p className="text-slate-600">Loading conversation…</p>;

  const isEmpty = messages.length === 0 && !pendingQuestion;
  return (
    <div>
      <div
        ref={scrollArea}
        role="region"
        aria-label="Conversation"
        tabIndex={0}
        className="h-[calc(100dvh-24rem)] min-h-56 overflow-y-auto rounded-md border border-slate-200 bg-slate-100 p-4"
      >
        {isEmpty && (
          <p className="text-slate-600">
            Ask a question about your documents. Answers name the document and page they come from.
          </p>
        )}
        <ul className="space-y-4" aria-live="polite">
          {messages.map((message, index) => (
            // Messages are only ever added at the end.
            <ChatMessage key={index} {...message} />
          ))}
          {pendingQuestion && <ChatMessage role="USER" content={pendingQuestion} />}
        </ul>
        <p role="status" className="mt-4 text-slate-600">
          {pendingQuestion ? 'Searching your documents…' : ''}
        </p>
      </div>

      {documentsError && (
        <p role="alert" className="mt-4 text-red-700">
          Your documents could not be listed. You can still ask about all of them.
        </p>
      )}
      {documents && ready.length === 0 && (
        <p className="mt-4 rounded-md bg-amber-50 px-4 py-3 text-amber-900">
          None of your documents is ready for questions yet.{' '}
          <Link to="/" className="underline">
            Go to documents
          </Link>
        </p>
      )}
      <QuestionForm documents={ready} lastDocumentId={lastDocumentId} onAsk={ask} />
    </div>
  );
}
