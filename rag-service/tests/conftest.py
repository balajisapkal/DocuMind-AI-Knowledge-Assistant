from collections.abc import Iterator
from http import HTTPStatus

import pytest
from fastapi import Depends, FastAPI
from fastapi.testclient import TestClient

from app.core.config import Settings
from app.core.errors import ServiceError
from app.core.security import require_internal_key
from app.main import create_app

INTERNAL_KEY = "test-internal-key-123"


@pytest.fixture
def app() -> FastAPI:
    """The real app plus small routes that trigger each kind of failure."""
    app = create_app(Settings(_env_file=None, rag_internal_api_key=INTERNAL_KEY))

    @app.get("/test/protected", dependencies=[Depends(require_internal_key)])
    def protected() -> dict[str, bool]:
        return {"allowed": True}

    @app.get("/test/number")
    def number(value: int) -> int:
        return value

    @app.get("/test/expected-failure")
    def expected_failure() -> None:
        raise ServiceError(HTTPStatus.SERVICE_UNAVAILABLE, "LLM_UNAVAILABLE", "Try again later.")

    @app.get("/test/crash")
    def crash() -> None:
        raise RuntimeError("secret internal detail")

    return app


@pytest.fixture
def client(app: FastAPI) -> Iterator[TestClient]:
    with TestClient(app, raise_server_exceptions=False) as test_client:
        yield test_client
