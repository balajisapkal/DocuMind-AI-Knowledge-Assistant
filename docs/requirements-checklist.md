# Requirement tracking checklist

Status: Done (implemented and verified), Partial, or Planned.

| ID | Requirement | Phase | Status | Evidence |
|---|---|---|---|---|
| F1 | Register and log in with JWT | 2 | Done | `AuthApiTest`, `AuthServiceTest`, `TokenServiceTest`, `auth.test.jsx`; checked in the browser on MySQL |
| F2 | Upload, list, delete PDF/TXT, max 10 MB | 3 | Done | `DocumentApiTest`, `UploadValidatorTest`, `documents.test.jsx`; checked in the browser and API on MySQL |
| F3 | Automatic ingestion with visible status | 3 | Done | `IngestionWorkerTest`, `test_documents_api.py`, `test_chunker.py`, `test_disconnect.py`; sample PDF reaches Ready |
| F4 | Ask about all documents or one | 5, 6 | Done | `ChatApiTest`, `test_query_api.py`, `chat.test.jsx`; checked in the browser on MySQL |
| F5 | Citations or honest "could not find" | 5 | Partial | `test_answerer.py`, `test_query_api.py`. Answers of a real LLM not yet checked (`check_answers.py`) |
| F6 | Chat history per user, visible in the UI | 5, 6 | Done | `ChatApiTest`, `chat.test.jsx`; checked in the browser on MySQL |
| F7 | Two-agent pipeline | 4, 5 | Partial | LangGraph flow of both agents: `test_retriever.py`, `test_answerer.py`, `test_query_api.py`; `check_retrieval.py --no-llm` 11 of 11. Not yet run with a real LLM |
| F8 | Guardrails (rows below) | 3-6 | Partial | |
| F9 | Global error handling, validation, HTTP codes | 1+ | Done | Shared error format in both services; 400, 401, 404, 409, 413, 415, 429, 503 and 504 covered in `*ApiTest`, `RestRagServiceClientTest` and `test_query_api.py` |
| S1 | Conversation memory | 5 | Partial | Last 6 messages: `ChatApiTest`, `test_query_api.py`. Not yet run with a real LLM |

## Guardrails (§6)

| Guardrail | Phase | Status |
|---|---|---|
| Reject empty or >1000-character questions (both services) | 5 | Done (`ChatApiTest`, `test_query_api.py`) |
| Detect prompt injection, refuse politely | 5, 6 | Partial (direct: `test_input_guardrail.py`; hidden in documents: prompts and check written, not yet run with a real LLM) |
| PDF/TXT only, max 10 MB | 3 | Done |
| ~20 chat requests per minute per user | 6 | Done (`ChatRateLimiterTest`, `ChatApiTest`; checked live) |
| Filter every vector search by userId | 4 | Done (`test_store.py`, `test_retriever.py`) |
| Score threshold; document text is data only | 4, 5 | Partial (threshold and JSON separation tested; prompts not yet run with a real LLM) |
| Answer from context only, at least one citation | 5 | Partial (citation enforced in code; support check needs a real LLM run) |
| Never reveal prompts or keys; cap answer length | 5, 6 | Done (`test_output_guardrail.py`, `test_query_api.py`) |
| Mask emails and phone numbers in logs | 6 | Done (`MaskingPatternLayoutTest`, `test_masking.py`) |
| Timeouts and friendly errors when RAG or LLM is down | 1, 5 | Done (`RestRagServiceClientTest`, `ChatApiTest`, `test_llm_client.py`, `test_query_api.py`; checked live) |
| Adversarial test questions, five per member | 5, 7 | Partial (`test_input_guardrail.py`, `ChatApiTest`, `check_answers.py`; the team adds its own) |

## Deliverables (§11)

| Deliverable | Phase | Status |
|---|---|---|
| Git repository with meaningful history | 1+ | Partial (local; no GitHub remote yet) |
| README | 1, 7 | Partial |
| Postman collection or OpenAPI | 1, 7 | Partial (contracts written) |
| JUnit, pytest and frontend tests | 1+ | Partial |
| docker-compose.yml, one command | 7 | Partial (draft: MySQL and ChromaDB; not run, Docker missing) |
| Agent prompt files, guardrail results | 4-7 | Partial (`retriever_agent.md`, `answer_agent.md`, `answer_agent_check.md`) |
| AGENTS.md | 1 | Done |
| AI usage report | 7 | Planned |
| Demo and code walkthrough | 7 | Planned |
