from uuid import uuid4

import pytest

from app.core.config import Settings
from app.ingestion.chunker import Chunk
from app.vectorstore.store import ChunkStore, create_chroma_client

USER = uuid4()
OTHER_USER = uuid4()


@pytest.fixture
def store(settings: Settings) -> ChunkStore:
    return ChunkStore(create_chroma_client(settings))


def add(store: ChunkStore, document_id, user_id, count: int = 2) -> None:
    chunks = [Chunk(f"text {i}", i, page=None if i % 2 else 1) for i in range(1, count + 1)]
    store.replace_document(document_id, user_id, "a.txt", chunks, [[1.0, 0.0]] * count)


def test_reingesting_replaces_old_chunks(store: ChunkStore) -> None:
    document = uuid4()
    add(store, document, USER, count=3)
    add(store, document, USER, count=1)

    assert store.count(document, USER) == 1


def test_delete_removes_only_that_document(store: ChunkStore) -> None:
    document, other_document = uuid4(), uuid4()
    add(store, document, USER)
    add(store, other_document, USER)

    store.delete_document(document, USER)

    assert store.count(document, USER) == 0
    assert store.count(other_document, USER) == 2


def test_delete_by_another_user_changes_nothing(store: ChunkStore) -> None:
    document = uuid4()
    add(store, document, USER)

    store.delete_document(document, OTHER_USER)

    assert store.count(document, USER) == 2


def test_failed_write_leaves_nothing_behind(
    store: ChunkStore, monkeypatch: pytest.MonkeyPatch
) -> None:
    monkeypatch.setattr(store, "_max_batch", 1)
    document = uuid4()
    chunks = [Chunk("one", 1, None), Chunk("two", 2, None)]

    with pytest.raises(Exception):  # noqa: B017 - ChromaDB's own type for a wrong vector size
        store.replace_document(document, USER, "a.txt", chunks, [[1.0, 0.0], [1.0]])

    assert store.count(document, USER) == 0
