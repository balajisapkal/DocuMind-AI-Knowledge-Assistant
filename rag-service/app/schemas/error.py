from datetime import datetime

from app.schemas.base import CamelModel


class FieldErrorDetail(CamelModel):
    field: str
    message: str


class ApiError(CamelModel):
    timestamp: datetime
    status: int
    code: str
    message: str
    field_errors: list[FieldErrorDetail]
