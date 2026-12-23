"""Authentication of the only permitted caller, Spring Boot."""

import secrets
from http import HTTPStatus
from typing import Annotated

from fastapi import Request, Security
from fastapi.security import APIKeyHeader

from app.core.errors import ServiceError

_key_header = APIKeyHeader(name="X-Internal-Api-Key", auto_error=False)


def require_internal_key(
    request: Request, supplied: Annotated[str | None, Security(_key_header)]
) -> None:
    expected: str = request.app.state.settings.rag_internal_api_key.get_secret_value()
    # Constant-time comparison, on bytes because it rejects non-ASCII strings.
    if supplied is None or not secrets.compare_digest(supplied.encode(), expected.encode()):
        raise ServiceError(
            HTTPStatus.UNAUTHORIZED, "UNAUTHORIZED", "A valid internal API key is required."
        )
