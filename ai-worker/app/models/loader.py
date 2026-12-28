"""Model registry and preloader (YOLO11n / ConvNeXt-Tiny / ResNet18 + deterministic fallback)."""

from __future__ import annotations

import logging
import os
import threading
import time
from dataclasses import dataclass
from typing import List

import numpy as np
from PIL import Image

from app.config import Settings
from app.models.calibration import (
    OLIVE_DISEASE_CLASSES,
    apply_temperature_scaling,
    evaluate_abstention,
)

logger = logging.getLogger(__name__)


@dataclass(frozen=True)
class DetectionItem:
    disease: str
    confidence: float
    calibrated_confidence: float
    bounding_box: list[float]


@dataclass(frozen=True)
class InferenceResult:
    image_id: str
    detections: List[DetectionItem]
    primary_disease: str
    calibrated_confidence: float
    model_version: str
    status: str
    abstention_reason: str
    inference_time_ms: int
    calibrated: bool


class OliveDiseaseModelEngine:
    """Loads Deep Learning weights once at startup and executes inference."""

    def __init__(self, cfg: Settings) -> None:
        self._cfg = cfg
        self._yolo_model = None
        # Ultralytics predictors are not thread-safe and gRPC uses several workers
        self._yolo_lock = threading.Lock()
        self._classifier_model = None
        self._backend_mode = "mock"
        self._model_version = "mock-yolo11n-dev-v1"
        self._completed_count = 0
        self._abstained_count = 0
        self._total_inference_ms = 0
        self._load_models()

    def get_metrics(self) -> dict[str, int]:
        return {
            "completed": self._completed_count,
            "abstained": self._abstained_count,
            "total_calls": self._completed_count + self._abstained_count,
            "total_inference_ms": self._total_inference_ms,
        }

    @property
    def backend_mode(self) -> str:
        return self._backend_mode

    @property
    def model_version(self) -> str:
        return self._model_version

    def _load_models(self) -> None:
        mode = self._cfg.inference_mode.lower()
        if mode == "mock":
            logger.info("AI Worker configured in deterministic mock mode.")
            return

        yolo_exists = os.path.isfile(self._cfg.yolo_weights_path)
        if yolo_exists:
            try:
                from ultralytics import YOLO  # type: ignore

                logger.info("Loading YOLO11 weights once from %s", self._cfg.yolo_weights_path)
                self._yolo_model = YOLO(self._cfg.yolo_weights_path)
                # Warm-up so that the first gRPC call does not pay the initialisation cost
                self._yolo_model.predict(
                    source=Image.new("RGB", (64, 64)), imgsz=self._cfg.yolo_imgsz, verbose=False
                )
                self._backend_mode = "yolo11"
                self._model_version = f"yolo11n-olive-{self._cfg.yolo_imgsz}px-v1.0"
                return
            except Exception as exc:  # pragma: no cover
                logger.warning("Failed to load YOLO weights (%s); falling back if auto: %s", self._cfg.yolo_weights_path, exc)
                if mode == "torch":
                    raise

        if mode == "torch":
            raise FileNotFoundError(
                f"AI_WORKER_INFERENCE_MODE=torch but weights not found at {self._cfg.yolo_weights_path}"
            )

        logger.warning(
            "Model weights not found at %s; running in deterministic dev-heuristic mode "
            "(mount trained .pt weights to enable real YOLO11 inference).",
            self._cfg.yolo_weights_path,
        )

    def predict(self, image_id: str, image: Image.Image, organ_type: str) -> InferenceResult:
        started = time.perf_counter()

        if self._yolo_model is not None:
            raw_detections = self._predict_yolo(image)
        else:
            raw_detections = self._predict_deterministic_dev(image, organ_type)

        calibrated_detections: list[DetectionItem] = []
        for disease, raw_conf, bbox in raw_detections:
            cal_conf = apply_temperature_scaling(raw_conf, self._cfg.calibration_temperature)
            calibrated_detections.append(
                DetectionItem(
                    disease=disease,
                    confidence=round(float(raw_conf), 4),
                    calibrated_confidence=round(float(cal_conf), 4),
                    bounding_box=[round(float(v), 4) for v in bbox],
                )
            )

        calibrated_detections.sort(key=lambda d: d.calibrated_confidence, reverse=True)
        top_conf = calibrated_detections[0].calibrated_confidence if calibrated_detections else 0.0
        primary_disease = calibrated_detections[0].disease if calibrated_detections else ""

        decision = evaluate_abstention(
            top_calibrated_confidence=top_conf if calibrated_detections else None,
            detection_count=len(calibrated_detections),
            threshold=self._cfg.abstention_threshold,
        )

        elapsed_ms = int((time.perf_counter() - started) * 1000)
        self._total_inference_ms += elapsed_ms
        if decision.status == "COMPLETED":
            self._completed_count += 1
        else:
            self._abstained_count += 1
        return InferenceResult(
            image_id=image_id,
            detections=calibrated_detections,
            primary_disease=primary_disease,
            calibrated_confidence=round(top_conf, 4),
            model_version=self._model_version,
            status=decision.status,
            abstention_reason=decision.reason,
            inference_time_ms=elapsed_ms,
            calibrated=self._cfg.calibration_validated,
        )

    def _predict_yolo(self, image: Image.Image) -> list[tuple[str, float, list[float]]]:  # pragma: no cover
        width, height = image.size
        with self._yolo_lock:
            results = self._yolo_model.predict(
                source=image,
                imgsz=self._cfg.yolo_imgsz,
                conf=self._cfg.yolo_conf_threshold,
                verbose=False,
            )
        detections: list[tuple[str, float, list[float]]] = []
        if not results:
            return detections
        boxes = results[0].boxes
        names = results[0].names
        for box in boxes:
            cls_idx = int(box.cls[0].item())
            conf = float(box.conf[0].item())
            x1, y1, x2, y2 = box.xyxy[0].tolist()
            label = str(names.get(cls_idx, OLIVE_DISEASE_CLASSES[cls_idx % len(OLIVE_DISEASE_CLASSES)]))
            norm_box = [
                max(0.0, min(1.0, x1 / width)),
                max(0.0, min(1.0, y1 / height)),
                max(0.0, min(1.0, x2 / width)),
                max(0.0, min(1.0, y2 / height)),
            ]
            detections.append((label, conf, norm_box))
        return detections

    def _predict_deterministic_dev(
        self, image: Image.Image, organ_type: str
    ) -> list[tuple[str, float, list[float]]]:
        """Deterministic pixel-derived inference used when .pt weights are not mounted yet.

        Produces reproducible predictions across the 7 olive disease classes and naturally
        triggers ABSTAINED on near-uniform / low-texture images.
        """
        arr = np.asarray(image.resize((128, 128)), dtype=np.float32) / 255.0
        red_mean = float(arr[:, :, 0].mean())
        green_mean = float(arr[:, :, 1].mean())
        blue_mean = float(arr[:, :, 2].mean())
        texture_std = float(arr.std())

        # Very flat / uniform images yield low confidence -> triggers ABSTAINED cleanly
        if texture_std < 0.04:
            return [("peacock_spot", 0.30, [0.25, 0.25, 0.75, 0.75])]

        organ = (organ_type or "LEAF").upper()
        if organ == "FRUIT":
            disease = "olive_fly" if red_mean > green_mean else "anthracnose"
        elif green_mean >= red_mean and green_mean >= blue_mean:
            disease = "peacock_spot" if texture_std > 0.14 else "aculus"
        elif red_mean > green_mean:
            disease = "tuberculosis" if texture_std > 0.16 else "black_scale"
        else:
            disease = "psyllid"

        raw_conf = min(0.92, max(0.52, 0.50 + texture_std * 1.6))
        return [(disease, raw_conf, [0.18, 0.22, 0.78, 0.81])]
