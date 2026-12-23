import { useId, useState } from 'react';

const MAX_LENGTH = 1000;

/** onAsk(question, documentId) rejects with an error whose message can be shown. */
export default function QuestionForm({ documents, lastDocumentId, onAsk }) {
  const id = useId();
  const [question, setQuestion] = useState('');
  // null until the user chooses; the document of the last question is used until then.
  const [chosen, setChosen] = useState(null);
  const [asking, setAsking] = useState(false);
  const [error, setError] = useState(null);

  const wanted = chosen ?? lastDocumentId ?? '';
  const documentId = documents.some((document) => document.id === wanted) ? wanted : '';
  const tooLong = question.length > MAX_LENGTH;
  const canSend = !asking && !tooLong && question.trim() !== '';

  async function send() {
    if (!canSend) return;
    setAsking(true);
    setError(null);
    setQuestion('');
    try {
      await onAsk(question.trim(), documentId || null);
    } catch (failure) {
      // Give the question back, so that it can be sent again.
      setQuestion(question);
      setError(failure.message);
    } finally {
      setAsking(false);
    }
  }

  function handleKeyDown(event) {
    // While composing, for example in Hindi or Japanese, Enter confirms the word.
    if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault();
      send();
    }
  }

  return (
    <form
      className="mt-4"
      onSubmit={(event) => {
        event.preventDefault();
        send();
      }}
    >
      {error && (
        <p role="alert" className="mb-4 rounded-md bg-red-50 px-4 py-3 text-red-800">
          {error}
        </p>
      )}
      <div className="mb-3 flex flex-wrap items-center gap-x-3 gap-y-1">
        <label htmlFor={`${id}-document`} className="text-sm font-medium">
          Search in
        </label>
        <select
          id={`${id}-document`}
          value={documentId}
          onChange={(event) => setChosen(event.target.value)}
          className="max-w-full min-w-0 rounded-md border border-slate-400 bg-white px-2 py-1"
        >
          <option value="">All documents</option>
          {documents.map((document) => (
            <option key={document.id} value={document.id}>
              {document.filename}
            </option>
          ))}
        </select>
      </div>
      <label htmlFor={`${id}-question`} className="block text-sm font-medium">
        Your question
      </label>
      <div className="mt-1 flex items-end gap-3">
        <textarea
          id={`${id}-question`}
          rows={2}
          value={question}
          readOnly={asking}
          onChange={(event) => setQuestion(event.target.value)}
          onKeyDown={handleKeyDown}
          aria-invalid={tooLong}
          aria-describedby={`${id}-length`}
          className="min-w-0 flex-1 rounded-md border border-slate-400 bg-white px-3 py-2 aria-invalid:border-red-700"
        />
        <button
          type="submit"
          disabled={!canSend}
          className="rounded-md bg-teal-800 px-4 py-2 text-white hover:bg-teal-900 disabled:opacity-60"
        >
          Ask
        </button>
      </div>
      <p
        id={`${id}-length`}
        className={`mt-1 text-sm ${tooLong ? 'text-red-700' : 'text-slate-600'}`}
      >
        {question.length} of {MAX_LENGTH} characters
      </p>
    </form>
  );
}
