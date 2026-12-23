from typing import Literal

from app.schemas.base import CamelModel


class ChatTurn(CamelModel):
    """One earlier message of the conversation."""

    role: Literal["user", "assistant"]
    content: str
