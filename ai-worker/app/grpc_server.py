"""gRPC servicer implementing olive.diagnosis.v1.DiseaseInference."""

from __future__ import annotations

import hmac
import logging
import uuid
from concurrent import futures
from pathlib import Path

import grpc

from app.config import settings
from app.generated import disease_inference_pb2, disease_inference_pb2_grpc
from app.models.loader import OliveDiseaseModelEngine
from app.storage.minio_client import ImageStore, validate_object_key

logger = logging.getLogger(__name__)

ALLOWED_ORGAN_TYPES = {"LEAF", "FRUIT", "TREE"}


def validate_image_id(image_id: str) -> str:
    raw = (image_id or "").strip()
    if not raw:
        raise ValueError("image_id must not be empty")
    try:
        uuid.UUID(raw)
    except ValueError as exc:
        raise ValueError(f"image_id must be a valid UUID: {raw}") from exc
    return raw


def validate_organ_type(organ_type: str) -> str:
    normalized = (organ_type or "LEAF").strip().upper()
    if normalized not in ALLOWED_ORGAN_TYPES:
        raise ValueError(f"Unsupported organ_type: {organ_type} (allowed: {sorted(ALLOWED_ORGAN_TYPES)})")
    return normalized


class DiseaseInferenceServicer(disease_inference_pb2_grpc.DiseaseInferenceServicer):
    def __init__(
        self,
        image_store: ImageStore,
        model_engine: OliveDiseaseModelEngine,
        service_token: str = "",
    ) -> None:
        self._image_store = image_store
        self._model_engine = model_engine
        self._service_token = (service_token or "").strip()

    def _verify_service_token(self, context: grpc.ServicerContext) -> bool:
        if not self._service_token:
            return True
        metadata = dict(context.invocation_metadata() or ())
        provided = str(metadata.get("x-service-token", "")).strip()
        return hmac.compare_digest(provided, self._service_token)

    def AnalyzeImage(
        self,
        request: disease_inference_pb2.ImageRequest,
        context: grpc.ServicerContext,
    ) -> disease_inference_pb2.DiagnosisResponse:
        correlation_id = request.correlation_id or "n/a"
        if not self._verify_service_token(context):
            logger.warning("Rejected unauthenticated gRPC call correlation_id=%s", correlation_id)
            context.set_code(grpc.StatusCode.UNAUTHENTICATED)
            context.set_details("Invalid or missing gRPC service authentication token")
            return disease_inference_pb2.DiagnosisResponse(
                image_id=request.image_id,
                model_version=self._model_engine.model_version,
                status="FAILED",
                error_message="Unauthenticated gRPC request",
            )

        logger.info(
            "Received gRPC AnalyzeImage image_id=%s organ=%s correlation_id=%s",
            request.image_id,
            request.organ_type,
            correlation_id,
        )
        try:
            safe_image_id = validate_image_id(request.image_id)
            safe_organ = validate_organ_type(request.organ_type)
            safe_key = validate_object_key(request.object_key)
            image = self._image_store.fetch_image(safe_key)
            result = self._model_engine.predict(
                image_id=safe_image_id,
                image=image,
                organ_type=safe_organ,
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
            context.set_details("Internal inference error")
            return disease_inference_pb2.DiagnosisResponse(
                image_id=request.image_id,
                model_version=self._model_engine.model_version,
                status="FAILED",
                error_message="Internal inference error",
            )


def create_grpc_server(
    image_store: ImageStore,
    model_engine: OliveDiseaseModelEngine,
    host: str,
    port: int,
    max_workers: int = 8,
    service_token: str | None = None,
) -> grpc.Server:
    max_bytes = settings.grpc_max_message_bytes
    options = [
        ("grpc.max_receive_message_length", max_bytes),
        ("grpc.max_send_message_length", max_bytes),
    ]
    server = grpc.server(futures.ThreadPoolExecutor(max_workers=max_workers), options=options)
    resolved_token = settings.grpc_service_token if service_token is None else service_token
    disease_inference_pb2_grpc.add_DiseaseInferenceServicer_to_server(
        DiseaseInferenceServicer(
            image_store=image_store,
            model_engine=model_engine,
            service_token=resolved_token,
        ),
        server,
    )

    address = f"{host}:{port}"
    if settings.grpc_tls_cert_path and settings.grpc_tls_key_path:
        cert = Path(settings.grpc_tls_cert_path).read_bytes()
        key = Path(settings.grpc_tls_key_path).read_bytes()
        ca = Path(settings.grpc_tls_ca_path).read_bytes() if settings.grpc_tls_ca_path else None
        creds = grpc.ssl_server_credentials(
            [(key, cert)],
            root_certificates=ca,
            require_client_auth=bool(ca),
        )
        server.add_secure_port(address, creds)
        logger.info("gRPC server configured with TLS (mTLS=%s) on %s", bool(ca), address)
    else:
        server.add_insecure_port(address)
    return server
