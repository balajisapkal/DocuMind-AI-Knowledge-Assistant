import pytest
from fastapi.testclient import TestClient


@pytest.mark.parametrize(
    ("path", "status", "code"),
    [
        ("/missing", 404, "NOT_FOUND"),
        ("/test/number?value=abc", 422, "VALIDATION_FAILED"),
        ("/test/expected-failure", 503, "LLM_UNAVAILABLE"),
        ("/test/crash", 500, "INTERNAL_ERROR"),
    ],
)
def test_failures_use_the_shared_format(
    client: TestClient, path: str, status: int, code: str
) -> None:
    response = client.get(path)
    body = response.json()

    assert response.status_code == status
    assert set(body) == {"timestamp", "status", "code", "message", "fieldErrors"}
    assert (body["status"], body["code"]) == (status, code)


def test_validation_error_names_the_field(client: TestClient) -> None:
    body = client.get("/test/number?value=abc").json()

    assert body["fieldErrors"][0]["field"] == "value"


def test_unexpected_error_hides_internal_detail(client: TestClient) -> None:
    assert "secret internal detail" not in client.get("/test/crash").text
