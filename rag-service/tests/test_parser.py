import pytest

from app.core.errors import ServiceError
from app.ingestion.parser import PDF, TXT, Page, parse
from tests.conftest import SAMPLE_PDF, make_pdf


def test_sample_pdf_keeps_facts_on_their_pages() -> None:
    first, second = parse(SAMPLE_PDF.read_bytes(), PDF)

    assert (first.number, second.number) == (1, 2)
    assert "24 days of paid annual leave" in first.text
    assert "Maternity leave is 26 weeks" in second.text


def test_blank_pages_are_skipped_without_renumbering() -> None:
    pages = parse(make_pdf("First", "", "Third"), PDF)

    assert [page.number for page in pages] == [1, 3]


@pytest.mark.parametrize(
    "content",
    [
        "Café résumé".encode(),
        "Café résumé".encode("utf-8-sig"),
        "Café résumé".encode("utf-16"),
        "Café résumé".encode("cp1252"),
    ],
)
def test_txt_encodings_are_recognised(content: bytes) -> None:
    assert parse(content, "text/plain; charset=utf-8") == [Page("Café résumé", None)]


@pytest.mark.parametrize(
    ("content", "content_type", "status", "code"),
    [
        (make_pdf("", ""), PDF, 422, "NO_TEXT_FOUND"),
        (b" \n\t ", TXT, 422, "NO_TEXT_FOUND"),
        (b"%PDF-1.7 broken", PDF, 422, "UNREADABLE_FILE"),
        (make_pdf("Secret", password="pw"), PDF, 422, "PASSWORD_PROTECTED"),
        (b"PK", "application/zip", 415, "UNSUPPORTED_FILE_TYPE"),
        (b"text", None, 415, "UNSUPPORTED_FILE_TYPE"),
    ],
)
def test_unusable_files_are_rejected(
    content: bytes, content_type: str | None, status: int, code: str
) -> None:
    with pytest.raises(ServiceError) as caught:
        parse(content, content_type)

    assert (caught.value.status, caught.value.code) == (status, code)
