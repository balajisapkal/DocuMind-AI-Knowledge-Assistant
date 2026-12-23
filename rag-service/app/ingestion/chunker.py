"""Splits pages into overlapping chunks, measured in the embedding model's tokens."""

from collections.abc import Callable
from dataclasses import dataclass

from langchain_text_splitters import RecursiveCharacterTextSplitter

from app.ingestion.parser import Page


@dataclass(frozen=True)
class Chunk:
    text: str
    index: int  # position in the document, starting at 1
    page: int | None


def split(
    pages: list[Page], size: int, overlap: int, count_tokens: Callable[[str], int]
) -> list[Chunk]:
    """Chunks never cross pages, so each one has exactly one page to cite."""
    splitter = RecursiveCharacterTextSplitter(
        chunk_size=size,
        chunk_overlap=overlap,
        length_function=count_tokens,
        separators=["\n\n", "\n", ". ", " ", ""],
        keep_separator="end",
    )
    pieces = [(text, page.number) for page in pages for text in splitter.split_text(page.text)]
    return [Chunk(text, index, page) for index, (text, page) in enumerate(pieces, start=1)]
