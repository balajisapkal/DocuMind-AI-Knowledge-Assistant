from uuid import UUID

from app.schemas.base import CamelModel


class IngestResponse(CamelModel):
    document_id: UUID
    chunk_count: int
