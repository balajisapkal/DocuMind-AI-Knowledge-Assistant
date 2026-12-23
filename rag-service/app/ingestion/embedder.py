"""Turns text into vectors with a local model."""

from threading import Lock
from typing import Protocol

from sentence_transformers import SentenceTransformer


class Embedder(Protocol):
    batch_size: int

    def count_tokens(self, text: str) -> int: ...

    def embed(self, texts: list[str]) -> list[list[float]]: ...


class SentenceTransformerEmbedder:
    def __init__(self, model_name: str, batch_size: int) -> None:
        self.batch_size = batch_size
        self._model = SentenceTransformer(model_name, device="cpu")
        # The model's tokenizer must not be used by two threads at once.
        self._lock = Lock()

    def count_tokens(self, text: str) -> int:
        with self._lock:
            return len(self._model.tokenizer.tokenize(text))

    def embed(self, texts: list[str]) -> list[list[float]]:
        with self._lock:
            vectors = self._model.encode(
                texts,
                batch_size=self.batch_size,
                normalize_embeddings=True,
                show_progress_bar=False,
            )
        return vectors.tolist()
