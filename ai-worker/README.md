# Disease Inference Worker (Python / PyTorch / YOLO11 / gRPC)

Prévu au **Sprint 2** :
- Chargement des poids entraînés (YOLO11n, YOLO11n Far-view, ConvNeXt-Tiny / ResNet18) au démarrage.
- Exposition du service gRPC défini dans `../proto/disease_inference.proto`.
- Lecture sécurisée des images depuis MinIO et retour des prédictions calibrées + version du modèle.
