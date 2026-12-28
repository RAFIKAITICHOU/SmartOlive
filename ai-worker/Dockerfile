FROM python:3.12-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    PYTHONPATH=/app \
    YOLO_CONFIG_DIR=/tmp/ultralytics \
    MPLCONFIGDIR=/tmp/matplotlib

WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl libgl1 libglib2.0-0 \
    && rm -rf /var/lib/apt/lists/* \
    && addgroup --system worker \
    && adduser --system --ingroup worker worker

# Exact versions + SHA-256 hashes of requirements.txt and requirements-ml.txt
# (CPU build of PyTorch, much smaller than the CUDA one)
COPY ai-worker/requirements.lock ./requirements.lock
RUN --mount=type=cache,target=/root/.cache/pip pip install --default-timeout=300 --retries=5 \
        --require-hashes --only-binary :all: \
        --extra-index-url https://download.pytorch.org/whl/cpu \
        -r requirements.lock

COPY proto/ ./proto/
COPY ai-worker/app/ ./app/

# Generate gRPC Python stubs from the shared proto contract
RUN mkdir -p /app/app/generated \
    && python -m grpc_tools.protoc \
       -I./proto \
       --python_out=./app/generated \
       --grpc_python_out=./app/generated \
       ./proto/disease_inference.proto \
    && sed -i 's/^import disease_inference_pb2 as/from app.generated import disease_inference_pb2 as/' ./app/generated/disease_inference_pb2_grpc.py \
    && touch /app/app/__init__.py /app/app/generated/__init__.py /app/app/models/__init__.py /app/app/storage/__init__.py \
    && mkdir -p /app/weights \
    && chown -R worker:worker /app

USER worker

EXPOSE 50051 8000

HEALTHCHECK --interval=15s --timeout=5s --start-period=20s --retries=5 \
  CMD curl -fsS http://localhost:8000/health || exit 1

CMD ["python", "-m", "app.main"]
