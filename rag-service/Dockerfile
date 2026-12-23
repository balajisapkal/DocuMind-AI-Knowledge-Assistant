FROM python:3.13-slim
ENV PYTHONUNBUFFERED=1 PYTHONDONTWRITEBYTECODE=1 HF_HOME=/opt/models
WORKDIR /app

COPY requirements.txt .
# The CPU build of PyTorch first; the default Linux build adds gigabytes of GPU libraries.
RUN pip install --no-cache-dir torch --index-url https://download.pytorch.org/whl/cpu \
    && pip install --no-cache-dir -r requirements.txt

# Part of the image, so that the service starts without an internet connection.
# Keep the name in step with embedding_model in app/core/config.py.
RUN python -c "from sentence_transformers import SentenceTransformer; SentenceTransformer('BAAI/bge-small-en-v1.5')"
ENV HF_HUB_OFFLINE=1

COPY app app
COPY prompts prompts
RUN useradd --system --uid 10001 documind && chmod -R a+rX /opt/models
USER documind
EXPOSE 8000
CMD ["uvicorn", "app.main:create_app", "--factory", "--host", "0.0.0.0", "--port", "8000"]
