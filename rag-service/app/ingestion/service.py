"""The ingestion pipeline: parse, chunk, embed, store."""

import logging
import time
from collections.abc import Callable
from http import HTTPStatus
from uuid import UUID

from app.core.config import Settings
from app.core.errors import ServiceError
from app.ingestion.chunker import split
from app.ingestion.embedder import Embedder
from app.ingestion.parser import parse
from app.vectorstore.store import ChunkStore

logger = logging.getLogger("documind.ingestion")


class IngestionService:
    def __init__(self, settings: Settings, embedder: Embedder, store: ChunkStore) -> None:
        self.max_file_bytes = settings.max_file_bytes
        self._settings = settings
        self._embedder = embedder
        self._store = store

    def ingest(
        self,
        content: bytes,
        content_type: str | None,
        filename: str,
        document_id: UUID,
        user_id: UUID,
        is_cancelled: Callable[[], bool] = lambda: False,
    ) -> int:
        """Stores the document and returns its number of chunks."""
        started = time.monotonic()
        if len(content) > self.max_file_bytes:
            raise ServiceError(
                HTTPStatus.REQUEST_ENTITY_TOO_LARGE, "FILE_TOO_LARGE", "The file is too large."
            )
        chunks = split(
            parse(content, content_type),
            self._settings.chunk_size_tokens,
            self._settings.chunk_overlap_tokens,
            self._embedder.count_tokens,
        )

        vectors: list[list[float]] = []
        for start in range(0, len(chunks), self._embedder.batch_size):
            _stop_if(is_cancelled)
            if time.monotonic() - started > self._settings.ingest_timeout_seconds:
                raise ServiceError(
                    HTTPStatus.GATEWAY_TIMEOUT,
                    "INGESTION_TIMEOUT",
                    "The document took too long to process. Try a smaller file.",
                )
            batch = chunks[start : start + self._embedder.batch_size]
            vectors += self._embedder.embed([chunk.text for chunk in batch])

        _stop_if(is_cancelled)
        self._store.replace_document(document_id, user_id, filename, chunks, vectors)
        logger.info(
            "Ingested document %s: %d chunks in %.1f s",
            document_id,
            len(chunks),
            time.monotonic() - started,
        )
        return len(chunks)

    def delete(self, document_id: UUID, user_id: UUID) -> None:
        self._store.delete_document(document_id, user_id)
        logger.info("Deleted chunks of document %s", document_id)


def _stop_if(is_cancelled: Callable[[], bool]) -> None:
    if is_cancelled():
        logger.warning("Ingestion stopped: the caller disconnected")
        raise ServiceError(
            HTTPStatus.SERVICE_UNAVAILABLE, "INGESTION_CANCELLED", "The upload was cancelled."
        )
