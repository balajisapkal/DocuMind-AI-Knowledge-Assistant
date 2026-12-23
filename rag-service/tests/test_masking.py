import io
import logging

import pytest

from app.core.logging import configure_logging
from app.core.masking import mask


@pytest.mark.parametrize(
    ("text", "expected"),
    [
        ("user asha.k+hr@mail.example.com failed", "user [email] failed"),
        ("call +91 98765 43210 now", "call [phone] now"),
        ("phone:9876543210.", "phone:[phone]."),
        ("98765 43210", "[phone]"),
        ("(022) 2345-6789", "[phone]"),
        ("555-123-4567", "[phone]"),
    ],
)
def test_personal_data_is_masked(text: str, expected: str) -> None:
    assert mask(text) == expected


@pytest.mark.parametrize(
    "text",
    [
        "2026-12-23 17:12:48,148 INFO [12345678-1234-1234-1234-123456789012] documind.access: x",
        "GET /documents/0a1b2c3d-1111-2222-3333-444455556666 -> 200 in 1234 ms",
        "10485760 bytes from 192.168.100.200:54321",
    ],
)
def test_technical_values_stay_readable(text: str) -> None:
    assert mask(text) == text


@pytest.fixture
def uvicorn_handler():
    handler = logging.StreamHandler(io.StringIO())
    logging.getLogger("uvicorn").addHandler(handler)
    yield handler
    logging.getLogger("uvicorn").removeHandler(handler)


@pytest.mark.parametrize("name", ["documind.test", "uvicorn"])
def test_messages_and_tracebacks_are_masked(name: str, uvicorn_handler) -> None:
    configure_logging("INFO")
    configure_logging("INFO")  # must not mask twice or lose the format
    logger = logging.getLogger(name)
    output = io.StringIO()
    logger_with_handler = logger if logger.handlers else logger.parent
    logger_with_handler.handlers[0].setStream(output)

    try:
        raise ValueError("Call 9876543210")
    except ValueError:
        logger.exception("Failed for asha@example.com")

    assert "Failed for [email]" in output.getvalue()
    assert "Call [phone]" in output.getvalue()
