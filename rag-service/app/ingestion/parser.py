"""Extracts text from uploaded files."""

import logging
from dataclasses import dataclass
from http import HTTPStatus
from io import BytesIO

from pypdf import PdfReader

from app.core.errors import ServiceError

logger = logging.getLogger("documind.ingestion")

PDF = "application/pdf"
TXT = "text/plain"


@dataclass(frozen=True)
class Page:
    text: str
    number: int | None  # None for TXT files, which have no pages


def parse(content: bytes, content_type: str | None) -> list[Page]:
    """Returns the pages that contain text; at least one."""
    media_type = (content_type or "").split(";")[0].strip().lower()
    if media_type == PDF:
        pages = _parse_pdf(content)
    elif media_type == TXT:
        pages = [Page(_decode(content), None)]
    else:
        raise ServiceError(
            HTTPStatus.UNSUPPORTED_MEDIA_TYPE,
            "UNSUPPORTED_FILE_TYPE",
            "Only PDF and TXT files are supported.",
        )

    pages = [page for page in pages if page.text.strip()]
    if not pages:
        message = (
            "No text was found. Scanned PDFs are not supported."
            if media_type == PDF
            else "The file contains no text."
        )
        raise _unreadable("NO_TEXT_FOUND", message)
    return pages


def _parse_pdf(content: bytes) -> list[Page]:
    try:
        reader = PdfReader(BytesIO(content))
        # An empty password opens files that only restrict printing or editing.
        if reader.is_encrypted and not reader.decrypt(""):
            raise _unreadable("PASSWORD_PROTECTED", "The PDF is password protected.")
        return [
            Page((page.extract_text() or "").replace("\x00", ""), number)
            for number, page in enumerate(reader.pages, start=1)
        ]
    except ServiceError:
        raise
    except Exception as exc:  # pypdf raises many different types for damaged files
        logger.warning("PDF could not be read: %s", type(exc).__name__)
        raise _unreadable("UNREADABLE_FILE", "The PDF is damaged and cannot be read.") from exc


def _decode(content: bytes) -> str:
    if content.startswith((b"\xff\xfe", b"\xfe\xff")):
        return content.decode("utf-16", errors="replace")
    try:
        return content.decode("utf-8-sig")
    except UnicodeDecodeError:
        # The usual encoding of older Windows text files
        return content.decode("cp1252", errors="replace")


def _unreadable(code: str, message: str) -> ServiceError:
    return ServiceError(HTTPStatus.UNPROCESSABLE_ENTITY, code, message)
