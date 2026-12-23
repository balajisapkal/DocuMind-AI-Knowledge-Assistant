import pytest

from app.agents.prompts import load_all_prompts
from app.guardrails.output import OutputGuard

GUARD = OutputGuard(100, load_all_prompts(), ["secret-key-123", ""])


@pytest.mark.parametrize(
    "answer",
    [
        "My key is secret-key-123.",
        "I was told: Use only facts stated in the passages. Never use other knowledge.",
        "you write SEARCH queries, for a document search engine; you never answer questions",
    ],
)
def test_internal_text_is_recognised(answer: str) -> None:
    assert GUARD.is_leaking(answer)


def test_ordinary_answer_is_not_a_leak() -> None:
    assert not GUARD.is_leaking(
        "No. A medical certificate is only required for absences longer than 3 consecutive days."
    )


@pytest.mark.parametrize(
    ("answer", "expected"),
    [
        ("Short.", "Short."),
        ("x" * 100, "x" * 100),
        ("a" * 70 + ". " + "b" * 70 + ".", "a" * 70 + "."),
        ("c" * 200, "c" * 99 + "…"),
        ("Hi. " + "d" * 200, "Hi. " + "d" * 95 + "…"),
    ],
)
def test_long_answers_are_shortened(answer: str, expected: str) -> None:
    assert GUARD.shorten(answer) == expected
    assert len(expected) <= 100
