"""Entrypoint starting both the gRPC inference server (:50051) and FastAPI health server (:8000)."""

from __future__ import annotations

import logging
import signal
import threading

import uvicorn

from app.config import settings
from app.grpc_server import create_grpc_server
from app.http_server import create_http_app
from app.models.loader import OliveDiseaseModelEngine
from app.storage.minio_client import MinioImageStore

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s %(levelname)s [%(name)s] %(message)s",
)
logger = logging.getLogger(__name__)


def main() -> None:
    model_engine = OliveDiseaseModelEngine(settings)
    image_store = MinioImageStore(
        endpoint=settings.minio_endpoint,
        access_key=settings.minio_access_key,
        secret_key=settings.minio_secret_key,
        bucket=settings.minio_bucket,
        secure=settings.minio_secure,
    )

    grpc_server = create_grpc_server(
        image_store=image_store,
        model_engine=model_engine,
        host=settings.grpc_host,
        port=settings.grpc_port,
    )
    grpc_server.start()
    logger.info(
        "gRPC DiseaseInference server started on %s:%s (model=%s)",
        settings.grpc_host,
        settings.grpc_port,
        model_engine.model_version,
    )

    http_app = create_http_app(settings, model_engine)
    http_thread = threading.Thread(
        target=uvicorn.run,
        kwargs={
            "app": http_app,
            "host": settings.http_host,
            "port": settings.http_port,
            "log_level": "info",
        },
        daemon=True,
    )
    http_thread.start()

    def _shutdown(*_args) -> None:
        logger.info("Shutting down disease-inference-worker...")
        grpc_server.stop(grace=5)

    signal.signal(signal.SIGTERM, _shutdown)
    signal.signal(signal.SIGINT, _shutdown)
    grpc_server.wait_for_termination()


if __name__ == "__main__":
    main()
