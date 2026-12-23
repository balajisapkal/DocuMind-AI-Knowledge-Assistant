"""Application settings, read from environment variables or a .env file."""

from functools import lru_cache
from pathlib import Path
from typing import Literal, Self

from pydantic import Field, SecretStr, field_validator, model_validator
from pydantic_settings import BaseSettings, SettingsConfigDict

_SERVICE_ROOT = Path(__file__).resolve().parents[2]


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=(_SERVICE_ROOT.parent / ".env", _SERVICE_ROOT / ".env"),
        env_file_encoding="utf-8",
        extra="ignore",
    )

    service_name: str = "documind-rag-service"
    log_level: Literal["DEBUG", "INFO", "WARNING", "ERROR"] = "INFO"
    # No default: the service must not start with a guessable key.
    rag_internal_api_key: SecretStr = Field(min_length=16)

    # Without a host, ChromaDB runs inside this process and stores its data in chroma_path.
    chroma_host: str | None = None
    chroma_port: int = 8000
    chroma_path: Path = _SERVICE_ROOT / "data" / "chroma"

    embedding_model: str = "BAAI/bge-small-en-v1.5"
    embedding_batch_size: int = Field(default=16, ge=1)
    # The model reads at most 512 tokens, two of which are its own markers.
    chunk_size_tokens: int = Field(default=500, ge=50, le=510)
    chunk_overlap_tokens: int = Field(default=50, ge=0)
    max_file_bytes: int = 10 * 1024 * 1024
    # 10 MB of plain text takes about 16 minutes on a laptop CPU, longer if two run at once.
    # Must stay below the backend's ingest-timeout, so that a document the backend has
    # given up on is never stored afterwards.
    ingest_timeout_seconds: float = 2700

    llm_provider: Literal["gemini", "openai", "groq", "ollama"] = "gemini"
    llm_model: str = "gemini-3.5-flash-lite"
    # Per call. A question needs several calls within the backend's 30 seconds.
    llm_timeout_seconds: float = Field(default=12, gt=0)
    gemini_api_key: SecretStr | None = None
    openai_api_key: SecretStr | None = None
    groq_api_key: SecretStr | None = None
    ollama_base_url: str = "http://localhost:11434"

    retrieval_top_k: int = Field(default=5, ge=1, le=20)
    # Measured with the default embedding model on the sample documents: relevant passages
    # score 0.56 and more, unrelated ones 0.50 and less. Measure again after changing the model.
    min_score: float = Field(default=0.5, ge=0, le=1)
    history_messages: int = Field(default=6, ge=1)
    max_answer_length: int = Field(default=2000, ge=100)
    # For one whole question. Must stay below the backend's read-timeout of 30 seconds.
    query_timeout_seconds: float = Field(default=27, gt=0)

    @field_validator(
        "chroma_host", "gemini_api_key", "openai_api_key", "groq_api_key", mode="before"
    )
    @classmethod
    def _blank_is_unset(cls, value: object) -> object:
        return None if isinstance(value, str) and not value.strip() else value

    @model_validator(mode="after")
    def _model_fits_provider(self) -> Self:
        if self.llm_provider != "gemini" and "llm_model" not in self.model_fields_set:
            raise ValueError(f"LLM_MODEL must be set when LLM_PROVIDER is {self.llm_provider}")
        return self


@lru_cache
def get_settings() -> Settings:
    return Settings()
