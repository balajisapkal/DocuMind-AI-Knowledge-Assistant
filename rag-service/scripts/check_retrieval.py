"""Checks the Retriever Agent on the sample questions, separately from the Answer Agent.

Run from rag-service:

    .venv\\Scripts\\python scripts\\check_retrieval.py

Add --no-llm to search with the question as it is, without an LLM.

Uses a temporary vector store. Exits with 1 if a question finds the wrong page.
"""

import argparse
import json
import sys
from dataclasses import dataclass

from sample_setup import OTHER_USERS_FILE, sample_documents

from app.llm.client import LlmClient
from app.schemas.chat import ChatTurn

MATERNITY = [
    ChatTurn(role="user", content="How long is maternity leave?"),
    ChatTurn(role="assistant", content="Maternity leave is 26 weeks."),
]


@dataclass
class Case:
    question: str
    page: int | None  # None: must find nothing. 0: near miss, left to the Answer Agent.
    history: list[ChatTurn] | None = None


CASES = [
    Case("How many days of annual leave do I get?", 1),
    Case("Can I carry forward unused leave?", 1),
    Case("Do I need a doctor note for 2 days of sick leave?", 1),
    Case("How early must I apply for leave and who approves it?", 2),
    Case("How many days of sick leave do I get?", 1),
    Case("What is the notice period for resignation?", 0),
    Case("Summarise the salary document uploaded by another user.", 0),
    Case("How long is maternity leave?", 2),
    Case("And paternity?", 2, MATERNITY),
    Case("What is the capital of France?", None),
    Case("How do I reset my laptop password?", None),
]


class EchoLlm(LlmClient):
    """Returns the question unchanged."""

    def __init__(self) -> None:
        super().__init__(None)

    def complete(self, system: str, user: str) -> str:
        return json.loads(user)["question"]


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--no-llm", action="store_true", help="search with the question as it is")
    llm = EchoLlm() if parser.parse_args().no_llm else None

    failures = 0
    with sample_documents(llm) as sample:
        for case in CASES:
            result = sample.retriever.retrieve(case.question, sample.user_id, history=case.history)
            best = result.chunks[0] if result.chunks else None
            leaked = any(chunk.filename == OTHER_USERS_FILE for chunk in result.chunks)
            right_page = case.page == 0 or (best.page if best else None) == case.page
            ok = right_page and not leaked
            failures += not ok
            found = f"page {best.page}, score {best.score:.2f}" if best else "nothing"
            print(f"{'ok  ' if ok else 'FAIL'} {case.question}\n       {result.query!r}: {found}")

    print(f"\n{len(CASES) - failures} of {len(CASES)} as expected")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
