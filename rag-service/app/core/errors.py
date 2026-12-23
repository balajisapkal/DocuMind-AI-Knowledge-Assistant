"""Shared error format and the handlers that produce it."""

import logging
from datetime import UTC, datetime
from http import HTTPStatus

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException

from app.schemas.error import ApiError, FieldErrorDetail

logger = logging.getLogger("documind.errors")


class ServiceError(Exception):
    """An expected failure with a message that is safe to show to callers."""

    def __init__(self, status: HTTPStatus, code: str, message: str) -> None:
        super().__init__(message)
        self.status = status
        self.code = code
        self.message = message


def _response(
    status: int,
    code: str,
    message: str,
    field_errors: list[FieldErrorDetail] | None = None,
    headers: dict[str, str] | None = None,
) -> JSONResponse:
    body = ApiError(
        timestamp=datetime.now(UTC),
        status=status,
        code=code,
        message=message,
        field_errors=field_errors or [],
    )
    return JSONResponse(body.model_dump(mode="json", by_alias=True), status, headers)


async def _handle_service_error(_: Request, exc: ServiceError) -> JSONResponse:
    return _response(exc.status, exc.code, exc.message)


async def _handle_http_exception(_: Request, exc: HTTPException) -> JSONResponse:
    status = HTTPStatus(exc.status_code)
    return _response(status, status.name, status.phrase, headers=exc.headers)


async def _handle_validation_error(_: Request, exc: RequestValidationError) -> JSONResponse:
    # The first location part is only "body", "query" and so on. Input values are not echoed.
    details = [
        FieldErrorDetail(
            field=".".join(str(part) for part in error["loc"][1:]), message=error["msg"]
        )
        for error in exc.errors()
    ]
    return _response(422, "VALIDATION_FAILED", "The request is not valid.", details)


async def _handle_unexpected(_: Request, exc: Exception) -> JSONResponse:
    logger.error("Unhandled error", exc_info=exc)
    return _response(500, "INTERNAL_ERROR", "Something went wrong. Please try again.")


def register_error_handlers(app: FastAPI) -> None:
    app.add_exception_handler(ServiceError, _handle_service_error)
    app.add_exception_handler(HTTPException, _handle_http_exception)
    app.add_exception_handler(RequestValidationError, _handle_validation_error)
    app.add_exception_handler(Exception, _handle_unexpected)
