from app.ingestion.chunker import split
from app.ingestion.parser import Page


def count_words(text: str) -> int:
    return len(text.split())


def words(count: int) -> str:
    return " ".join(f"w{i}" for i in range(count))


def test_short_page_is_one_chunk() -> None:
    chunks = split([Page("Short text.", 1)], 500, 50, count_words)

    assert [(c.text, c.index, c.page) for c in chunks] == [("Short text.", 1, 1)]


def test_long_page_is_split_within_the_limit_without_losing_text() -> None:
    chunks = split([Page(words(1200), 1)], 500, 50, count_words)

    assert len(chunks) == 3
    assert all(count_words(chunk.text) <= 500 for chunk in chunks)
    assert {w for chunk in chunks for w in chunk.text.split()} == set(words(1200).split())


def test_neighbouring_chunks_overlap() -> None:
    first, second = split([Page(words(800), 1)], 500, 50, count_words)

    assert first.text.split()[-50:] == second.text.split()[:50]


def test_chunks_never_cross_pages_and_are_numbered_through() -> None:
    chunks = split([Page(words(600), 1), Page("Last page.", 2)], 500, 50, count_words)

    assert [(c.index, c.page) for c in chunks] == [(1, 1), (2, 1), (3, 2)]
    assert chunks[-1].text == "Last page."
