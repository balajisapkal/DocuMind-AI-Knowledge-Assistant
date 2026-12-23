"""Loads the agents' prompt files."""

from pathlib import Path

_PROMPTS = Path(__file__).resolve().parents[2] / "prompts"


def load_prompt(name: str) -> str:
    return (_PROMPTS / f"{name}.md").read_text(encoding="utf-8").strip()
