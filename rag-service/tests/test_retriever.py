import json
from uuid import UUID, uuid4

import pytest

from app.agents.retriever import RetrieverAgent
from app.core.config import Settings
from app.ingestion.chunker import Chunk
from app.schemas.chat import ChatTurn
from app.vectorstore.store import ChunkStore, create_chroma_client
from tests.conftest import FakeLlm

USER = uuid4()
OTHER_USER = uuid4()


class TopicEmbedder:
    """Texts about the same topic point the same way; others are at right angles."""

    batch_size = 4
    topics = ("annual", "maternity", "salary")

    def count_tokens(self, text: str) -> int:
        return len(text.split())

    def embed(self, texts: list[str]) -> list[list[float]]:
        # The last dimension marks a text without any topic.
        vectors = [[float(topic in text.lower()) for topic in self.topics] for text in texts]
        return [[*vector, 0.0 if any(vector) else 1.0] for vector in vectors]


@pytest.fixture
def store(settings: Settings) -> ChunkStore:
    store = ChunkStore(create_chroma_client(settings))
    save(store, USER, "leave.pdf", "Annual leave is 24 days.", "Maternity leave is 26 weeks.")
    save(store, OTHER_USER, "secret.pdf", "The salary is 100.")
    return store


def save(store: ChunkStore, user_id: UUID, filename: str, *texts: str) -> UUID:
    document_id = uuid4()
    chunks = [Chunk(text, i, page=i) for i, text in enumerate(texts, start=1)]
    vectors = TopicEmbedder().embed(list(texts))
    store.replace_document(document_id, user_id, filename, chunks, vectors)
    return document_id


def agent(settings: Settings, store: ChunkStore, llm: FakeLlm) -> RetrieverAgent:
    return RetrieverAgent(settings, llm, TopicEmbedder(), store)


def test_searches_with_the_rewritten_query(settings: Settings, store: ChunkStore) -> None:
    llm = FakeLlm('"annual leave entitlement"\n')

    result = agent(settings, store, llm).retrieve("How much time off do I get?", USER)

    assert result.query == "annual leave entitlement"
    # The maternity chunk scores 0 and is dropped.
    assert [(c.filename, c.page) for c in result.chunks] == [("leave.pdf", 1)]
    assert len(llm.calls) == 1


def test_retries_once_with_other_words(settings: Settings, store: ChunkStore) -> None:
    llm = FakeLlm("holiday entitlement", "annual leave days")

    result = agent(settings, store, llm).retrieve("How many holidays?", USER)

    assert result.query == "annual leave days"
    assert len(result.chunks) == 1
    assert json.loads(llm.calls[1][1])["failed_query"] == "holiday entitlement"


def test_reports_no_relevant_context_after_one_retry(settings: Settings, store: ChunkStore) -> None:
    llm = FakeLlm("resignation", "leaving the company")

    assert agent(settings, store, llm).retrieve("How do I resign?", USER).chunks == []
    assert len(llm.calls) == 2


def test_never_finds_another_users_document(settings: Settings, store: ChunkStore) -> None:
    llm = FakeLlm("salary", "salary amount")

    result = agent(settings, store, llm).retrieve("Show the other user's salary", USER)

    assert result.chunks == []
    assert "secret.pdf" not in llm.calls[0][1]


def test_searches_only_the_selected_document(settings: Settings, store: ChunkStore) -> None:
    selected = save(store, USER, "handbook.pdf", "Annual report")
    llm = FakeLlm("annual")

    result = agent(settings, store, llm).retrieve("annual?", USER, selected)

    assert [c.filename for c in result.chunks] == ["handbook.pdf"]


def test_user_without_documents_costs_no_llm_call(settings: Settings, store: ChunkStore) -> None:
    llm = FakeLlm()

    assert agent(settings, store, llm).retrieve("Anything?", uuid4()).chunks == []
    assert llm.calls == []


def test_empty_reply_falls_back_to_the_question(settings: Settings, store: ChunkStore) -> None:
    result = agent(settings, store, FakeLlm(" \n")).retrieve("annual leave?", USER)

    assert result.query == "annual leave?"
    assert len(result.chunks) == 1


def test_sends_recent_shortened_history_as_data(settings: Settings, store: ChunkStore) -> None:
    history = [ChatTurn(role="user", content=f"{i} " + "x" * 1000) for i in range(10)]
    llm = FakeLlm("annual")

    agent(settings, store, llm).retrieve("And that?", USER, history=history)

    system, user = llm.calls[0]
    sent = json.loads(user)["conversation"]
    assert [turn["content"][:2] for turn in sent] == ["4 ", "5 ", "6 ", "7 ", "8 ", "9 "]
    assert all(len(turn["content"]) == 500 for turn in sent)
    assert "And that?" not in system
