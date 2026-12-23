"""Access to the chat model. The provider is chosen by configuration."""

import logging
from http import HTTPStatus

from langchain_core.language_models import BaseChatModel
from langchain_core.messages import HumanMessage, SystemMessage
from pydantic import BaseModel, ValidationError

from app.core.config import Settings
from app.core.errors import ServiceError

logger = logging.getLogger("documind.llm")

_GROQ_URL = "https://api.groq.com/openai/v1"


class LlmClient:
    def __init__(self, model: BaseChatModel | None) -> None:
        """Without a model, documents can still be managed but questions cannot be answered."""
        self._model = model

    def complete(self, system: str, user: str) -> str:
        """Returns the reply as plain text. Raises ServiceError if there is none."""
        if self._model is None:
            raise _unavailable("LLM_NOT_CONFIGURED")
        try:
            reply = self._model.invoke([SystemMessage(system), HumanMessage(user)])
        except Exception as exc:  # every provider has its own error types
            # The message is not logged: it can contain the prompt.
            logger.warning("LLM call failed: %s", type(exc).__name__)
            if _is_timeout(exc):
                raise ServiceError(
                    HTTPStatus.GATEWAY_TIMEOUT,
                    "LLM_TIMEOUT",
                    "The assistant took too long to respond. Please try again.",
                ) from exc
            if getattr(exc, "status_code", None) == HTTPStatus.TOO_MANY_REQUESTS:
                raise ServiceError(
                    HTTPStatus.SERVICE_UNAVAILABLE,
                    "LLM_RATE_LIMITED",
                    "The assistant is busy. Please wait a minute and try again.",
                ) from exc
            raise _unavailable("LLM_UNAVAILABLE") from exc
        return reply.text.strip()

    def complete_json[T: BaseModel](self, system: str, user: str, reply_type: type[T]) -> T:
        """Like complete, for prompts that ask for one JSON object."""
        reply = self.complete(system, user)
        # Models often wrap JSON in a code block or add a sentence around it.
        start, end = reply.find("{"), reply.rfind("}")
        try:
            return reply_type.model_validate_json(reply[start : end + 1])
        except ValidationError as exc:
            logger.warning("LLM reply was not valid %s JSON", reply_type.__name__)
            raise _unavailable("LLM_INVALID_REPLY") from exc


def create_llm_client(settings: Settings) -> LlmClient:
    model = _create_model(settings)
    if model is None:
        logger.warning("No API key for LLM provider %s", settings.llm_provider)
    return LlmClient(model)


def _create_model(settings: Settings) -> BaseChatModel | None:
    name = settings.llm_model
    timeout = settings.llm_timeout_seconds

    # Imported when needed, because each provider package is slow to load.
    if settings.llm_provider == "ollama":
        from langchain_ollama import ChatOllama

        return ChatOllama(
            model=name, base_url=settings.ollama_base_url, client_kwargs={"timeout": timeout}
        )
    if settings.llm_provider == "openai":
        if settings.openai_api_key is None:
            return None
        from langchain_openai import ChatOpenAI

        return ChatOpenAI(
            model=name, api_key=settings.openai_api_key, timeout=timeout, max_retries=1
        )
    if settings.llm_provider == "groq":
        if settings.groq_api_key is None:
            return None
        from langchain_openai import ChatOpenAI

        # Groq offers the OpenAI API. No retries: its low limits ask for waits of up to a
        # minute, longer than a question may take.
        return ChatOpenAI(
            model=name,
            base_url=_GROQ_URL,
            api_key=settings.groq_api_key,
            timeout=timeout,
            max_retries=0,
            # These models think before they answer; less of it saves time and tokens.
            reasoning_effort="low" if name.startswith("openai/gpt-oss") else None,
        )
    if settings.gemini_api_key is None:
        return None
    from langchain_google_genai import ChatGoogleGenerativeAI

    return ChatGoogleGenerativeAI(
        model=name, api_key=settings.gemini_api_key, timeout=timeout, max_retries=1
    )


def _is_timeout(exc: BaseException | None) -> bool:
    """Providers wrap the original error, so its causes are checked as well."""
    while exc is not None:
        if isinstance(exc, TimeoutError) or "Timeout" in type(exc).__name__:
            return True
        exc = exc.__cause__ or exc.__context__
    return False


def _unavailable(code: str) -> ServiceError:
    return ServiceError(
        HTTPStatus.SERVICE_UNAVAILABLE,
        code,
        "The assistant is temporarily unavailable. Please try again later.",
    )
