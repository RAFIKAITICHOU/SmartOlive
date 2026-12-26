"""Secure MinIO object reader for disease-inference-worker.

Rejects arbitrary URLs or path traversal keys per Cahier des Charges section 12.
"""

from __future__ import annotations

import io
import re
from typing import Protocol

from minio import Minio
from PIL import Image, ImageOps

# Only internal relative object keys created by plant-image-service are accepted
VALID_OBJECT_KEY_PATTERN = re.compile(r"^[a-zA-Z0-9][a-zA-Z0-9/_\-.]{2,254}$")


def validate_object_key(object_key: str) -> str:
    key = (object_key or "").strip()
    if not key:
        raise ValueError("object_key must not be empty")
    if "://" in key or key.startswith("/") or ".." in key:
        raise ValueError(f"Rejected unsafe or external object_key: {key}")
    if not VALID_OBJECT_KEY_PATTERN.match(key):
        raise ValueError(f"Invalid internal object_key format: {key}")
    return key


class ImageStore(Protocol):
    def fetch_image(self, object_key: str) -> Image.Image:
        ...


class MinioImageStore:
    def __init__(
        self,
        endpoint: str,
        access_key: str,
        secret_key: str,
        bucket: str,
        secure: bool = False,
    ) -> None:
        self._bucket = bucket
        self._client = Minio(
            endpoint=endpoint,
            access_key=access_key,
            secret_key=secret_key,
            secure=secure,
        )

    def fetch_image(self, object_key: str) -> Image.Image:
        safe_key = validate_object_key(object_key)
        response = self._client.get_object(self._bucket, safe_key)
        try:
            raw = response.read()
        finally:
            response.close()
            response.release_conn()
        # Phone photos store their rotation in EXIF: apply it before inference
        return ImageOps.exif_transpose(Image.open(io.BytesIO(raw))).convert("RGB")
