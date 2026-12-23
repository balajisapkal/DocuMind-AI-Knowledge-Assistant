# Requirement tracking checklist

Status: Done (implemented and verified), Partial, or Planned.

| ID | Requirement | Phase | Status | Evidence |
|---|---|---|---|---|
| F1 | Register and log in with JWT | 2 | Done | `AuthApiTest`, `AuthServiceTest`, `TokenServiceTest`, `auth.test.jsx`; checked in the browser on MySQL |
| F2 | Upload, list, delete PDF/TXT, max 10 MB | 3 | Done | `DocumentApiTest`, `UploadValidatorTest`, `documents.test.jsx`; checked in the browser and API on MySQL |
| F3 | Automatic ingestion with visible status | 3 | Done | `IngestionWorkerTest`, `test_documents_api.py`, `test_chunker.py`, `test_disconnect.py`; sample PDF reaches Ready |
| F4 | Ask about all documents or one | 5, 6 | Planned | |
| F5 | Citations or honest "could not find" | 5 | Planned | |
| F6 | Chat history per user, visible in the UI | 5, 6 | Planned | |
| F7 | Two-agent pipeline | 4, 5 | Partial | Retriever Agent: `test_retriever.py`, `check_retrieval.py --no-llm` 11 of 11. Not yet run with a real LLM |
| F8 | Guardrails (rows below) | 3-6 | Planned | |
| F9 | Global error handling, validation, HTTP codes | 1+ | Partial | Shared error format in both services, including 401/403 from the security filters; endpoint cases follow with each feature |
| S1 | Conversation memory | 5 | Planned | |

## Guardrails (§6)

| Guardrail | Phase | Status |
|---|---|---|
| Reject empty or >1000-character questions (both services) | 5 | Planned |
| Detect prompt injection, refuse politely | 5, 6 | Planned |
| PDF/TXT only, max 10 MB | 3 | Done |
| ~20 chat requests per minute per user | 6 | Planned |
| Filter every vector search by userId | 4 | Done (`test_store.py`, `test_retriever.py`) |
| Score threshold; document text is data only | 4, 5 | Partial (threshold 0.5 done; Answer Agent prompt in Phase 5) |
| Answer from context only, at least one citation | 5 | Planned |
| Never reveal prompts or keys; cap answer length | 5, 6 | Planned |
| Mask emails and phone numbers in logs | 6 | Planned |
| Timeouts and friendly errors when RAG or LLM is down | 1, 5 | Partial (Spring to RAG client) |

## Deliverables (§11)

| Deliverable | Phase | Status |
|---|---|---|
| Git repository with meaningful history | 1+ | Partial (local; no GitHub remote yet) |
| README | 1, 7 | Partial |
| Postman collection or OpenAPI | 1, 7 | Partial (contracts written) |
| JUnit, pytest and frontend tests | 1+ | Partial |
| docker-compose.yml, one command | 7 | Partial (draft: MySQL and ChromaDB; not run, Docker missing) |
| Agent prompt files, guardrail results | 4-7 | Partial (`retriever_agent.md`) |
| AGENTS.md | 1 | Done |
| AI usage report | 7 | Planned |
| Demo and code walkthrough | 7 | Planned |
