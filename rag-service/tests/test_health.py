from fastapi.testclient import TestClient


def test_health_without_key_returns_ok(client: TestClient) -> None:
    response = client.get("/health")

    assert response.status_code == 200
    assert response.json() == {
        "status": "ok",
        "service": "documind-rag-service",
        "version": "0.1.0",
    }
