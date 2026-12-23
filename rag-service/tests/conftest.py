import hashlib
from collections.abc import Iterator
from http import HTTPStatus
from io import BytesIO
from pathlib import Path

import pytest
from fastapi import Depends, FastAPI
from fastapi.testclient import TestClient
from fpdf import FPDF

from app.core.config import Settings
from app.core.errors import ServiceError
from app.core.security import require_internal_key
from app.llm.client import LlmClient
from app.main import create_app

INTERNAL_KEY = "test-internal-key-123"


SAMPLE_PDF = Path(__file__).resolve().parents[2] / "samples" / "Acme_Leave_Policy.pdf"


class FakeEmbedder:
    """Counts words as tokens and derives a repeatable vector from the text."""

    batch_size = 4

    def count_tokens(self, text: str) -> int:
        return len(text.split())

    def embed(self, texts: list[str]) -> list[list[float]]:
        return [[b / 255 for b in hashlib.sha256(t.encode()).digest()[:8]] for t in texts]


class FakeLlm(LlmClient):
    """Gives prepared replies and records what it was sent."""

    def __init__(self, *replies: str) -> None:
        super().__init__(None)
        self.replies = list(replies)
        self.calls: list[tuple[str, str]] = []

    def complete(self, system: str, user: str) -> str:
        self.calls.append((system, user))
        return self.replies.pop(0)


def make_pdf(*pages: str, password: str | None = None) -> bytes:
    pdf = FPDF()
    pdf.set_font("Helvetica", size=11)
    for text in pages:
        pdf.add_page()
        if text:
            pdf.multi_cell(0, 6, text)
    if password:
        pdf.set_encryption(owner_password=password, user_password=password)
    output = BytesIO()
    pdf.output(output)
    return output.getvalue()


@pytest.fixture
def settings(tmp_path: Path) -> Settings:
    return Settings(
        _env_file=None,
        rag_internal_api_key=INTERNAL_KEY,
        chroma_host=None,
        chroma_path=tmp_path / "chroma",
        gemini_api_key=None,
        openai_api_key=None,
        groq_api_key=None,
    )


@pytest.fixture
def app(settings: Settings) -> FastAPI:
    """The real app plus small routes that trigger each kind of failure."""
    app = create_app(settings, FakeEmbedder())

    @app.get("/test/protected", dependencies=[Depends(require_internal_key)])
    def protected() -> dict[str, bool]:
        return {"allowed": True}

    @app.get("/test/number")
    def number(value: int) -> int:
        return value

    @app.get("/test/expected-failure")
    def expected_failure() -> None:
        raise ServiceError(HTTPStatus.SERVICE_UNAVAILABLE, "LLM_UNAVAILABLE", "Try again later.")

    @app.get("/test/crash")
    def crash() -> None:
        raise RuntimeError("secret internal detail")

    return app


@pytest.fixture
def client(app: FastAPI) -> Iterator[TestClient]:
    with TestClient(app, raise_server_exceptions=False) as test_client:
        yield test_client
