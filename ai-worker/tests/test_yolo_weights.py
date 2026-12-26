"""Contract test for the trained YOLO11n weights (skipped without the ML runtime)."""

from __future__ import annotations

from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import pytest
from PIL import Image

from app.config import Settings
from app.models.calibration import OLIVE_DISEASE_CLASSES
from app.models.loader import OliveDiseaseModelEngine

WEIGHTS = Path(__file__).resolve().parents[1] / "weights" / "yolo11n_olive.pt"
pytest.importorskip("ultralytics")


@pytest.fixture(scope="module")
def engine() -> OliveDiseaseModelEngine:
    return OliveDiseaseModelEngine(Settings(inference_mode="torch", yolo_weights_path=str(WEIGHTS)))


def test_real_weights_are_loaded_with_the_contract_classes(engine):
    assert engine.backend_mode == "yolo11"
    assert set(engine._yolo_model.names.values()) == set(OLIVE_DISEASE_CLASSES)


def test_uniform_image_abstains(engine):
    result = engine.predict("img", Image.new("RGB", (640, 480), (120, 120, 120)), "LEAF")
    assert result.status == "ABSTAINED"


def test_concurrent_predictions_are_consistent(engine):
    image = Image.effect_noise((320, 320), 80).convert("RGB")
    expected = engine.predict("img", image, "LEAF").detections
    with ThreadPoolExecutor(4) as pool:
        results = list(pool.map(lambda _: engine.predict("img", image, "LEAF").detections, range(8)))
    assert all(r == expected for r in results)
