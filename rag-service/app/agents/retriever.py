"""Agent 1: finds the best evidence for a question."""

import json
import logging
from dataclasses import dataclass
from uuid import UUID

from app.agents.prompts import load_prompt
from app.agents.tools import DocumentTools
from app.core.config import Settings
from app.ingestion.embedder import Embedder
from app.llm.client import LlmClient
from app.schemas.chat import ChatTurn
from app.vectorstore.store import ChunkStore, FoundChunk

logger = logging.getLogger("documind.retriever")

MAX_QUERY_LENGTH = 300
MAX_TURN_LENGTH = 500
MAX_LISTED_DOCUMENTS = 50


@dataclass(frozen=True)
class Retrieval:
    query: str
    chunks: list[FoundChunk]  # best first; empty means "no relevant context"


class RetrieverAgent:
    def __init__(
        self, settings: Settings, llm: LlmClient, embedder: Embedder, store: ChunkStore
    ) -> None:
        self._settings = settings
        self._llm = llm
        self._embedder = embedder
        self._store = store
        self._prompt = load_prompt("retriever_agent")

    def retrieve(
        self,
        question: str,
        user_id: UUID,
        document_id: UUID | None = None,
        history: list[ChatTurn] | None = None,
    ) -> Retrieval:
        """Searches once and, if nothing is relevant enough, once more with other words."""
        tools = DocumentTools(self._store, self._embedder, user_id)
        filenames = tools.list_documents()
        if not filenames:
            return Retrieval(question, [])

        request = {
            "question": question,
            "conversation": self._recent(history or []),
            "document_names": filenames[:MAX_LISTED_DOCUMENTS],
        }
        query = self._write_query(request, fallback=question)
        chunks = self._search(tools, query, document_id)
        if not chunks:
            retry = self._write_query(request | {"failed_query": query}, fallback=question)
            if retry.casefold() != query.casefold():
                query = retry
                chunks = self._search(tools, query, document_id)

        # Counts and scores only: questions can contain personal data.
        logger.info(
            "Found %d relevant chunks, best score %s",
            len(chunks),
            f"{chunks[0].score:.2f}" if chunks else "-",
        )
        return Retrieval(query, chunks)

    def _recent(self, history: list[ChatTurn]) -> list[dict[str, str]]:
        limit = self._settings.history_messages
        return [
            {"role": turn.role, "content": turn.content[:MAX_TURN_LENGTH]}
            for turn in history[-limit:]
        ]

    def _write_query(self, request: dict, fallback: str) -> str:
        # JSON keeps user text and file names clearly separated from the instructions.
        reply = self._llm.complete(self._prompt, json.dumps(request, ensure_ascii=False))
        lines = [line.strip().strip("\"'`").strip() for line in reply.splitlines()]
        query = next((line for line in lines if line), "")
        return query[:MAX_QUERY_LENGTH] or fallback

    def _search(
        self, tools: DocumentTools, query: str, document_id: UUID | None
    ) -> list[FoundChunk]:
        found = tools.search_documents(query, document_id, self._settings.retrieval_top_k)
        return [chunk for chunk in found if chunk.score >= self._settings.min_score]
