from uuid import uuid4

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.core.config import Settings
from app.core.errors import ServiceError
from app.main import create_app
from tests.conftest import INTERNAL_KEY, SAMPLE_PDF, FakeEmbedder

KEY = {"X-Internal-Api-Key": INTERNAL_KEY}


def ingest(client: TestClient, content: bytes, content_type: str, **overrides: str):
    form = {"documentId": str(uuid4()), "userId": str(uuid4()), "filename": "a.pdf"} | overrides
    response = client.post(
        "/ingest", headers=KEY, data=form, files={"file": ("upload", content, content_type)}
    )
    return response, form


def stored_metadata(app: FastAPI, document_id: str) -> list[dict]:
    collection = app.state.ingestion._store._collection
    return collection.get(where={"documentId": document_id}, include=["metadatas"])["metadatas"]


def test_ingest_stores_chunks_with_metadata(client: TestClient, app: FastAPI) -> None:
    response, form = ingest(client, SAMPLE_PDF.read_bytes(), "application/pdf", filename="नीति.pdf")

    assert response.status_code == 200
    assert response.json() == {"documentId": form["documentId"], "chunkCount": 2}
    metadata = sorted(stored_metadata(app, form["documentId"]), key=lambda m: m["chunkIndex"])
    assert metadata[1] == {
        "documentId": form["documentId"],
        "userId": form["userId"],
        "filename": "नीति.pdf",
        "page": 2,
        "chunkIndex": 2,
    }


def test_delete_removes_chunks_and_can_be_repeated(client: TestClient, app: FastAPI) -> None:
    _, form = ingest(client, b"Some text", "text/plain")
    url = f"/documents/{form['documentId']}?userId={form['userId']}"

    assert client.delete(url, headers=KEY).status_code == 204
    assert client.delete(url, headers=KEY).status_code == 204
    assert stored_metadata(app, form["documentId"]) == []


def test_unreadable_file_reports_the_reason(client: TestClient) -> None:
    response, _ = ingest(client, b"%PDF-broken", "application/pdf")

    assert response.status_code == 422
    assert response.json()["code"] == "UNREADABLE_FILE"


def test_invalid_ids_are_rejected(client: TestClient) -> None:
    response, _ = ingest(client, b"text", "text/plain", userId="not-a-uuid")

    assert response.status_code == 422
    assert response.json()["fieldErrors"][0]["field"] == "userId"


def test_both_endpoints_require_the_internal_key(client: TestClient) -> None:
    assert client.post("/ingest").status_code == 401
    assert client.delete(f"/documents/{uuid4()}?userId={uuid4()}").status_code == 401


@pytest.mark.parametrize(
    ("limits", "status", "code"),
    [
        ({"max_file_bytes": 5}, 413, "FILE_TOO_LARGE"),
        ({"ingest_timeout_seconds": -1}, 504, "INGESTION_TIMEOUT"),
    ],
)
def test_limits_are_enforced_and_store_nothing(
    settings: Settings, limits: dict, status: int, code: str
) -> None:
    app = create_app(settings.model_copy(update=limits), FakeEmbedder())
    with TestClient(app) as client:
        response, form = ingest(client, b"More than five bytes", "text/plain")

        assert response.status_code == status
        assert response.json()["code"] == code
        assert stored_metadata(app, form["documentId"]) == []


def test_ingestion_stops_when_the_caller_disconnects(client: TestClient, app: FastAPI) -> None:
    document_id = uuid4()
    # Still connected before the first batch, gone before the result is stored
    answers = iter([False, True])

    with pytest.raises(ServiceError) as caught:
        app.state.ingestion.ingest(
            b"text", "text/plain", "a.txt", document_id, uuid4(), lambda: next(answers)
        )

    assert caught.value.code == "INGESTION_CANCELLED"
    assert stored_metadata(app, str(document_id)) == []
