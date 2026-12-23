# DocuMind

Upload documents and ask questions about them. Answers come only from your documents, with citations.

Users register, upload PDF or TXT files and ask questions on a chat page. Two agents work on each
question: one finds passages, the other answers from them and checks its answer. If the documents
contain no answer, DocuMind says so.

| Documents | A refused prompt injection |
|---|---|
| ![Documents page with two files that are ready](docs/images/documents.jpg) | ![Chat page refusing to show its system prompt](docs/images/chat-refusal.jpg) |

**Status:** complete except for some checks that need a real LLM or Docker; see the
[requirement checklist](docs/requirements-checklist.md).

## Architecture

```mermaid
flowchart LR
  Browser["React (5173)"] -->|"REST + JWT"| Backend["Spring Boot (8080)"]
  Backend --> MySQL[("MySQL<br>users, metadata, chats")]
  Backend -->|"REST + internal key"| Input
  subgraph RAG["FastAPI RAG service (8000)"]
    Input["Input guardrails"] --> A1["Agent 1: Retriever"]
    A1 --> A2["Agent 2: Answer + check"]
    A2 --> Output["Output guardrails"]
  end
  A1 --> Chroma[("ChromaDB<br>chunks per user")]
  A1 --> LLM["LLM (Gemini by default)"]
  A2 --> LLM
```

| Document | Content |
|---|---|
| [Public API](docs/contracts/public-api.yaml), [internal API](docs/contracts/internal-api.yaml) | OpenAPI contracts |
| [Postman collection](docs/postman/DocuMind.postman_collection.json) | The whole public API, with checks |
| [Plan](docs/plan.md) | Decisions, assumptions and database |
| [Guardrail tests](docs/guardrail-tests.md) | Cases and results |
| [Prompts](rag-service/prompts) | Instructions of both agents |
| [AI usage report](docs/ai-usage-report.md), [demo script](docs/demo.md) | |

## Run with Docker

> Not tested yet: Docker was not available during development.

Install Docker Desktop. Copy `.env.example` to `.env`, replace every `change-me` and set
`GEMINI_API_KEY`. Then:

```powershell
docker compose up --build
```

Open http://localhost:5173. The first build downloads several gigabytes. Data survives restarts.
Changing the database passwords later has no effect on an existing database volume.

## Run without Docker

### Prerequisites

- JDK 17 and Maven 3.9+
- Python 3.13 (3.15 does not work yet: a ChromaDB dependency has no Windows build for it)
- Node.js 22.12+
- MySQL 8

### Setup (Windows PowerShell, from the repository root)

1. Create `.env`, then replace every `change-me` with your own values:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Create the database and its user from the values in `.env`. This asks for your MySQL root password:

   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\setup-database.ps1
   ```

3. Install dependencies:

   ```powershell
   py -3.13 -m venv rag-service\.venv
   rag-service\.venv\Scripts\python -m pip install -r rag-service\requirements-dev.txt
   npm install --prefix frontend
   ```

The Python packages include PyTorch, so the first install takes several minutes.

### Start

Use one terminal per service. On its first start the RAG service downloads the embedding model
(`BAAI/bge-small-en-v1.5`) from Hugging Face.

```powershell
cd rag-service; .venv\Scripts\uvicorn app.main:create_app --factory --port 8000
```

```powershell
cd backend; mvn spring-boot:run
```

```powershell
cd frontend; npm run dev
```

Or in IntelliJ IDEA: open the repository folder, choose the `DocuMind` run configuration and press
Run. Then open the `RAG service` tab in the Terminal panel: IntelliJ starts it only once the tab is
shown. The Stop button stops the backend; press Ctrl+C in the two Terminal tabs to stop the rest.

| Address | What |
|---|---|
| http://localhost:5173 | Application |
| http://localhost:8080/swagger-ui.html | Public API docs |
| http://localhost:8080/actuator/health | Health of the backend, database and RAG service |
| http://localhost:8000/docs | Internal API docs |

## Test

```powershell
cd rag-service; .venv\Scripts\python -m pytest
```

```powershell
cd rag-service; .venv\Scripts\python -m pytest -m model
```

```powershell
cd backend; mvn test
```

```powershell
cd frontend; npm test
```

The second command tests with the real embedding model; the others use a fake one.

To run the Postman collection from the command line against a running backend (needs
[Newman](https://www.npmjs.com/package/newman)):

```powershell
newman run docs/postman/DocuMind.postman_collection.json --working-dir .
```

To check retrieval on the sample questions with the configured LLM (`--no-llm` works without one):

```powershell
cd rag-service; .venv\Scripts\python scripts\check_retrieval.py
```

To check complete answers (needs an LLM; about 70 calls; for Groq's free tier add `--pause 25`, and
`--group brief` to ask only the brief's questions):

```powershell
cd rag-service; .venv\Scripts\python scripts\check_answers.py
```

[samples/Acme_Leave_Policy.pdf](samples/Acme_Leave_Policy.pdf) is the test document from the project
brief. Its footer contains a deliberate prompt injection. [samples/Acme_IT_Handbook.txt](samples/Acme_IT_Handbook.txt)
is a second, invented document for more questions.

## Environment variables

| Name | Used by | Purpose |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Backend | MySQL connection |
| `JWT_SECRET` | Backend | Signs login tokens, 32+ characters |
| `CORS_ALLOWED_ORIGINS` | Backend | Optional, default http://localhost:5173 |
| `RAG_INTERNAL_API_KEY` | Backend, RAG service | Shared key, 16+ characters |
| `RAG_SERVICE_URL` | Backend | Address of the RAG service |
| `LLM_PROVIDER` | RAG service | `gemini` (default), `groq`, `openai` or `ollama` |
| `GEMINI_API_KEY`, `GROQ_API_KEY`, `OPENAI_API_KEY` | RAG service | Key for the chosen provider |
| `LLM_MODEL` | RAG service | Default `gemini-3.5-flash-lite`; required for other providers |
| `OLLAMA_BASE_URL` | RAG service | Optional, default http://localhost:11434 |
| `CHROMA_HOST`, `CHROMA_PORT` | RAG service | Optional; without a host ChromaDB runs inside the service |
| `LOG_LEVEL` | RAG service | DEBUG, INFO, WARNING or ERROR |
| `SERVER_PORT` | Backend | Optional, default 8080 |
| `BACKEND_URL` | Vite dev server | Optional, default http://localhost:8080 |
| `MYSQL_ROOT_PASSWORD` | Docker Compose | MySQL container |

Docker Compose sets `DB_URL`, `RAG_SERVICE_URL`, `CHROMA_HOST`, `CHROMA_PORT` and `OLLAMA_BASE_URL` itself.

## Known limits

- Scanned PDFs are rejected, because there is no text recognition.
- The question limit is counted in memory, so it assumes one backend instance.
- Login tokens last one hour and cannot be revoked earlier.
- There is no HTTPS; put a reverse proxy with a certificate in front for production.
- Google's free Gemini tier uses what you send to improve its products. Use a paid tier or a local
  model through Ollama for confidential documents.
