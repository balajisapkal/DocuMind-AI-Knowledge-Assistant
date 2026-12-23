import asyncio
from threading import Event
from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, File, Form, Query, Request, UploadFile
from starlette.concurrency import run_in_threadpool

from app.core.security import require_internal_key
from app.ingestion.service import IngestionService
from app.schemas.documents import IngestResponse

router = APIRouter(tags=["documents"], dependencies=[Depends(require_internal_key)])


def get_ingestion(request: Request) -> IngestionService:
    return request.app.state.ingestion


Ingestion = Annotated[IngestionService, Depends(get_ingestion)]


async def _watch_for_disconnect(request: Request, cancelled: Event) -> None:
    while not await request.is_disconnected():
        await asyncio.sleep(1)
    cancelled.set()


@router.post("/ingest", summary="Parse, chunk, embed and store a document")
async def ingest(
    request: Request,
    file: Annotated[UploadFile, File()],
    document_id: Annotated[UUID, Form(alias="documentId")],
    user_id: Annotated[UUID, Form(alias="userId")],
    filename: Annotated[str, Form(min_length=1, max_length=255)],
    ingestion: Ingestion,
) -> IngestResponse:
    # Reading one byte past the limit is enough to know that the file is too large.
    content = await file.read(ingestion.max_file_bytes + 1)
    # If the backend stops or gives up, it reports the document as failed. Storing it later
    # would leave chunks that nobody can see or delete.
    cancelled = Event()
    watcher = asyncio.create_task(_watch_for_disconnect(request, cancelled))
    try:
        chunk_count = await run_in_threadpool(
            ingestion.ingest,
            content,
            file.content_type,
            filename,
            document_id,
            user_id,
            cancelled.is_set,
        )
    finally:
        watcher.cancel()
    return IngestResponse(document_id=document_id, chunk_count=chunk_count)


@router.delete(
    "/documents/{document_id}", status_code=204, summary="Remove all embeddings of a document"
)
def delete_document(
    document_id: UUID, user_id: Annotated[UUID, Query(alias="userId")], ingestion: Ingestion
) -> None:
    ingestion.delete(document_id, user_id)
