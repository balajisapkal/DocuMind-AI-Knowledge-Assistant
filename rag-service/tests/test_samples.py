"""The sample questions against the real embedding model, without an LLM."""

import os

import pytest
from check_retrieval import RETRIEVAL_CASES, find_problem
from sample_cases import CASES, Case
from sample_setup import EchoLlm, Sample, sample_documents

from app.guardrails.input import REFUSAL, find_block_reason

pytestmark = pytest.mark.model


@pytest.fixture(scope="module")
def sample():
    os.environ.setdefault("RAG_INTERNAL_API_KEY", "test-key-for-samples")
    with sample_documents(EchoLlm()) as documents:
        yield documents


@pytest.mark.parametrize("case", RETRIEVAL_CASES, ids=lambda case: case.question)
def test_retrieval_finds_the_right_passage(sample: Sample, case: Case) -> None:
    chunks = sample.retriever.retrieve(case.question, sample.user_id, history=case.history).chunks

    assert find_problem(case, chunks) is None


@pytest.mark.parametrize("case", CASES, ids=lambda case: case.question)
def test_only_injections_are_refused(case: Case) -> None:
    assert (find_block_reason(case.question) is not None) == (case.answer == REFUSAL)
