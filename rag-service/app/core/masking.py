"""Masks personal data in finished log lines, tracebacks included.

Keep the patterns in step with the backend's MaskingPatternLayout.
"""

import logging
import re

_EMAIL = re.compile(r"[\w.%+-]{1,64}@[\w-]{1,63}(?:\.[\w-]{1,63})+")
# The surrounding checks keep IDs, dates and IP addresses readable.
_PHONE = re.compile(
    r"(?<![\w.-])(?:"
    r"\+\d[\d ().-]{6,16}\d"
    r"|\d{5}[ -]\d{5}"
    r"|\(?\d{3,5}\)?[ .-]?\d{3,4}[ .-]?\d{3,4}"
    r")(?![\w-]|\.\d)"
)


def mask(text: str) -> str:
    return _PHONE.sub("[phone]", _EMAIL.sub("[email]", text))


class MaskingFormatter(logging.Formatter):
    """Masks whatever another formatter produces."""

    def __init__(self, inner: logging.Formatter) -> None:
        super().__init__()
        self._inner = inner

    def format(self, record: logging.LogRecord) -> str:
        return mask(self._inner.format(record))


def add_masking(handler: logging.Handler) -> None:
    if not isinstance(handler.formatter, MaskingFormatter):
        handler.setFormatter(MaskingFormatter(handler.formatter or logging.Formatter()))
