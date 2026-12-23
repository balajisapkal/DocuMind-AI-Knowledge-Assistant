"""Application factory. Run with: uvicorn app.main:create_app --factory"""

from fastapi import FastAPI

from app.api import health
from app.core.config import Settings, get_settings
from app.core.errors import register_error_handlers
from app.core.logging import RequestLoggingMiddleware, configure_logging

VERSION = "0.1.0"


def create_app(settings: Settings | None = None) -> FastAPI:
    settings = settings or get_settings()
    configure_logging(settings.log_level)

    app = FastAPI(title="DocuMind Internal RAG API", version=VERSION)
    app.state.settings = settings
    app.add_middleware(RequestLoggingMiddleware)
    register_error_handlers(app)
    app.include_router(health.router)
    return app
