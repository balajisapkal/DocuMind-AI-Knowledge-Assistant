"""Chunk storage in ChromaDB. Every operation is limited to one user."""

from dataclasses import dataclass
from uuid import UUID

import chromadb
from chromadb.api import ClientAPI
from chromadb.config import Settings as ChromaSettings

from app.core.config import Settings
from app.ingestion.chunker import Chunk

COLLECTION = "document_chunks"


@dataclass(frozen=True)
class FoundChunk:
    text: str
    document_id: UUID
    filename: str
    page: int | None
    index: int
    score: float  # cosine similarity; 1 means same direction


def create_chroma_client(settings: Settings) -> ClientAPI:
    options = ChromaSettings(anonymized_telemetry=False)
    if settings.chroma_host:
        return chromadb.HttpClient(
            host=settings.chroma_host, port=settings.chroma_port, settings=options
        )
    settings.chroma_path.mkdir(parents=True, exist_ok=True)
    return chromadb.PersistentClient(path=str(settings.chroma_path), settings=options)


class ChunkStore:
    def __init__(self, client: ClientAPI) -> None:
        self._max_batch = client.get_max_batch_size()
        self._collection = client.get_or_create_collection(
            COLLECTION,
            embedding_function=None,
            configuration={"hnsw": {"space": "cosine"}},
        )

    def replace_document(
        self,
        document_id: UUID,
        user_id: UUID,
        filename: str,
        chunks: list[Chunk],
        vectors: list[list[float]],
    ) -> None:
        """Stores all chunks or, if anything fails, none."""
        self.delete_document(document_id, user_id)
        try:
            for start in range(0, len(chunks), self._max_batch):
                batch = chunks[start : start + self._max_batch]
                self._collection.add(
                    ids=[f"{document_id}:{chunk.index}" for chunk in batch],
                    embeddings=vectors[start : start + self._max_batch],
                    documents=[chunk.text for chunk in batch],
                    metadatas=[_metadata(chunk, document_id, user_id, filename) for chunk in batch],
                )
        except Exception:
            self.delete_document(document_id, user_id)
            raise

    def delete_document(self, document_id: UUID, user_id: UUID) -> None:
        self._collection.delete(where=_owned(document_id, user_id))

    def search(
        self, vector: list[float], user_id: UUID, document_id: UUID | None, k: int
    ) -> list[FoundChunk]:
        """The k most similar chunks of this user, best first."""
        where = _owned(document_id, user_id) if document_id else {"userId": str(user_id)}
        result = self._collection.query(
            query_embeddings=[vector],
            n_results=k,
            where=where,
            include=["documents", "metadatas", "distances"],
        )
        return [
            FoundChunk(
                text=text,
                document_id=UUID(metadata["documentId"]),
                filename=metadata["filename"],
                page=metadata.get("page"),
                index=metadata["chunkIndex"],
                score=1 - distance,
            )
            for text, metadata, distance in zip(
                result["documents"][0],
                result["metadatas"][0],
                result["distances"][0],
                strict=True,
            )
        ]

    def list_filenames(self, user_id: UUID) -> list[str]:
        # Every document has exactly one chunk with index 1.
        first_chunks = self._collection.get(
            where={"$and": [{"userId": str(user_id)}, {"chunkIndex": 1}]}, include=["metadatas"]
        )
        return sorted(metadata["filename"] for metadata in first_chunks["metadatas"])

    def count(self, document_id: UUID, user_id: UUID) -> int:
        return len(self._collection.get(where=_owned(document_id, user_id), include=[])["ids"])


def _owned(document_id: UUID, user_id: UUID) -> dict:
    return {"$and": [{"documentId": str(document_id)}, {"userId": str(user_id)}]}


def _metadata(
    chunk: Chunk, document_id: UUID, user_id: UUID, filename: str
) -> dict[str, str | int]:
    metadata: dict[str, str | int] = {
        "documentId": str(document_id),
        "userId": str(user_id),
        "filename": filename,
        "chunkIndex": chunk.index,
    }
    # ChromaDB does not accept null values.
    if chunk.page is not None:
        metadata["page"] = chunk.page
    return metadata
