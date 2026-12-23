from uuid import UUID

import pytest
from fastapi.testclient import TestClient


def test_valid_request_id_is_echoed(client: TestClient) -> None:
    response = client.get("/health", headers={"X-Request-Id": "abc-123"})

    assert response.headers["X-Request-Id"] == "abc-123"


@pytest.mark.parametrize("supplied", ["", "has space", "x" * 65])
def test_invalid_request_id_is_replaced(client: TestClient, supplied: str) -> None:
    response = client.get("/health", headers={"X-Request-Id": supplied})

    assert UUID(response.headers["X-Request-Id"])
