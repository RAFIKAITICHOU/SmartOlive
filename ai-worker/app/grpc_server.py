"""gRPC servicer implementing olive.diagnosis.v1.DiseaseInference."""

from __future__ import annotations

import logging
from concurrent import futures

import grpc

from app.generated import disease_inference_pb2, disease_inference_pb2_grpc
from app.models.loader import OliveDiseaseModelEngine
from app.storage.minio_client import ImageStore, validate_object_key

logger = logging.getLogger(__name__)


class DiseaseInferenceServicer(disease_inference_pb2_grpc.DiseaseInferenceServicer):
    def __init__(self, image_store: ImageStore, model_engine: OliveDiseaseModelEngine) -> None:
        self._image_store = image_store
        self._model_engine = model_engine

    def AnalyzeImage(
        self,
        request: disease_inference_pb2.ImageRequest,
        context: grpc.ServicerContext,
    ) -> disease_inference_pb2.DiagnosisResponse:
        correlation_id = request.correlation_id or "n/a"
        logger.info(
            "Received gRPC AnalyzeImage image_id=%s organ=%s correlation_id=%s",
            request.image_id,
            request.organ_type,
            correlation_id,
        )
        try:
            safe_key = validate_object_key(request.object_key)
            image = self._image_store.fetch_image(safe_key)
            result = self._model_engine.predict(
                image_id=request.image_id,
                image=image,
                organ_type=request.organ_type,
            )

            proto_detections = [
                disease_inference_pb2.Detection(
                    disease=d.disease,
                    confidence=d.confidence,
                    calibrated_confidence=d.calibrated_confidence,
                    bounding_box=d.bounding_box,
                )
                for d in result.detections
            ]

            return disease_inference_pb2.DiagnosisResponse(
                image_id=result.image_id,
                detections=proto_detections,
                primary_disease=result.primary_disease,
                calibrated_confidence=result.calibrated_confidence,
                model_version=result.model_version,
                status=result.status,
                abstention_reason=result.abstention_reason,
                error_message="",
                inference_time_ms=result.inference_time_ms,
                calibrated=result.calibrated,
            )
        except ValueError as exc:
            logger.warning("Rejected invalid AnalyzeImage request correlation_id=%s: %s", correlation_id, exc)
            context.set_code(grpc.StatusCode.INVALID_ARGUMENT)
            context.set_details(str(exc))
            return disease_inference_pb2.DiagnosisResponse(
                image_id=request.image_id,
                model_version=self._model_engine.model_version,
                status="FAILED",
                error_message=str(exc),
            )
        except Exception as exc:
            logger.exception("Inference failure image_id=%s correlation_id=%s", request.image_id, correlation_id)
            context.set_code(grpc.StatusCode.INTERNAL)
            context.set_details(f"Inference error: {exc}")
            return disease_inference_pb2.DiagnosisResponse(
                image_id=request.image_id,
                model_version=self._model_engine.model_version,
                status="FAILED",
                error_message=str(exc),
            )


def create_grpc_server(
    image_store: ImageStore,
    model_engine: OliveDiseaseModelEngine,
    host: str,
    port: int,
    max_workers: int = 8,
) -> grpc.Server:
    server = grpc.server(futures.ThreadPoolExecutor(max_workers=max_workers))
    disease_inference_pb2_grpc.add_DiseaseInferenceServicer_to_server(
        DiseaseInferenceServicer(image_store=image_store, model_engine=model_engine),
        server,
    )
    server.add_insecure_port(f"{host}:{port}")
    return server
