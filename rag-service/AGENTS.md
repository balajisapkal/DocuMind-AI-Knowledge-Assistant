# RAG service (FastAPI)

Python 3.13 (3.15 lacks ChromaDB dependencies on Windows), FastAPI, Pydantic, LangChain, LangGraph.

## Structure

- `app/api` routes only
- `app/core` settings, logging with masking of personal data, errors, internal authentication
- `app/schemas` Pydantic request and response models
- `app/ingestion` parse, chunk, embed; `service.py` runs the pipeline
- `app/vectorstore` all ChromaDB access
- `app/llm` the only code that talks to an LLM provider
- `app/agents` agents, their tools and prompt loading
- `prompts/` one prompt file per agent
- `app/graph` the order of the agents
- `app/guardrails` checks before and after the agents

## Conventions

- Type hints everywhere; `ruff` for linting and formatting.
- JSON uses camelCase, Python uses snake_case (see `schemas/base.py`).
- Every router except health depends on `require_internal_key`.
- Every ChromaDB call filters by `userId`. Never add one that does not.
- Agent tools are created for one user. Never let an agent or LLM supply a user ID.
- Send user text and file names to the LLM as JSON data, never inside the system prompt.
- Do not log questions, queries or provider error messages.
- After changing the embedding model, chunking or retriever prompt, run `scripts/check_retrieval.py`.
- After changing any prompt or the LLM, run `scripts/check_answers.py` and read the answers.
- An answer without a citation from the supplied passages must never leave the service.
- Slow work runs in threads: plain `def` endpoints or `run_in_threadpool`.
- Do not add `BaseHTTPMiddleware`: it hides client disconnects, which ingestion relies on.
- Tests never call a real LLM. Build the app with `create_app(settings, FakeEmbedder(), FakeLlm())`.
- Tests that need the real embedding model are marked `model` and skipped by default.

## Commands

- `.venv\Scripts\python -m pytest`, plus `-m model` after changing chunking or embedding
- `.venv\Scripts\ruff check . ; .venv\Scripts\ruff format .`
- `.venv\Scripts\uvicorn app.main:create_app --factory --reload`
