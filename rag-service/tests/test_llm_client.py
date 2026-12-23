import logging

import pytest
from langchain_core.language_models import FakeListChatModel
from langchain_core.messages import AIMessage

from app.core.config import Settings
from app.core.errors import ServiceError
from app.llm.client import LlmClient, create_llm_client
from tests.conftest import INTERNAL_KEY


class StubModel:
    def __init__(self, result: AIMessage | Exception) -> None:
        self.result = result

    def invoke(self, messages: list) -> AIMessage:
        if isinstance(self.result, Exception):
            raise self.result
        return self.result


class ReadTimeout(Exception):
    """Named like the errors of the HTTP libraries that providers use."""


class TooManyRequests(Exception):
    status_code = 429


def wrapped_timeout() -> Exception:
    error = RuntimeError("provider error")
    error.__cause__ = ReadTimeout()
    return error


def test_returns_trimmed_text() -> None:
    assert LlmClient(FakeListChatModel(responses=[" hello \n"])).complete("s", "u") == "hello"


def test_joins_text_blocks_and_skips_reasoning() -> None:
    blocks = [{"type": "reasoning", "reasoning": "hm"}, {"type": "text", "text": "hello"}]

    assert LlmClient(StubModel(AIMessage(content=blocks))).complete("s", "u") == "hello"


@pytest.mark.parametrize(
    ("error", "status", "code"),
    [
        (ConnectionError("refused"), 503, "LLM_UNAVAILABLE"),
        (TimeoutError(), 504, "LLM_TIMEOUT"),
        (wrapped_timeout(), 504, "LLM_TIMEOUT"),
        (TooManyRequests(), 503, "LLM_RATE_LIMITED"),
    ],
)
def test_failures_become_friendly_errors(error: Exception, status: int, code: str) -> None:
    with pytest.raises(ServiceError) as caught:
        LlmClient(StubModel(error)).complete("s", "u")

    assert (caught.value.status, caught.value.code) == (status, code)


def test_error_details_are_not_logged(caplog: pytest.LogCaptureFixture) -> None:
    logging.getLogger("documind").propagate = True

    with pytest.raises(ServiceError):
        LlmClient(StubModel(RuntimeError("private question"))).complete("s", "u")

    assert "RuntimeError" in caplog.text
    assert "private question" not in caplog.text


@pytest.mark.parametrize("key", [None, "", "  "])
def test_missing_key_is_reported_only_when_used(key: str | None) -> None:
    client = create_llm_client(
        Settings(_env_file=None, rag_internal_api_key=INTERNAL_KEY, gemini_api_key=key)
    )

    with pytest.raises(ServiceError) as caught:
        client.complete("s", "u")
    assert caught.value.code == "LLM_NOT_CONFIGURED"


@pytest.mark.parametrize(
    ("options", "model_type"),
    [
        ({"llm_provider": "gemini", "gemini_api_key": "x"}, "ChatGoogleGenerativeAI"),
        ({"llm_provider": "openai", "openai_api_key": "x"}, "ChatOpenAI"),
        ({"llm_provider": "groq", "groq_api_key": "x"}, "ChatOpenAI"),
        ({"llm_provider": "ollama"}, "ChatOllama"),
    ],
)
def test_provider_is_chosen_by_configuration(options: dict, model_type: str) -> None:
    settings = Settings(
        _env_file=None, rag_internal_api_key=INTERNAL_KEY, llm_model="my-model", **options
    )

    model = create_llm_client(settings)._model

    assert type(model).__name__ == model_type
    assert model.model_dump().get("model", getattr(model, "model_name", "")).endswith("my-model")


def test_groq_key_is_sent_only_to_groq() -> None:
    settings = Settings(
        _env_file=None,
        rag_internal_api_key=INTERNAL_KEY,
        llm_provider="groq",
        llm_model="openai/gpt-oss-120b",
        groq_api_key="x",
        openai_api_key="other",
    )

    model = create_llm_client(settings)._model

    assert model.openai_api_base == "https://api.groq.com/openai/v1"
    assert model.openai_api_key.get_secret_value() == "x"
    assert model.reasoning_effort == "low"
