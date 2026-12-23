"""Application factory. Run with: uvicorn app.main:create_app --factory"""

from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI
from starlette.concurrency import run_in_threadpool

from app.agents.answerer import AnswerAgent
from app.agents.retriever import RetrieverAgent
from app.api import documents, health, query
from app.core.config import Settings, get_settings
from app.core.errors import register_error_handlers
from app.core.logging import RequestLoggingMiddleware, configure_logging
from app.graph.service import QueryService
from app.ingestion.embedder import Embedder, SentenceTransformerEmbedder
from app.ingestion.service import IngestionService
from app.llm.client import LlmClient, create_llm_client
from app.vectorstore.store import ChunkStore, create_chroma_client

VERSION = "0.1.0"


def create_app(
    settings: Settings | None = None,
    embedder: Embedder | None = None,
    llm: LlmClient | None = None,
) -> FastAPI:
    """Tests pass fakes; otherwise the real models are set up at startup."""
    settings = settings or get_settings()
    configure_logging(settings.log_level)

    def build_services(app: FastAPI) -> None:
        model = embedder or SentenceTransformerEmbedder(
            settings.embedding_model, settings.embedding_batch_size
        )
        store = ChunkStore(create_chroma_client(settings))
        app.state.ingestion = IngestionService(settings, model, store)
        llm_client = llm or create_llm_client(settings)
        app.state.queries = QueryService(
            settings,
            RetrieverAgent(settings, llm_client, model, store),
            AnswerAgent(llm_client),
        )

    @asynccontextmanager
    async def lifespan(app: FastAPI) -> AsyncIterator[None]:
        await run_in_threadpool(build_services, app)
        yield

    app = FastAPI(title="DocuMind Internal RAG API", version=VERSION, lifespan=lifespan)
    app.state.settings = settings
    app.add_middleware(RequestLoggingMiddleware)
    register_error_handlers(app)
    app.include_router(health.router)
    app.include_router(documents.router)
    app.include_router(query.router)
    return app
