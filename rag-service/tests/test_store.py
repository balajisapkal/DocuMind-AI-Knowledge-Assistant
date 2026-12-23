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


def store_chunk(store: ChunkStore, user_id, filename: str, vector: list[float], page=1):
    document_id = uuid4()
    chunk = Chunk(f"text of {filename}", 1, page)
    store.replace_document(document_id, user_id, filename, [chunk], [vector])
    return document_id


def test_search_returns_best_first_with_cosine_scores(store: ChunkStore) -> None:
    store_chunk(store, USER, "half.txt", [1.0, 1.0], page=None)
    exact = store_chunk(store, USER, "exact.pdf", [2.0, 0.0], page=3)

    best, second = store.search([1.0, 0.0], USER, None, k=5)

    assert (best.filename, best.document_id, best.page, best.index) == ("exact.pdf", exact, 3, 1)
    assert best.text == "text of exact.pdf"
    assert best.score == pytest.approx(1, abs=1e-4)
    assert second.page is None
    assert second.score == pytest.approx(0.7071, abs=1e-3)


def test_search_never_returns_another_users_chunks(store: ChunkStore) -> None:
    secret = store_chunk(store, OTHER_USER, "salary.pdf", [1.0, 0.0])

    assert store.search([1.0, 0.0], USER, None, k=5) == []
    # Not even when the other user's document ID is known
    assert store.search([1.0, 0.0], USER, secret, k=5) == []


def test_search_can_be_limited_to_one_document(store: ChunkStore) -> None:
    store_chunk(store, USER, "a.pdf", [1.0, 0.0])
    wanted = store_chunk(store, USER, "b.pdf", [1.0, 1.0])

    assert [c.filename for c in store.search([1.0, 0.0], USER, wanted, k=5)] == ["b.pdf"]


def test_list_filenames_names_each_own_document_once(store: ChunkStore) -> None:
    add(store, uuid4(), USER, count=3)
    store_chunk(store, OTHER_USER, "salary.pdf", [1.0, 0.0])

    assert store.list_filenames(USER) == ["a.txt"]
