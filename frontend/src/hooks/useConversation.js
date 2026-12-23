import { useEffect, useRef, useState } from 'react';
import { askQuestion, listMessages } from '../api/chat.js';

/**
 * The messages of one conversation. Mount it again (with a key) to show another one.
 *
 * @param initialId the conversation to load, or undefined to start one
 * @param onAnswered called after every answer, even if the user has moved on
 * @param onCreated called with the ID of a conversation started here, if it is still shown
 */
export default function useConversation({ initialId, onAnswered, onCreated }) {
  const [conversationId, setConversationId] = useState(initialId ?? null);
  const [messages, setMessages] = useState(initialId ? null : []);
  const [loadError, setLoadError] = useState(null);
  const [pendingQuestion, setPendingQuestion] = useState(null);
  const shown = useRef(false);

  useEffect(() => {
    shown.current = true;
    return () => {
      shown.current = false;
    };
  }, []);

  // A conversation started here is not loaded: its messages are already on the page.
  const [idToLoad] = useState(initialId);
  useEffect(() => {
    if (!idToLoad) return undefined;
    const controller = new AbortController();
    listMessages(idToLoad, controller.signal)
      .then((loaded) => {
        if (!controller.signal.aborted) setMessages(loaded);
      })
      .catch((failure) => {
        if (!controller.signal.aborted) setLoadError(failure);
      });
    return () => controller.abort();
  }, [idToLoad]);

  /** Rejects if there is no answer; the question is then not part of the conversation. */
  async function ask(question, documentId) {
    setPendingQuestion(question);
    try {
      const reply = await askQuestion({ question, documentId, conversationId });
      onAnswered();
      if (!shown.current) return;
      setMessages((current) => [
        ...current,
        { role: 'USER', content: question },
        { role: 'ASSISTANT', content: reply.answer, sources: reply.sources },
      ]);
      if (!conversationId) {
        setConversationId(reply.conversationId);
        onCreated(reply.conversationId);
      }
    } finally {
      setPendingQuestion(null);
    }
  }

  return { messages, loadError, pendingQuestion, ask };
}
