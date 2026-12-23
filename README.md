<div align="center">

# DocuMind

**Ask questions about your own documents and get answers with their sources.**

<p>
  <a href="https://github.com/balajisapkal/DocuMind-AI-Knowledge-Assistant/actions/workflows/ci.yml"><img alt="CI status" src="https://github.com/balajisapkal/DocuMind-AI-Knowledge-Assistant/actions/workflows/ci.yml/badge.svg"></a>
  <a href="LICENSE"><img alt="MIT licence" src="https://img.shields.io/badge/licence-MIT-blue"></a>
  <img alt="Java 17" src="https://img.shields.io/badge/Java-17-E76F00?logo=openjdk&logoColor=white">
  <img alt="Spring Boot 3.5" src="https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?logo=springboot&logoColor=white">
  <img alt="Python 3.13" src="https://img.shields.io/badge/Python-3.13-3776AB?logo=python&logoColor=white">
  <img alt="FastAPI RAG service" src="https://img.shields.io/badge/FastAPI-RAG_service-009688?logo=fastapi&logoColor=white">
  <img alt="React 18" src="https://img.shields.io/badge/React-18-20232A?logo=react&logoColor=61DAFB">
  <img alt="MySQL 8" src="https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white">
</p>

[Features](#features) · [Architecture](#architecture) · [Getting started](#getting-started) ·
[Testing](#testing) · [Documentation](#documentation)

<img alt="Two answers about leave rules, each naming the document and page it comes from" src="docs/images/chat-answer.jpg" width="800">

</div>

DocuMind is a full-stack knowledge assistant. Upload PDF or TXT files and ask questions in plain
language. One AI agent finds the relevant passages, a second one writes the answer and checks it
against them. If your documents do not contain the answer, DocuMind says so instead of guessing.

## Features

- **Answers with sources:** every answer names the document and page it comes from.
- **Honest when it does not know:** unsupported answers are rejected before you see them.
- **Follow-up questions:** "How long is maternity leave?", then simply "And paternity?".
- **Private by design:** each user can search and see only their own documents and conversations.
- **Guardrails:** direct prompt injections are refused, document text is treated as data, output is
  checked for leaks, and questions are rate limited.
- **Your choice of model:** Gemini, Groq, OpenAI or a local model through Ollama.

| Documents | A refused prompt injection |
|---|---|
| ![Documents page with two files that are ready](docs/images/documents.jpg) | ![Chat page refusing to show its system prompt](docs/images/chat-refusal.jpg) |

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

1. The browser talks only to Spring Boot, which handles login, documents and chat history.
2. An uploaded file is split into chunks, turned into embeddings and stored in ChromaDB per user.
3. The **Retriever agent** rewrites the question and searches the user's chunks. Weak matches are
   dropped.
4. The **Answer agent** writes an answer from those chunks only, then checks it against the chunks
   it cites.

| Part | Technology |
|---|---|
| Frontend | React 18, Vite, Tailwind CSS |
| Backend | Java 17, Spring Boot 3.5, Spring Security with JWT, JPA, Flyway |
| RAG service | Python 3.13, FastAPI, LangChain, LangGraph, sentence-transformers |
| Storage | MySQL 8, ChromaDB |
| Quality | JUnit, pytest, Vitest, Postman, GitHub Actions |

### Project structure

```text
.
├── backend/        Public API, users, document metadata, chat history (Spring Boot)
├── rag-service/    Parsing, embeddings, search, agents and their prompts (FastAPI)
├── frontend/       Browser interface (React)
├── docs/           API contracts, plan, requirement checklist, guardrail results
├── samples/        Documents for trying the application
├── scripts/        Local database setup
├── .github/        CI workflow, issue and pull request templates
└── .run/           IntelliJ IDEA run configurations
```

## Getting started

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

To try it, register, upload [samples/Acme_Leave_Policy.pdf](samples/Acme_Leave_Policy.pdf) and ask
"Can I carry forward unused leave?".

### Docker

> Not tested yet: Docker was not available during development.

Install Docker Desktop. Copy `.env.example` to `.env`, replace every `change-me` and set
`GEMINI_API_KEY`. Then:

```powershell
docker compose up --build
```

Open http://localhost:5173. The first build downloads several gigabytes. Data survives restarts.
Changing the database passwords later has no effect on an existing database volume.

## Configuration

All settings come from `.env`, which Git ignores.

<details>
<summary>Environment variables</summary>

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

</details>

## Testing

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

## Documentation

| Document | Content |
|---|---|
| [Public API](docs/contracts/public-api.yaml), [internal API](docs/contracts/internal-api.yaml) | OpenAPI contracts |
| [Postman collection](docs/postman/DocuMind.postman_collection.json) | The whole public API, with checks |
| [Plan](docs/plan.md) | Decisions, assumptions and database |
| [Guardrail tests](docs/guardrail-tests.md) | Cases and results |
| [Prompts](rag-service/prompts) | Instructions of both agents |
| [AI usage report](docs/ai-usage-report.md), [demo script](docs/demo.md) | |
| [Requirement checklist](docs/requirements-checklist.md) | What is done and what is still open |

## Known limits

- The Docker setup has not been run yet, and some guardrail questions have not been tried with a
  real model; see the [requirement checklist](docs/requirements-checklist.md).
- Scanned PDFs are rejected, because there is no text recognition.
- The question limit is counted in memory, so it assumes one backend instance.
- Login tokens last one hour and cannot be revoked earlier.
- There is no HTTPS; put a reverse proxy with a certificate in front for production.
- Google's free Gemini tier uses what you send to improve its products. Use a paid tier or a local
  model through Ollama for confidential documents.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Report security problems as described in
[SECURITY.md](SECURITY.md).

## Licence

[MIT](LICENSE). Most of the code was written with Claude Code; see the
[AI usage report](docs/ai-usage-report.md).
