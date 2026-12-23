from http import HTTPStatus

import anyio
from fastapi import APIRouter, Depends, Request

from app.core.errors import ServiceError
from app.core.security import require_internal_key
from app.graph.service import QueryService
from app.schemas.query import QueryRequest, QueryResponse

router = APIRouter(tags=["query"], dependencies=[Depends(require_internal_key)])


@router.post("/query", summary="Run guardrails and both agents for one question")
async def query(request: Request, body: QueryRequest) -> QueryResponse:
    service: QueryService = request.app.state.queries
    try:
        with anyio.fail_after(request.app.state.settings.query_timeout_seconds):
            # Abandoned, not stopped, on timeout: its LLM calls have time limits of their own.
            return await anyio.to_thread.run_sync(service.ask, body, abandon_on_cancel=True)
    except TimeoutError as exc:
        raise ServiceError(
            HTTPStatus.GATEWAY_TIMEOUT,
            "QUERY_TIMEOUT",
            "The assistant took too long to respond. Please try again.",
        ) from exc
