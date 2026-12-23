# DocuMind development plan

Approved before Phase 1. "§" refers to sections of the project brief (DocuMind-AI.pdf).

## Decisions where the brief conflicts or is silent

| # | Finding | Decision |
|---|---|---|
| 1 | §4 asks for ~500-token chunks; all-MiniLM reads only 256 tokens | Embed with `BAAI/bge-small-en-v1.5` (512 tokens, local, free) |
| 2 | §4 says 500 tokens, the §9 example prompt says 500 characters | Follow §4: 500 tokens, 50 overlap |
| 3 | Follow-up memory is "should have", but §11 requires sample query 10 in the demo | Mandatory |
| 4 | `/api/chat` has no conversation ID | Optional `conversationId`; new `GET /api/chat/history/{id}` |
| 5 | Internal delete carries no user ID | Required `userId` query parameter |
| 6 | 30 s timeout, but one question can need 3-4 LLM calls | 30 s for the whole question; ingestion has its own limit (45 min in Python, 50 in Spring), because 10 MB of plain text takes about 16 minutes on a laptop CPU |
| 7 | Scanned PDFs contain no text; OCR is not requested | Mark FAILED with a clear reason |
| 8 | Spring Boot 3 and React 18 are past active support | Follow the brief; upgrade is a production follow-up |

Other assumptions:

- One role only: a user who sees nothing but their own data. No admin.
- The original file is deleted after ingestion; chunks and metadata remain.
- Deleting a document keeps old answers and their source names.
- Blocked questions are saved in history but never sent to the LLM as memory.
- JWTs last 1 hour; there is no refresh token.
- Duplicate uploads are allowed.
- Documents left PROCESSING by a restart become FAILED.
- Minimum similarity score is 0.5. On the sample documents relevant questions scored 0.56 or more
  (lowest in the IT handbook, whose chunks cover several topics) and unrelated ones 0.50 or less.
  The margin is small, so measure again with real documents. Near misses overlap with real matches (resignation notice: 0.65), so
  the Answer Agent must reject those.
- An answer costs three LLM calls: rewrite, draft, check. The check sees only the cited passages.
  A failed check gives "could not find", never an unchecked answer.
- If no answer can be produced (timeout, LLM down), nothing is saved to the history.
- Refused questions are shown in the history but never sent to the agents as memory.
- Chat is limited to 20 questions in any 60 seconds per user (`documind.chat.questions-per-minute`).
  The count is kept in memory, so several backend instances would each allow the full limit.
- Both services mask emails and phone numbers in finished log lines, stack traces included.
- LLM provider defaults to Gemini and is swappable (Groq, OpenAI, Ollama).

## Security decisions

- `userId` comes only from the JWT and is applied to searches by code, never by the LLM.
- Files are checked by content, not only by extension.
- Document text is delimited in prompts and treated as data.
- Code checks that every citation matches a retrieved chunk.
- Spring Boot authenticates to the RAG service with a shared key.
- IDs are UUIDs, so resetting MySQL without ChromaDB cannot link new documents to old vectors.

## Database

| Table | Columns |
|---|---|
| `users` | id, name, email (unique), password_hash, created_at |
| `documents` | id, user_id, filename, content_type, size_bytes, status, chunk_count, error_message, created_at, updated_at |
| `conversations` | id, user_id, document_id (nullable), title, created_at, updated_at |
| `messages` | id, conversation_id, role, content, grounded, blocked, block_reason, created_at |
| `message_sources` | id, message_id, document_id (nullable), document_name, page, chunk_index, score |

ChromaDB metadata per chunk: userId, documentId, filename, page, chunkIndex. Chunks never cross pages.

## Roadmap

| Phase | Outcome |
|---|---|
| 1. Foundation | Three running skeletons, agreed contracts |
| 2. Authentication | Register and log in end to end |
| 3. Documents and ingestion | Upload through to READY |
| 4. Retriever Agent | Correct chunks, isolated by user |
| 5. Answer Agent and chat API | Cited answers, history, memory |
| 6. Chat UI and hardening | Full user workflow, all guardrails |
| 7. QA and delivery | All §11 deliverables |
| 8. Stretch | Decided after Phase 7 |

Each phase has its own feature branch and ends with passing tests, a Swagger/UI check,
an updated [checklist](requirements-checklist.md) and a review.
