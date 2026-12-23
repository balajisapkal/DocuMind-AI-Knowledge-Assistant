# DocuMind: guide for coding agents and contributors

DocuMind answers questions about a user's own documents, with citations.

| Folder | What | Stack | Tests |
|---|---|---|---|
| `backend/` | Public API, users, metadata, chat history | Java 17, Spring Boot 3.5, MySQL 8 | `mvn test` |
| `rag-service/` | Parsing, embeddings, search, agents, LLM | Python 3.13, FastAPI, LangChain | `pytest` |
| `frontend/` | Browser UI | React 18, Vite, Tailwind | `npm test` |
| `docs/` | Plan, API contracts, checklist | | |

Read the AGENTS.md in the service folder before changing that service.

## Rules

- The browser calls Spring Boot only. Spring Boot is the only caller of the RAG service.
- `docs/contracts/*.yaml` are the source of truth. Change the contract first, then both sides.
- Take `userId` from the JWT only, never from a request body or an LLM.
- All errors use the shared `ApiError` shape: timestamp, status, code, message, fieldErrors.
- Never commit secrets. Use `.env` (ignored) and keep `.env.example` current.
- No dummy data outside tests.

## Git

- One branch per task: `feature/...`, `fix/...`, `docs/...`. No direct work on `main`.
- Conventional commits: `feat(backend): add login endpoint`.
- Run the tests and review every diff before opening a pull request.
- Pull requests state `AI-assisted: yes/no` and a one-line prompt summary.
- Update `docs/requirements-checklist.md` when a requirement changes status.
