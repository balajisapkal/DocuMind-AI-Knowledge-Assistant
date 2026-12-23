"""Agent 2: writes an answer from the evidence and checks it against that evidence."""

import json
import logging
from dataclasses import dataclass

from pydantic import BaseModel, Field

from app.agents.prompts import load_prompt
from app.agents.retriever import Retrieval
from app.llm.client import LlmClient
from app.vectorstore.store import FoundChunk

logger = logging.getLogger("documind.answerer")


class Draft(BaseModel):
    answer: str = ""
    citations: list[int] = Field(default_factory=list)


class Verdict(BaseModel):
    supported: bool


@dataclass(frozen=True)
class GroundedAnswer:
    text: str
    sources: list[FoundChunk]  # the cited chunks; never empty


class AnswerAgent:
    """Has no tools: it sees only the question and the chunks it is given."""

    def __init__(self, llm: LlmClient) -> None:
        self._llm = llm
        self._draft_prompt = load_prompt("answer_agent")
        self._check_prompt = load_prompt("answer_agent_check")

    def answer(self, question: str, retrieval: Retrieval) -> GroundedAnswer | None:
        """Returns None if the chunks do not contain a supported answer."""
        # The search query tells what a follow-up question such as "And paternity?" refers to.
        request = {"question": question, "search_query": retrieval.query}
        passages = dict(enumerate(retrieval.chunks, start=1))

        draft = self._llm.complete_json(self._draft_prompt, _to_json(request, passages), Draft)
        text = draft.answer.strip()
        # Only passages that were really supplied count as sources.
        cited = {number: passages[number] for number in draft.citations if number in passages}
        if not text or not cited:
            logger.info("No answer in the supplied passages")
            return None

        # Checked against the cited passages only, so the citations are verified as well.
        verdict = self._llm.complete_json(
            self._check_prompt, _to_json(request | {"answer": text}, cited), Verdict
        )
        if not verdict.supported:
            logger.info("Answer rejected: not supported by its sources")
            return None
        return GroundedAnswer(text, list(cited.values()))


def _to_json(request: dict[str, str], passages: dict[int, FoundChunk]) -> str:
    # JSON keeps document text clearly separated from the instructions.
    numbered = [
        {"number": number, "document": chunk.filename, "page": chunk.page, "text": chunk.text}
        for number, chunk in passages.items()
    ]
    return json.dumps(request | {"passages": numbered}, ensure_ascii=False)
