"""Uses the real model. Run with: pytest -m model"""

import pytest

from app.core.config import Settings
from app.ingestion.chunker import split
from app.ingestion.embedder import SentenceTransformerEmbedder
from app.ingestion.parser import PDF, Page, parse
from tests.conftest import SAMPLE_PDF

pytestmark = pytest.mark.model


@pytest.fixture(scope="module")
def embedder() -> SentenceTransformerEmbedder:
    return SentenceTransformerEmbedder(
        Settings.model_fields["embedding_model"].default, batch_size=16
    )


def similarity(a: list[float], b: list[float]) -> float:
    return sum(x * y for x, y in zip(a, b, strict=True))


def test_no_chunk_exceeds_what_the_model_can_read(embedder: SentenceTransformerEmbedder) -> None:
    text = "Employees may request antidisestablishmentarian leave, e.g. 7 days. " * 200

    chunks = split([Page(text, 1)], 500, 50, embedder.count_tokens)

    assert len(chunks) > 1
    limit = embedder._model.max_seq_length
    assert all(len(embedder._model.tokenizer(c.text)["input_ids"]) <= limit for c in chunks)


def test_question_is_closest_to_the_right_page(embedder: SentenceTransformerEmbedder) -> None:
    question, first, second = embedder.embed(
        ["How long is maternity leave?", *(p.text for p in parse(SAMPLE_PDF.read_bytes(), PDF))]
    )

    assert similarity(question, second) > similarity(question, first)
