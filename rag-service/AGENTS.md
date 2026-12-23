# RAG service (FastAPI)

Python 3.13 (3.15 lacks ChromaDB dependencies on Windows), FastAPI, Pydantic, LangChain, LangGraph.

## Structure

- `app/api` routes only
- `app/core` settings, logging, errors, internal authentication
- `app/schemas` Pydantic request and response models
- `app/ingestion` parse, chunk, embed; `service.py` runs the pipeline
- `app/vectorstore` all ChromaDB access
- `prompts/` one prompt file per agent
- Added in later phases: `app/agents`, `app/graph`, `app/guardrails`, `app/llm`

## Conventions

- Type hints everywhere; `ruff` for linting and formatting.
- JSON uses camelCase, Python uses snake_case (see `schemas/base.py`).
- Every router except health depends on `require_internal_key`.
- Every ChromaDB call filters by `userId`. Never add one that does not.
- Slow work runs in threads: plain `def` endpoints or `run_in_threadpool`.
- Do not add `BaseHTTPMiddleware`: it hides client disconnects, which ingestion relies on.
- Tests never call a real LLM. Build the app with `create_app(settings, FakeEmbedder())`.
- Tests that need the real embedding model are marked `model` and skipped by default.

## Commands

- `.venv\Scripts\python -m pytest`, plus `-m model` after changing chunking or embedding
- `.venv\Scripts\ruff check . ; .venv\Scripts\ruff format .`
- `.venv\Scripts\uvicorn app.main:create_app --factory --reload`
