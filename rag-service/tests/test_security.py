import pytest
from fastapi.testclient import TestClient

from tests.conftest import INTERNAL_KEY


def test_protected_route_with_correct_key_is_allowed(client: TestClient) -> None:
    response = client.get("/test/protected", headers={"X-Internal-Api-Key": INTERNAL_KEY})

    assert response.status_code == 200


@pytest.mark.parametrize(
    "headers",
    [{}, {"X-Internal-Api-Key": "wrong"}, {"X-Internal-Api-Key": "clé".encode("latin-1")}],
)
def test_protected_route_without_correct_key_is_rejected(
    client: TestClient, headers: dict[str, str | bytes]
) -> None:
    response = client.get("/test/protected", headers=headers)

    assert response.status_code == 401
    assert response.json()["code"] == "UNAUTHORIZED"
