"""Answers one question: input guardrails, agents, output guardrails."""

import logging

from app.agents.answerer import AnswerAgent, GroundedAnswer
from app.agents.prompts import load_all_prompts
from app.agents.retriever import RetrieverAgent
from app.core.config import Settings
from app.graph.flow import build_flow
from app.guardrails.input import REFUSAL, find_block_reason
from app.guardrails.output import NOT_FOUND, OutputGuard
from app.schemas.query import QueryRequest, QueryResponse, Source
from app.vectorstore.store import FoundChunk

logger = logging.getLogger("documind.query")


class QueryService:
    def __init__(
        self, settings: Settings, retriever: RetrieverAgent, answerer: AnswerAgent
    ) -> None:
        self._flow = build_flow(retriever, answerer)
        keys = (
            settings.rag_internal_api_key,
            settings.gemini_api_key,
            settings.openai_api_key,
            settings.groq_api_key,
        )
        self._guard = OutputGuard(
            settings.max_answer_length,
            load_all_prompts(),
            [key.get_secret_value() for key in keys if key],
        )

    def ask(self, request: QueryRequest) -> QueryResponse:
        reason = find_block_reason(request.question)
        if reason:
            logger.info("Question blocked: %s", reason)
            return QueryResponse(
                answer=REFUSAL, sources=[], grounded=False, blocked=True, reason=reason
            )

        state = self._flow.invoke(
            {
                "question": request.question,
                "user_id": request.user_id,
                "document_id": request.document_id,
                "history": request.chat_history,
            }
        )
        answer: GroundedAnswer | None = state.get("answer")
        if answer and self._guard.is_leaking(answer.text):
            logger.warning("Answer withheld: it contained internal text")
            answer = None
        if answer is None:
            return QueryResponse(answer=NOT_FOUND, sources=[], grounded=False, blocked=False)
        return QueryResponse(
            answer=self._guard.shorten(answer.text),
            sources=_to_sources(answer.sources),
            grounded=True,
            blocked=False,
        )


def _to_sources(chunks: list[FoundChunk]) -> list[Source]:
    """Best first, and each page of a document only once."""
    sources: dict[tuple, Source] = {}
    for chunk in sorted(chunks, key=lambda c: c.score, reverse=True):
        place = (chunk.document_id, chunk.page if chunk.page is not None else f"#{chunk.index}")
        sources.setdefault(
            place,
            Source(
                document_id=chunk.document_id,
                document=chunk.filename,
                page=chunk.page,
                chunk=chunk.index,
                score=round(chunk.score, 2),
            ),
        )
    return list(sources.values())
