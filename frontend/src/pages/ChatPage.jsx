import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import Conversation from '../components/Conversation.jsx';
import ConversationList from '../components/ConversationList.jsx';
import useConversations from '../hooks/useConversations.js';

export default function ChatPage() {
  const { conversationId } = useParams();
  const location = useLocation();
  const navigate = useNavigate();
  const { conversations, error, reload } = useConversations();

  // Every address shows a fresh view, except when a new conversation receives its own address:
  // that view stays, because it already holds the messages.
  const view = location.state?.view ?? conversationId ?? location.key;
  const current = conversations?.find(({ id }) => id === conversationId);

  return (
    <section>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <h1 className="text-2xl font-semibold">Chat</h1>
        <Link to="/chat" className="text-teal-800 underline">
          New conversation
        </Link>
      </div>
      <div className="mt-6 grid gap-8 md:grid-cols-[minmax(0,1fr)_16rem]">
        <Conversation
          key={view}
          initialId={conversationId}
          lastDocumentId={current?.documentId}
          onAnswered={reload}
          onCreated={(id) => navigate(`/chat/${id}`, { replace: true, state: { view } })}
        />
        <ConversationList conversations={conversations} error={error} onReload={reload} />
      </div>
    </section>
  );
}
