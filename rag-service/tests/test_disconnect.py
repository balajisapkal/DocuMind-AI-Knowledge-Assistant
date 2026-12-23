"""Needs a real server: the test client cannot drop a connection halfway through a request."""

import http.client
import socket
import threading
import time
from uuid import uuid4

import uvicorn

from app.core.config import Settings
from app.main import create_app
from tests.conftest import INTERNAL_KEY, FakeEmbedder


class BlockingEmbedder(FakeEmbedder):
    """Signals when embedding starts, then waits until the test lets it finish."""

    def __init__(self) -> None:
        self.started = threading.Event()
        self.release = threading.Event()

    def embed(self, texts: list[str]) -> list[list[float]]:
        self.started.set()
        self.release.wait(10)
        return super().embed(texts)


def test_closed_connection_stores_nothing(settings: Settings) -> None:
    embedder = BlockingEmbedder()
    app = create_app(settings, embedder)
    listener = socket.create_server(("127.0.0.1", 0))
    server = uvicorn.Server(uvicorn.Config(app, log_level="warning"))
    thread = threading.Thread(target=server.run, kwargs={"sockets": [listener]})
    thread.start()
    try:
        document_id, user_id = uuid4(), uuid4()
        fields = {"documentId": document_id, "userId": user_id, "filename": "a.txt"}
        body = "".join(
            f'--X\r\nContent-Disposition: form-data; name="{name}"\r\n\r\n{value}\r\n'
            for name, value in fields.items()
        )
        body += (
            '--X\r\nContent-Disposition: form-data; name="file"; filename="a"\r\n'
            "Content-Type: text/plain\r\n\r\nSome text\r\n--X--\r\n"
        )
        connection = http.client.HTTPConnection("127.0.0.1", listener.getsockname()[1])
        connection.request(
            "POST",
            "/ingest",
            body,
            {
                "X-Internal-Api-Key": INTERNAL_KEY,
                "Content-Type": "multipart/form-data; boundary=X",
            },
        )
        assert embedder.started.wait(10)

        connection.close()
        time.sleep(2)  # The endpoint looks for a disconnect once per second.
        embedder.release.set()
        time.sleep(0.5)

        assert app.state.ingestion._store.count(document_id, user_id) == 0
    finally:
        embedder.release.set()
        server.should_exit = True
        thread.join(10)
