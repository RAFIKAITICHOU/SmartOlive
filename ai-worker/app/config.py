from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_prefix="AI_WORKER_", extra="ignore")

    grpc_host: str = "0.0.0.0"
    grpc_port: int = 50051
    grpc_max_message_bytes: int = 4_194_304
    grpc_service_token: str = ""
    grpc_tls_cert_path: str = ""
    grpc_tls_key_path: str = ""
    grpc_tls_ca_path: str = ""
    http_host: str = "0.0.0.0"
    http_port: int = 8000

    # MinIO object storage settings
    minio_endpoint: str = "minio:9000"
    minio_access_key: str = "olive_minio"
    minio_secret_key: str = "olive_minio_secret_change_me"
    minio_bucket: str = "olive-plant-images"
    minio_secure: bool = False

    # Model loading settings (loaded once at startup)
    inference_mode: str = "auto"  # auto | torch | mock
    yolo_weights_path: str = "/app/weights/yolo11n_olive.pt"
    classifier_weights_path: str = "/app/weights/convnext_tiny_olive.pth"
    classifier_arch: str = "convnext_tiny"  # convnext_tiny | resnet18
    enable_two_stage_pipeline: bool = False  # Caveat from study: disabled until validated
    yolo_imgsz: int = 960
    yolo_conf_threshold: float = 0.25

    # Calibration & abstention settings (EF08)
    calibration_temperature: float = 1.15
    calibration_validated: bool = False
    abstention_threshold: float = 0.45


settings = Settings()
