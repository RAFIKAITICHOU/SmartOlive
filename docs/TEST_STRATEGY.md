# Stratégie de Testing — SmartOlive (Pyramide des Tests)

## 1. Pyramide de tests appliquée

| Niveau | Outils | Périmètre | Emplacement |
| :--- | :--- | :--- | :--- |
| **Unitaires & Validation Java** | JUnit 5, Mockito, Jakarta Validation | Services métier, JWT, brute-force, qualité/EXIF/pixel-bomb image, machine à états `RM10`, CSV injection, filtres Gateway | `backend/*/src/test/java/**` |
| **Sécurité & API REST** | Spring Security Test, MockMvc, `MockServerWebExchange` | RBAC (`401`/`403`), isolation `RG04`, mass assignment (`400`), rate limit (`429`), payload `413` | `backend/*/src/test/java/**/*Security*Test.java` |
| **Contrat gRPC Java/Python** | gRPC `InProcessServer`, Pytest | Validation Protobuf, classes autorisées, bornes `[0,1]`, token interservices, path traversal | `GrpcInferenceWorkerClientContractTest.java`, `DiagnosisSecurityAndStateTest.java`, `ai-worker/tests/test_worker.py` |
| **Worker IA Python** | Pytest, FastAPI `TestClient` | Calibration *temperature scaling*, abstention, endpoints `/health`, `/models`, `/metrics`, sécurité gRPC | `ai-worker/tests/test_worker.py` |
| **Application Mobile Flutter** | `flutter test` | Écrans Auth/Register, modèles métier, thème & widgets | `mobile/test/widget_test.dart` |
| **Collection API & E2E Live** | Postman, `run_e2e_smoke_and_security.sh` | Parcours complet `R01`–`R06` sur les 13 conteneurs Docker | `tests/postman/`, `tests/e2e/` |
| **Performance & Charge** | Apache JMeter (20 VU) | Latence p50/p95/p99, débit, stabilité API Gateway | `tests/performance/olive-platform-load-test.jmx` |
| **Sécurité & Qualité** | JaCoCo, SonarQube, Trivy, `run_security_audit.sh` | Couverture `>= 80%`, secrets Git, Dockerfiles non-root, CVE images/dépendances | `sonar-project.properties`, `tests/security/`, `Jenkinsfile` |

## 2. Politique CI/CD
- Aucun test n'est désactivé ni contourné.
- Tout échec de test unitaire/intégration, de couverture JaCoCo/Quality Gate SonarQube, d'audit sécurité Trivy ou de smoke test E2E bloque le déploiement et déclenche le rollback automatique (`infrastructure/scripts/deploy-and-rollback.sh`).
