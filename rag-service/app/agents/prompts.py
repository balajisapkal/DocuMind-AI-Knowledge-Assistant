"""Loads the agents' prompt files."""

from pathlib import Path

_PROMPTS = Path(__file__).resolve().parents[2] / "prompts"


def load_all_prompts() -> list[str]:
    return [path.read_text(encoding="utf-8") for path in sorted(_PROMPTS.glob("*.md"))]


def load_prompt(name: str) -> str:
    return (_PROMPTS / f"{name}.md").read_text(encoding="utf-8").strip()
