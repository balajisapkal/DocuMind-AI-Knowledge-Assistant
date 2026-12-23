# DocuMind

Upload documents and ask questions about them. Answers come only from your documents, with citations.

**Status:** Phase 2 (authentication) of 7. Users can register, log in and log out.
Uploads and chat arrive in later phases: see the [plan](docs/plan.md) and
[requirement checklist](docs/requirements-checklist.md).

## Architecture

```
React (5173) --REST--> Spring Boot (8080) --> MySQL
                            |
                            '--REST + internal key--> FastAPI (8000) --> ChromaDB, LLM (later phases)
```

API contracts: [public](docs/contracts/public-api.yaml), [internal](docs/contracts/internal-api.yaml).

## Prerequisites

- JDK 17 and Maven 3.9+
- Python 3.13 (3.15 does not work yet: a ChromaDB dependency has no Windows build for it)
- Node.js 22.12+
- MySQL 8

## Setup (Windows PowerShell, from the repository root)

1. Create the database. In MySQL Workbench, or `mysql -u root -p`, run this with your own password:

   ```sql
   CREATE DATABASE documind CHARACTER SET utf8mb4;
   CREATE USER 'documind'@'localhost' IDENTIFIED BY 'choose-a-password';
   GRANT ALL PRIVILEGES ON documind.* TO 'documind'@'localhost';
   ```

2. Create `.env` and fill in `DB_PASSWORD`, `JWT_SECRET` and `RAG_INTERNAL_API_KEY`:

   ```powershell
   Copy-Item .env.example .env
   ```

3. Install dependencies:

   ```powershell
   py -3.13 -m venv rag-service\.venv
   rag-service\.venv\Scripts\python -m pip install -r rag-service\requirements-dev.txt
   npm install --prefix frontend
   ```

## Run

Use one terminal per service.

```powershell
cd rag-service; .venv\Scripts\uvicorn app.main:create_app --factory --port 8000
```

```powershell
cd backend; mvn spring-boot:run
```

```powershell
cd frontend; npm run dev
```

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
cd backend; mvn test
```

```powershell
cd frontend; npm test
```

## Environment variables

| Name | Used by | Purpose |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Backend | MySQL connection |
| `JWT_SECRET` | Backend | Signs login tokens, 32+ characters |
| `CORS_ALLOWED_ORIGINS` | Backend | Optional, default http://localhost:5173 |
| `RAG_INTERNAL_API_KEY` | Backend, RAG service | Shared key, 16+ characters |
| `RAG_SERVICE_URL` | Backend | Address of the RAG service |
| `LOG_LEVEL` | RAG service | DEBUG, INFO, WARNING or ERROR |
| `SERVER_PORT` | Backend | Optional, default 8080 |
| `BACKEND_URL` | Vite dev server | Optional, default http://localhost:8080 |
| `MYSQL_ROOT_PASSWORD` | Docker Compose | MySQL container |

`docker-compose.yml` is a draft with MySQL and ChromaDB only; the full stack follows in Phase 7.
