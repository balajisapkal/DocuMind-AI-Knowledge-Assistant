"""The Retriever Agent's tools.

An instance belongs to one user. Neither the agent nor the LLM can pass a user ID, so no
prompt can make a search reach another user's documents.
"""

from uuid import UUID

from app.ingestion.embedder import Embedder
from app.vectorstore.store import ChunkStore, FoundChunk


class DocumentTools:
    def __init__(self, store: ChunkStore, embedder: Embedder, user_id: UUID) -> None:
        self._store = store
        self._embedder = embedder
        self._user_id = user_id

    def search_documents(self, query: str, document_id: UUID | None, k: int) -> list[FoundChunk]:
        """The k most similar chunks, best first."""
        [vector] = self._embedder.embed([query])
        return self._store.search(vector, self._user_id, document_id, k)

    def list_documents(self) -> list[str]:
        return self._store.list_filenames(self._user_id)
