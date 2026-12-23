"""Application factory. Run with: uvicorn app.main:create_app --factory"""

from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI
from starlette.concurrency import run_in_threadpool

from app.api import documents, health
from app.core.config import Settings, get_settings
from app.core.errors import register_error_handlers
from app.core.logging import RequestLoggingMiddleware, configure_logging
from app.ingestion.embedder import Embedder, SentenceTransformerEmbedder
from app.ingestion.service import IngestionService
from app.vectorstore.store import ChunkStore, create_chroma_client

VERSION = "0.1.0"


def create_app(settings: Settings | None = None, embedder: Embedder | None = None) -> FastAPI:
    """Tests pass a fake embedder; otherwise the real model is loaded at startup."""
    settings = settings or get_settings()
    configure_logging(settings.log_level)

    def build_services() -> IngestionService:
        model = embedder or SentenceTransformerEmbedder(
            settings.embedding_model, settings.embedding_batch_size
        )
        return IngestionService(settings, model, ChunkStore(create_chroma_client(settings)))

    @asynccontextmanager
    async def lifespan(app: FastAPI) -> AsyncIterator[None]:
        app.state.ingestion = await run_in_threadpool(build_services)
        yield

    app = FastAPI(title="DocuMind Internal RAG API", version=VERSION, lifespan=lifespan)
    app.state.settings = settings
    app.add_middleware(RequestLoggingMiddleware)
    register_error_handlers(app)
    app.include_router(health.router)
    app.include_router(documents.router)
    return app
