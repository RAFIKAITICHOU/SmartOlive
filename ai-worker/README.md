# Disease Inference Worker (Python / PyTorch / YOLO11 / gRPC)

Worker IA indépendant chargé d'exécuter l'inférence Deep Learning pour la plateforme **OLV-2**.

## Fonctionnalités (Sprint 2)
- **Contrat gRPC** (`:50051`) généré depuis [disease_inference.proto](../proto/disease_inference.proto) (`DiseaseInference.AnalyzeImage`).
- **Endpoint technique FastAPI** (`:8000`) : `GET /health` et `GET /models`.
- **Préchargement des modèles au démarrage** : évite de recharger les poids à chaque requête (`AI_WORKER_YOLO_WEIGHTS_PATH`, `AI_WORKER_INFERENCE_MODE=auto|torch|mock`).
- **Lecture sécurisée MinIO** : refuse toute URL arbitraire ou traversée de chemin (`object_key` interne uniquement).
- **Calibration & Abstention** (`EF08`) : *temperature scaling* configurable (`AI_WORKER_CALIBRATION_TEMPERATURE`) et bascule automatique en `ABSTAINED` sous `AI_WORKER_ABSTENTION_THRESHOLD`.

## Utilisation des poids entraînés

Déposez vos poids entraînés dans `ai-worker/weights/` (ex. `yolo11n_olive.pt`) et installez `requirements-ml.txt` dans l'image Docker si besoin :
- Sans poids montés (`AI_WORKER_INFERENCE_MODE=auto`), le worker fonctionne en mode déterministe de développement (`mock-yolo11n-dev-v1`) en analysant les pixels réels récupérés depuis MinIO.
- Dès que `/app/weights/yolo11n_olive.pt` est présent, il bascule automatiquement sur **Ultralytics YOLO11n** à `960 px`.

## Tests locaux (Pytest)

```bash
cd ai-worker
./scripts/generate_proto.sh
pytest -v
```
