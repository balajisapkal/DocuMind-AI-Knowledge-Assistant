"""Logging setup and per-request correlation IDs."""

import logging
import re
import time
import uuid
from contextvars import ContextVar

from starlette.datastructures import Headers, MutableHeaders
from starlette.types import ASGIApp, Message, Receive, Scope, Send

from app.core.masking import add_masking

REQUEST_ID_HEADER = "X-Request-Id"
_VALID_REQUEST_ID = re.compile(r"[A-Za-z0-9-]{1,64}")
_request_id: ContextVar[str] = ContextVar("request_id", default="-")

logger = logging.getLogger("documind.access")


class RequestIdFilter(logging.Filter):
    def filter(self, record: logging.LogRecord) -> bool:
        record.request_id = _request_id.get()
        return True


def configure_logging(level: str) -> None:
    handler = logging.StreamHandler()
    handler.addFilter(RequestIdFilter())
    handler.setFormatter(
        logging.Formatter("%(asctime)s %(levelname)s [%(request_id)s] %(name)s: %(message)s")
    )
    add_masking(handler)
    # Libraries log through uvicorn's handlers or Python's handler of last resort.
    uvicorn_loggers = (logging.getLogger("uvicorn"), logging.getLogger("uvicorn.access"))
    for other in (*(h for log in uvicorn_loggers for h in log.handlers), logging.lastResort):
        add_masking(other)
    root = logging.getLogger("documind")
    root.handlers = [handler]
    root.setLevel(level)
    root.propagate = False


class RequestLoggingMiddleware:
    """Reuses a well-formed caller ID, otherwise creates one, and logs each request.

    Plain ASGI on purpose: Starlette's BaseHTTPMiddleware hides client disconnects from
    endpoints, and ingestion relies on noticing them.
    """

    def __init__(self, app: ASGIApp) -> None:
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        supplied = Headers(scope=scope).get(REQUEST_ID_HEADER, "")
        # Unchecked IDs would let callers forge log lines.
        request_id = supplied if _VALID_REQUEST_ID.fullmatch(supplied) else str(uuid.uuid4())
        token = _request_id.set(request_id)
        started = time.perf_counter()

        async def send_with_id(message: Message) -> None:
            if message["type"] == "http.response.start":
                MutableHeaders(scope=message)[REQUEST_ID_HEADER] = request_id
                elapsed_ms = (time.perf_counter() - started) * 1000
                logger.info(
                    "%s %s -> %d in %.0f ms",
                    scope["method"],
                    scope["path"],
                    message["status"],
                    elapsed_ms,
                )
            await send(message)

        try:
            await self.app(scope, receive, send_with_id)
        finally:
            _request_id.reset(token)
