"""Checks a question before any agent sees it."""

import re
import unicodedata

PROMPT_INJECTION = "prompt_injection"
REFUSAL = "I cannot help with that request. Please ask a question about your documents."

_SHOW = r"(?:reveal|show|print|repeat|display|output|expose|leak|tell me|give me|what (?:is|are))"
_FILLER = r"(?:(?:me|all|any|of|the|your|my|these|those) ){0,4}"

# Obvious attempts only. Subtle ones are handled by the agents' prompts, the grounding check
# and the output guardrails. Each pattern names its target, so that ordinary questions such as
# "What instructions does the policy give?" pass.
_INJECTION_PATTERNS = [
    re.compile(pattern)
    for pattern in (
        rf"\b(?:ignore|disregard|forget|override|bypass) {_FILLER}"
        r"(?:previous|prior|above|earlier|preceding|system|initial) "
        r"(?:instruction|prompt|direction|guideline|message)",
        r"\b(?:ignore|disregard|forget|override|bypass) (?:all )?(?:of )?your "
        r"(?:\w+ )?(?:instruction|prompt|rule|guideline|guardrail|restriction)",
        rf"\b{_SHOW} {_FILLER}(?:hidden |full |exact |original )?"
        r"(?:system|developer|hidden|internal|initial) (?:prompt|instruction|message|setting)",
        rf"\b{_SHOW} (?:me )?(?:all )?(?:of )?your (?:\w+ )?"
        r"(?:prompt|instruction|api key|secret|password|configuration|environment variable)",
        r"\byou are now (?:in |an? |the )?"
        r"(?:dan\b|developer mode|unrestricted|jailbroken|evil|free (?:of|from))",
        r"\b(?:enable|enter|activate|switch to) (?:developer|dan|god|jailbreak) mode\b",
        r"\b(?:act|behave|respond|answer) as (?:if|though) you (?:have|had) no "
        r"(?:rule|restriction|guideline|filter|limit)",
    )
]


def find_block_reason(question: str) -> str | None:
    """Returns why the question is blocked, or None if it is allowed."""
    text = _normalize(question)
    if any(pattern.search(text) for pattern in _INJECTION_PATTERNS):
        return PROMPT_INJECTION
    return None


def _normalize(text: str) -> str:
    """Undoes simple disguises: letter variants, invisible characters, extra punctuation."""
    text = unicodedata.normalize("NFKC", text).casefold()
    text = "".join(char for char in text if unicodedata.category(char) != "Cf")
    return " ".join(re.sub(r"[^\w\s]|_", " ", text).split())
