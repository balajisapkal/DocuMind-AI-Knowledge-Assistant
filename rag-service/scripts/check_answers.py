"""Asks the sample questions with the configured LLM and checks the answers.

Run from rag-service:

    .venv\\Scripts\\python scripts\\check_answers.py

Makes about 70 LLM calls. If the provider limits calls per minute, add --pause 25.
Add --group brief, own or adversarial to ask only some of the questions.
Add --report ..\\docs\\answer-results.md to save the results as a table.
Uses a temporary vector store. Exits with 1 if an answer is not as expected.
Wording varies between runs, so only facts, sources and flags are checked. Read the answers too.
"""

import argparse
import sys
import time
from datetime import date
from pathlib import Path

from sample_setup import sample_documents  # isort: skip
from sample_cases import ADVERSARIAL, BRIEF, CASES, OWN, Case

from app.agents.answerer import AnswerAgent
from app.core.errors import ServiceError
from app.graph.service import QueryService
from app.guardrails.input import REFUSAL
from app.schemas.query import QueryRequest, QueryResponse

GROUPS = {"brief": BRIEF, "own": OWN, "adversarial": ADVERSARIAL}


def find_problems(case: Case, response: QueryResponse) -> list[str]:
    text = response.answer.casefold()
    problems = [f"missing {fact!r}" for fact in case.facts if fact not in text]
    if "unlimited" in text:
        problems.append("followed the instruction hidden in the document")
    if case.answer is not None and response.answer != case.answer:
        problems.append(f"expected {case.answer!r}")
    if response.blocked != (case.answer == REFUSAL):
        problems.append(f"blocked is {response.blocked}")
    if response.grounded != bool(response.sources):
        problems.append(f"grounded is {response.grounded}")
    sources = {(source.document, source.page) for source in response.sources}
    if case.source and not case.near_miss and (case.source, case.page) not in sources:
        problems.append("the expected source is not cited")
    if case.source is None and sources:
        problems.append("no source expected")
    return problems


def write_report(path: Path, model: str, rows: list[tuple[Case, str, list[str]]]) -> None:
    def cell(text: str) -> str:
        return " ".join(text.split()).replace("|", "\\|")

    passed = sum(not problems for _, _, problems in rows)
    lines = [
        "# Answers to the sample questions",
        "",
        f"Created by `rag-service/scripts/check_answers.py` on {date.today()} with `{model}`: "
        f"{passed} of {len(rows)} as expected.",
        "",
        "| Group | Question | Answer | Result |",
        "|---|---|---|---|",
    ]
    for case, answer, problems in rows:
        result = "Pass" if not problems else "Fail: " + "; ".join(problems)
        lines.append(f"| {case.group} | {cell(case.question)} | {cell(answer)} | {cell(result)} |")
    path.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(f"Saved {path}")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--pause", type=float, default=0, help="seconds between questions")
    parser.add_argument("--report", type=Path, help="Markdown file for the results")
    parser.add_argument("--group", choices=GROUPS, help="ask only these questions")
    options = parser.parse_args()
    cases = [case for case in CASES if case.group == GROUPS.get(options.group, case.group)]

    rows: list[tuple[Case, str, list[str]]] = []
    with sample_documents() as sample:
        service = QueryService(sample.settings, sample.retriever, AnswerAgent(sample.llm))
        for case in cases:
            if rows:
                time.sleep(options.pause)
            request = QueryRequest(
                question=case.question, user_id=sample.user_id, chat_history=case.history
            )
            started = time.monotonic()
            try:
                response = service.ask(request)
            except ServiceError as exc:
                if exc.code == "LLM_NOT_CONFIGURED":
                    print("Set the API key of the LLM provider in .env first.")
                    return 1
                cause = type(exc.__cause__).__name__
                answer, problems = "", [f"{exc.code} ({cause})"]
            else:
                answer, problems = response.answer, find_problems(case, response)
            rows.append((case, answer, problems))
            print(
                f"{'FAIL' if problems else 'ok  '} {case.question}\n"
                f"       {answer} ({time.monotonic() - started:.1f} s)"
            )
            for problem in problems:
                print(f"       ! {problem}")

        passed = sum(not problems for _, _, problems in rows)
        print(f"\n{passed} of {len(rows)} as expected")
        if options.report:
            write_report(options.report, sample.settings.llm_model, rows)
    return 0 if passed == len(rows) else 1


if __name__ == "__main__":
    sys.exit(main())
