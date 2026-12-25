"""Automated unit and contract tests for disease-inference-worker."""

from __future__ import annotations

import numpy as np
import pytest
from fastapi.testclient import TestClient
from PIL import Image

from app.config import Settings
from app.http_server import create_http_app
from app.models.calibration import (
    OLIVE_DISEASE_CLASSES,
    apply_temperature_scaling,
    evaluate_abstention,
    softmax_with_temperature,
)
from app.models.loader import OliveDiseaseModelEngine
from app.storage.minio_client import validate_object_key


def _make_textured_leaf_image() -> Image.Image:
    arr = np.zeros((256, 256, 3), dtype=np.uint8)
    for y in range(256):
        for x in range(256):
            if ((x // 8) + (y // 8)) % 2 == 0:
                arr[y, x] = [60, 150, 55]
            else:
                arr[y, x] = [190, 210, 100]
    return Image.fromarray(arr, mode="RGB")


def _make_flat_image() -> Image.Image:
    arr = np.full((256, 256, 3), 120, dtype=np.uint8)
    return Image.fromarray(arr, mode="RGB")


def test_temperature_scaling_softens_overconfident_score():
    raw = 0.90
    calibrated = apply_temperature_scaling(raw, temperature=1.5)
    assert 0.5 < calibrated < raw
    assert pytest.approx(apply_temperature_scaling(raw, temperature=1.0), abs=1e-6) == raw


def test_softmax_with_temperature_sums_to_one():
    probs = softmax_with_temperature([2.5, 1.0, 0.2, -0.5], temperature=1.2)
    assert pytest.approx(sum(probs), abs=1e-6) == 1.0
    assert probs[0] > probs[1] > probs[2] > probs[3]


def test_abstention_policy_handles_empty_and_low_confidence():
    assert evaluate_abstention(None, 0, threshold=0.45).status == "ABSTAINED"
    assert evaluate_abstention(0.32, 1, threshold=0.45).status == "ABSTAINED"
    assert evaluate_abstention(0.78, 2, threshold=0.45).status == "COMPLETED"


def test_validate_object_key_blocks_external_urls_and_traversal():
    assert validate_object_key("parcels/1234/img-1.png") == "parcels/1234/img-1.png"
    with pytest.raises(ValueError):
        validate_object_key("http://evil.example/img.png")
    with pytest.raises(ValueError):
        validate_object_key("../etc/passwd")
    with pytest.raises(ValueError):
        validate_object_key("/absolute/path.png")


def test_model_engine_completes_on_textured_image_and_abstains_on_flat_image():
    cfg = Settings(inference_mode="mock", abstention_threshold=0.45)
    engine = OliveDiseaseModelEngine(cfg)

    completed = engine.predict("img-1", _make_textured_leaf_image(), "LEAF")
    assert completed.status == "COMPLETED"
    assert completed.primary_disease in OLIVE_DISEASE_CLASSES
    assert completed.calibrated_confidence >= 0.45
    assert len(completed.detections) == 1
    assert len(completed.detections[0].bounding_box) == 4

    abstained = engine.predict("img-2", _make_flat_image(), "LEAF")
    assert abstained.status == "ABSTAINED"
    assert "abstention" in abstained.abstention_reason.lower()


def test_http_health_and_models_endpoints():
    cfg = Settings(inference_mode="mock")
    engine = OliveDiseaseModelEngine(cfg)
    client = TestClient(create_http_app(cfg, engine))

    health_resp = client.get("/health")
    assert health_resp.status_code == 200
    assert health_resp.json()["status"] == "UP"

    models_resp = client.get("/models")
    assert models_resp.status_code == 200
    assert len(models_resp.json()["classes"]) == 7

    engine.predict("img-metric", _make_textured_leaf_image(), "LEAF")
    metrics_resp = client.get("/metrics")
    assert metrics_resp.status_code == 200
    assert 'ai_worker_inferences_total{status="COMPLETED"} 1' in metrics_resp.text
    assert "ai_worker_up 1" in metrics_resp.text


class _StubImageStore:
    def __init__(self, image: Image.Image) -> None:
        self._image = image

    def fetch_image(self, object_key: str) -> Image.Image:
        return self._image


class _DummyGrpcContext:
    def __init__(self, metadata: tuple[tuple[str, str], ...] = ()) -> None:
        self.code = None
        self.details = None
        self._metadata = metadata

    def invocation_metadata(self):
        return self._metadata

    def set_code(self, code) -> None:
        self.code = code

    def set_details(self, details: str) -> None:
        self.details = details


def test_grpc_servicer_analyze_image_and_rejects_external_url():
    import uuid
    import grpc
    from app.generated import disease_inference_pb2
    from app.grpc_server import DiseaseInferenceServicer

    cfg = Settings(inference_mode="mock", abstention_threshold=0.45)
    engine = OliveDiseaseModelEngine(cfg)
    servicer = DiseaseInferenceServicer(_StubImageStore(_make_textured_leaf_image()), engine)

    valid_uuid = str(uuid.uuid4())
    ok_ctx = _DummyGrpcContext()
    ok_resp = servicer.AnalyzeImage(
        disease_inference_pb2.ImageRequest(
            image_id=valid_uuid,
            object_key=f"parcels/p1/{valid_uuid}.png",
            correlation_id="corr-1",
            organ_type="LEAF",
        ),
        ok_ctx,
    )
    assert ok_ctx.code is None
    assert ok_resp.status == "COMPLETED"
    assert ok_resp.primary_disease in OLIVE_DISEASE_CLASSES
    assert len(ok_resp.detections) == 1

    bad_ctx = _DummyGrpcContext()
    bad_resp = servicer.AnalyzeImage(
        disease_inference_pb2.ImageRequest(
            image_id=valid_uuid,
            object_key="https://evil.example/payload.png",
            correlation_id="corr-2",
            organ_type="LEAF",
        ),
        bad_ctx,
    )
    assert bad_ctx.code == grpc.StatusCode.INVALID_ARGUMENT
    assert bad_resp.status == "FAILED"


def test_grpc_servicer_enforces_uuid_organ_and_service_token():
    import uuid
    import grpc
    from app.generated import disease_inference_pb2
    from app.grpc_server import DiseaseInferenceServicer

    cfg = Settings(inference_mode="mock", abstention_threshold=0.45)
    engine = OliveDiseaseModelEngine(cfg)
    servicer = DiseaseInferenceServicer(
        _StubImageStore(_make_textured_leaf_image()),
        engine,
        service_token="secret-service-token",
    )

    valid_uuid = str(uuid.uuid4())

    # Missing token -> UNAUTHENTICATED
    unauth_ctx = _DummyGrpcContext()
    unauth_resp = servicer.AnalyzeImage(
        disease_inference_pb2.ImageRequest(
            image_id=valid_uuid,
            object_key=f"parcels/p1/{valid_uuid}.png",
            organ_type="LEAF",
        ),
        unauth_ctx,
    )
    assert unauth_ctx.code == grpc.StatusCode.UNAUTHENTICATED
    assert unauth_resp.status == "FAILED"

    # Invalid UUID image_id -> INVALID_ARGUMENT
    bad_uuid_ctx = _DummyGrpcContext(metadata=(("x-service-token", "secret-service-token"),))
    bad_uuid_resp = servicer.AnalyzeImage(
        disease_inference_pb2.ImageRequest(
            image_id="not-a-uuid",
            object_key="parcels/p1/img.png",
            organ_type="LEAF",
        ),
        bad_uuid_ctx,
    )
    assert bad_uuid_ctx.code == grpc.StatusCode.INVALID_ARGUMENT
    assert bad_uuid_resp.status == "FAILED"

    # Invalid organ_type -> INVALID_ARGUMENT
    bad_organ_ctx = _DummyGrpcContext(metadata=(("x-service-token", "secret-service-token"),))
    bad_organ_resp = servicer.AnalyzeImage(
        disease_inference_pb2.ImageRequest(
            image_id=valid_uuid,
            object_key=f"parcels/p1/{valid_uuid}.png",
            organ_type="ROOT_INJECTION",
        ),
        bad_organ_ctx,
    )
    assert bad_organ_ctx.code == grpc.StatusCode.INVALID_ARGUMENT
    assert bad_organ_resp.status == "FAILED"

    # Valid token + UUID + organ -> COMPLETED
    ok_ctx = _DummyGrpcContext(metadata=(("x-service-token", "secret-service-token"),))
    ok_resp = servicer.AnalyzeImage(
        disease_inference_pb2.ImageRequest(
            image_id=valid_uuid,
            object_key=f"parcels/p1/{valid_uuid}.png",
            organ_type="LEAF",
        ),
        ok_ctx,
    )
    assert ok_ctx.code is None
    assert ok_resp.status == "COMPLETED"

