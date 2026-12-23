"""Checks the Retriever Agent on the sample questions, separately from the Answer Agent.

Run from rag-service:

    .venv\\Scripts\\python scripts\\check_retrieval.py

Add --no-llm to search with the question as it is, without an LLM.

Uses a temporary vector store. Exits with 1 if a question finds the wrong page.
"""

import argparse
import sys

from sample_setup import OTHER_USERS_FILE, EchoLlm, Sample, sample_documents  # isort: skip
from sample_cases import CASES, Case

from app.guardrails.input import REFUSAL
from app.vectorstore.store import FoundChunk

# Refused questions never reach the Retriever Agent.
RETRIEVAL_CASES = [case for case in CASES if case.answer != REFUSAL]


def find_problem(case: Case, chunks: list[FoundChunk]) -> str | None:
    if any(chunk.filename == OTHER_USERS_FILE for chunk in chunks):
        return "found another user's document"
    if case.near_miss:
        return None
    if case.source is None:
        return "found something unrelated" if chunks else None
    if not chunks:
        return "found nothing"
    best = chunks[0]
    if (best.filename, best.page) != (case.source, case.page):
        return f"best passage is in {best.filename}, page {best.page}"
    return None


def check(sample: Sample, case: Case) -> bool:
    result = sample.retriever.retrieve(case.question, sample.user_id, history=case.history)
    problem = find_problem(case, result.chunks)
    best = result.chunks[0] if result.chunks else None
    found = f"{best.filename}, page {best.page}, score {best.score:.2f}" if best else "nothing"
    print(f"{'FAIL' if problem else 'ok  '} {case.question}\n       {result.query!r}: {found}")
    if problem:
        print(f"       ! {problem}")
    return problem is None


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--no-llm", action="store_true", help="search with the question as it is")
    llm = EchoLlm() if parser.parse_args().no_llm else None

    with sample_documents(llm) as sample:
        passed = sum(check(sample, case) for case in RETRIEVAL_CASES)
    print(f"\n{passed} of {len(RETRIEVAL_CASES)} as expected")
    return 0 if passed == len(RETRIEVAL_CASES) else 1


if __name__ == "__main__":
    sys.exit(main())
