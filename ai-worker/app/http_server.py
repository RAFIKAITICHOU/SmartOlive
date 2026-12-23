"""FastAPI technical endpoint (health, readiness, loaded model metadata, Prometheus metrics)."""

from __future__ import annotations

from fastapi import FastAPI
from fastapi.responses import PlainTextResponse

from app.config import Settings
from app.models.calibration import OLIVE_DISEASE_CLASSES
from app.models.loader import OliveDiseaseModelEngine


def create_http_app(cfg: Settings, model_engine: OliveDiseaseModelEngine) -> FastAPI:
    app = FastAPI(
        title="Olive Disease Inference Worker",
        version="1.0.0",
        description="Technical health, model registry & Prometheus metrics endpoint (inference runs over gRPC :50051)",
    )

    @app.get("/health")
    def health() -> dict:
        return {
            "status": "UP",
            "service": "disease-inference-worker",
            "backendMode": model_engine.backend_mode,
            "modelVersion": model_engine.model_version,
            "grpcPort": cfg.grpc_port,
        }

    @app.get("/models")
    def models() -> dict:
        return {
            "activeModelVersion": model_engine.model_version,
            "backendMode": model_engine.backend_mode,
            "classes": list(OLIVE_DISEASE_CLASSES),
            "calibrationTemperature": cfg.calibration_temperature,
            "calibrationValidated": cfg.calibration_validated,
            "abstentionThreshold": cfg.abstention_threshold,
            "twoStagePipelineEnabled": cfg.enable_two_stage_pipeline,
        }

    @app.get("/metrics", response_class=PlainTextResponse)
    def metrics() -> str:
        stats = model_engine.get_metrics()
        lines = [
            "# HELP ai_worker_inferences_total Total inference calls by status",
            "# TYPE ai_worker_inferences_total counter",
            f'ai_worker_inferences_total{{status="COMPLETED"}} {stats["completed"]}',
            f'ai_worker_inferences_total{{status="ABSTAINED"}} {stats["abstained"]}',
            "# HELP ai_worker_inference_duration_ms_sum Cumulative inference latency in milliseconds",
            "# TYPE ai_worker_inference_duration_ms_sum counter",
            f'ai_worker_inference_duration_ms_sum {stats["total_inference_ms"]}',
            "# HELP ai_worker_inference_duration_ms_count Total measured inferences",
            "# TYPE ai_worker_inference_duration_ms_count counter",
            f'ai_worker_inference_duration_ms_count {stats["total_calls"]}',
            "# HELP ai_worker_up Worker liveness indicator",
            "# TYPE ai_worker_up gauge",
            "ai_worker_up 1",
        ]
        return "\n".join(lines) + "\n"

    return app
