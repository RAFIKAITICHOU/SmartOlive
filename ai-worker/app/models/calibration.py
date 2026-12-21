"""Calibration (temperature scaling) and abstention policy (EF08)."""

from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Sequence

OLIVE_DISEASE_CLASSES: tuple[str, ...] = (
    "peacock_spot",
    "aculus",
    "tuberculosis",
    "psyllid",
    "black_scale",
    "anthracnose",
    "olive_fly",
)


def apply_temperature_scaling(confidence: float, temperature: float) -> float:
    """Apply binary logit temperature scaling to a confidence score in (0, 1).

    When T > 1, overconfident scores are softened toward 0.5; T = 1 is identity.
    """
    if temperature <= 0:
        raise ValueError("Calibration temperature must be strictly positive")

    clipped = min(max(float(confidence), 1e-6), 1.0 - 1e-6)
    logit = math.log(clipped / (1.0 - clipped))
    scaled_logit = logit / temperature
    return 1.0 / (1.0 + math.exp(-scaled_logit))


def softmax_with_temperature(logits: Sequence[float], temperature: float) -> list[float]:
    """Apply temperature scaling to multi-class classifier logits."""
    if temperature <= 0:
        raise ValueError("Calibration temperature must be strictly positive")
    if not logits:
        return []
    scaled = [float(x) / temperature for x in logits]
    max_val = max(scaled)
    exps = [math.exp(x - max_val) for x in scaled]
    total = sum(exps)
    return [e / total for e in exps]


@dataclass(frozen=True)
class AbstentionDecision:
    status: str  # COMPLETED | ABSTAINED
    reason: str


def evaluate_abstention(
    top_calibrated_confidence: float | None,
    detection_count: int,
    threshold: float,
) -> AbstentionDecision:
    """Decide whether the model should abstain and request agronomist inspection."""
    if detection_count == 0 or top_calibrated_confidence is None:
        return AbstentionDecision(
            status="ABSTAINED",
            reason="No lesion detected above minimum confidence; manual agronomist inspection recommended",
        )
    if top_calibrated_confidence < threshold:
        return AbstentionDecision(
            status="ABSTAINED",
            reason=(
                f"Calibrated confidence ({top_calibrated_confidence:.2f}) is below "
                f"abstention threshold ({threshold:.2f}); manual agronomist validation required"
            ),
        )
    return AbstentionDecision(status="COMPLETED", reason="")
