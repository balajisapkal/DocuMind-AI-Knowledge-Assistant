function describe({ document, page, chunk }) {
  if (page) return `${document}, page ${page}`;
  // TXT files have no pages.
  return chunk ? `${document}, section ${chunk}` : document;
}

export default function ChatMessage({ role, content, sources = [] }) {
  const fromUser = role === 'USER';

  return (
    <li className={fromUser ? 'ml-auto max-w-[85%]' : 'mr-auto max-w-[85%]'}>
      <div
        className={`rounded-md px-4 py-3 ${
          fromUser ? 'bg-teal-800 text-white' : 'border border-slate-200 bg-white'
        }`}
      >
        <span className="sr-only">{fromUser ? 'You: ' : 'DocuMind: '}</span>
        <p className="break-words whitespace-pre-line">{content}</p>
        {sources.length > 0 && (
          <div className="mt-3 border-t border-slate-200 pt-2 text-sm text-slate-700">
            <p className="font-medium">{sources.length === 1 ? 'Source' : 'Sources'}</p>
            <ul>
              {sources.map((source, index) => (
                // Two documents can have the same name; the list never changes.
                <li key={index} className="break-words">
                  {describe(source)}
                </li>
              ))}
            </ul>
          </div>
        )}
      </div>
    </li>
  );
}
