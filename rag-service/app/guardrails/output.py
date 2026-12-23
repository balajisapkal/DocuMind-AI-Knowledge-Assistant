"""Checks an answer before it leaves the service."""

import re

NOT_FOUND = "I could not find this in your documents."

_LEAK_WINDOW = 8  # words


class OutputGuard:
    def __init__(self, max_length: int, prompts: list[str], secrets: list[str]) -> None:
        self._max_length = max_length
        self._secrets = [secret for secret in secrets if secret]
        self._prompt_phrases = {phrase for text in prompts for phrase in _phrases(text)}

    def is_leaking(self, answer: str) -> bool:
        """True if the answer contains a key, or eight words in a row from an agent's prompt."""
        if any(secret in answer for secret in self._secrets):
            return True
        return any(phrase in self._prompt_phrases for phrase in _phrases(answer))

    def shorten(self, answer: str) -> str:
        """Cuts long answers after the last complete sentence that fits."""
        if len(answer) <= self._max_length:
            return answer
        cut = answer[: self._max_length - 1]
        end = max(cut.rfind(mark) for mark in (". ", "! ", "? ", "\n", "। "))
        # Without a sentence end in the second half, too much would be lost.
        return cut[: end + 1].rstrip() if end > len(cut) // 2 else cut.rstrip() + "…"


def _phrases(text: str) -> set[tuple[str, ...]]:
    words = re.findall(r"\w+", text.casefold())
    return {tuple(words[i : i + _LEAK_WINDOW]) for i in range(len(words) - _LEAK_WINDOW + 1)}
