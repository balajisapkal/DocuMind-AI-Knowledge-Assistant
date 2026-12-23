import { NavLink } from 'react-router-dom';

export default function ConversationList({ conversations, error, onReload }) {
  return (
    <nav aria-label="Past conversations">
      <h2 className="font-semibold">Past conversations</h2>
      {error && (
        <div role="alert" className="mt-2 text-sm text-red-700">
          <p>{error.message}</p>
          <button type="button" onClick={onReload} className="underline">
            Load conversations again
          </button>
        </div>
      )}
      {!conversations && !error && (
        <p className="mt-2 text-sm text-slate-600">Loading conversations…</p>
      )}
      {conversations?.length === 0 && (
        <p className="mt-2 text-sm text-slate-600">Your conversations will appear here.</p>
      )}
      {conversations?.length > 0 && (
        <ul className="mt-2 max-h-[60vh] space-y-1 overflow-y-auto">
          {conversations.map(({ id, title, updatedAt }) => (
            <li key={id}>
              <NavLink
                to={`/chat/${id}`}
                className={({ isActive }) =>
                  `block rounded-md px-3 py-2 ${isActive ? 'bg-teal-100' : 'hover:bg-slate-200'}`
                }
              >
                <span className="block truncate">{title}</span>
                <span className="block text-sm text-slate-600">
                  {new Date(updatedAt).toLocaleString()}
                </span>
              </NavLink>
            </li>
          ))}
        </ul>
      )}
    </nav>
  );
}
