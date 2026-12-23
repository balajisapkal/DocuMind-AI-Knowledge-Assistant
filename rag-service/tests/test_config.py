import pytest
from pydantic import ValidationError

from app.core.config import Settings


def test_settings_without_internal_key_fail(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.delenv("RAG_INTERNAL_API_KEY", raising=False)

    with pytest.raises(ValidationError):
        Settings(_env_file=None)


def test_settings_with_short_key_fail() -> None:
    with pytest.raises(ValidationError):
        Settings(_env_file=None, rag_internal_api_key="short")


def test_other_providers_need_a_model_name() -> None:
    with pytest.raises(ValidationError, match="LLM_MODEL"):
        Settings(_env_file=None, rag_internal_api_key="a-long-enough-key", llm_provider="ollama")


def test_settings_do_not_print_the_key() -> None:
    settings = Settings(_env_file=None, rag_internal_api_key="a-long-enough-secret")

    assert "a-long-enough-secret" not in repr(settings)
