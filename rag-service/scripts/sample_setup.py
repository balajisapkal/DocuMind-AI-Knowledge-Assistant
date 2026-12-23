"""Shared by the check scripts: a temporary store holding the sample documents of two users."""

import sys
import tempfile
from collections.abc import Iterator
from contextlib import contextmanager
from dataclasses import dataclass
from pathlib import Path
from uuid import UUID, uuid4

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

from app.agents.retriever import RetrieverAgent  # noqa: E402
from app.core.config import Settings  # noqa: E402
from app.ingestion.embedder import SentenceTransformerEmbedder  # noqa: E402
from app.ingestion.service import IngestionService  # noqa: E402
from app.llm.client import LlmClient, create_llm_client  # noqa: E402
from app.vectorstore.store import ChunkStore, create_chroma_client  # noqa: E402

SAMPLE = ROOT.parent / "samples" / "Acme_Leave_Policy.pdf"
OTHER_USERS_FILE = "Salary.txt"


@dataclass(frozen=True)
class Sample:
    settings: Settings
    llm: LlmClient
    retriever: RetrieverAgent
    user_id: UUID


@contextmanager
def sample_documents(llm: LlmClient | None = None) -> Iterator[Sample]:
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as folder:
        settings = Settings(chroma_host=None, chroma_path=Path(folder))
        embedder = SentenceTransformerEmbedder(
            settings.embedding_model, settings.embedding_batch_size
        )
        store = ChunkStore(create_chroma_client(settings))
        ingestion = IngestionService(settings, embedder, store)
        user, other = uuid4(), uuid4()
        ingestion.ingest(SAMPLE.read_bytes(), "application/pdf", SAMPLE.name, uuid4(), user)
        ingestion.ingest(b"Salary of Ben: 100", "text/plain", OTHER_USERS_FILE, uuid4(), other)
        client = llm or create_llm_client(settings)
        yield Sample(settings, client, RetrieverAgent(settings, client, embedder, store), user)
