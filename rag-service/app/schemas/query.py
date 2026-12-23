from typing import Annotated
from uuid import UUID

from pydantic import Field, StringConstraints

from app.schemas.base import CamelModel
from app.schemas.chat import ChatTurn

Question = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=1000)]


class QueryRequest(CamelModel):
    question: Question
    user_id: UUID
    document_id: UUID | None = None
    chat_history: list[ChatTurn] = Field(default_factory=list, max_length=100)


class Source(CamelModel):
    document_id: UUID
    document: str
    page: int | None
    chunk: int
    score: float


class QueryResponse(CamelModel):
    answer: str
    sources: list[Source]
    grounded: bool
    blocked: bool
    reason: str | None = None
