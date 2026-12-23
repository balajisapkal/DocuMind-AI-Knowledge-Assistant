# RAG service (FastAPI)

Python 3.13 (3.15 lacks ChromaDB dependencies on Windows), FastAPI, Pydantic, LangChain, LangGraph.

## Structure

- `app/api` routes only
- `app/core` settings, logging, errors, internal authentication
- `app/schemas` Pydantic request and response models
- `prompts/` one prompt file per agent
- Added in later phases: `app/ingestion`, `app/vectorstore`, `app/agents`, `app/graph`, `app/guardrails`, `app/llm`

## Conventions

- Type hints everywhere; `ruff` for linting and formatting.
- JSON uses camelCase, Python uses snake_case (see `schemas/base.py`).
- Every router except health depends on `require_internal_key`.
- Tests never call a real LLM. Build the app with `create_app(settings)`.

## Commands

- `.venv\Scripts\python -m pytest`
- `.venv\Scripts\ruff check . ; .venv\Scripts\ruff format .`
- `.venv\Scripts\uvicorn app.main:create_app --factory --reload`
