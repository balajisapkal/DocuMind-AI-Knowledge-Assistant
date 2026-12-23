"""Application settings, read from environment variables or a .env file."""

from functools import lru_cache
from pathlib import Path
from typing import Literal

from pydantic import Field, SecretStr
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


@lru_cache
def get_settings() -> Settings:
    return Settings()
