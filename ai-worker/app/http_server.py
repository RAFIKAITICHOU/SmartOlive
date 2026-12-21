"""FastAPI technical endpoint (health, readiness, loaded model metadata)."""

from __future__ import annotations

from fastapi import FastAPI

from app.config import Settings
from app.models.calibration import OLIVE_DISEASE_CLASSES
from app.models.loader import OliveDiseaseModelEngine


def create_http_app(cfg: Settings, model_engine: OliveDiseaseModelEngine) -> FastAPI:
    app = FastAPI(
        title="Olive Disease Inference Worker",
        version="1.0.0",
        description="Technical health & model registry inspection endpoint (inference runs over gRPC :50051)",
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

    return app
