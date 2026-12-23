# Rapport de Synthèse Technique et Recette — Projet OLV-2

**Projet :** Conception et réalisation d'une plateforme intelligente de diagnostic précoce des maladies de l'olivier  
**Auteur :** AIT ICHOU Rafik — EMSI  
**Version :** `v1.0.0` (Sprints 1 à 4 complets)

---

## 1. Architecture réalisée

La plateforme combine cinq piliers d'ingénierie :
1. **Microservices Java 21 / Spring Boot 3.4.4 / Spring Cloud 2024.0.1** :
   - Infrastructure : `discovery-service` (Eureka `:8761`), `api-gateway` (Spring Cloud Gateway `:8080`, validation JWT + corrélation + Swagger agrégé).
   - Métier : `auth-service` (`:8081`), `plant-image-service` (`:8082`), `disease-diagnosis-service` (`:8083`), `agronomist-review-service` (`:8084`), `plant-health-alert-service` (`:8085`), `notification-service` (`:8086`), `dataset-service` (`:8087`).
   - Persistance : pattern **Database per Service** (7 bases PostgreSQL isolées + migrations **Flyway** V1/V2) et stockage d'objets privé **MinIO**.
2. **Intelligence Artificielle & Communication distribuée** :
   - Contrat **gRPC / Protocol Buffers** partagé (`proto/disease_inference.proto`) entre Java et le worker Python (`ai-worker`, `:50051` + FastAPI `:8000`).
   - Communication asynchrone **RabbitMQ** (`olive.events`, Dead Letter Queues `olive.events.dlx`, idempotence via `processed_events` et `Idempotency-Key`).
   - Résilience **Resilience4j** (Circuit Breaker, Retry exponentiel, Rate Limiter, deadline gRPC).
3. **Application Mobile Flutter** (`mobile/`) :
   - Clean Architecture (`core/`, `features/`), Riverpod, Dio avec renouvellement automatique de JWT, Flutter Secure Storage, Image Picker, Design System vert olive, 3 profils (Agriculteur, Agronome, Administrateur) et APK Android Release généré.
4. **Qualité, Sécurité & Tests** :
   - Pyramide complète : JUnit 5, Mockito, Spring Security MockMvc, contrat gRPC *in-process*, Pytest, Flutter Test, collection Postman, script E2E automatisé (`R01`–`R06`), plan de charge JMeter (20 VU) et audit sécurité Trivy.
   - Défense en profondeur : validation JWT + RBAC à l'API Gateway **et** dans chaque microservice, contrôle strict de propriété (`RG04`), conteneurs non-root.
5. **DevOps & Observabilité** :
   - Docker Compose (13 conteneurs applicatifs + overlay Prometheus/Grafana/SonarQube), métriques Micrometer/Prometheus + métriques métier IA, dashboard Grafana pré-provisionné, `Jenkinsfile` complet avec Quality Gate SonarQube, scan Trivy et rollback automatique.

---

## 2. Résultats mesurés — Tests, Couverture & Livrables (Sprint 4)

### 2.1. Suites de tests automatisés exécutées

| Composant | Outils | Résultat mesuré |
| :--- | :--- | :--- |
| **Backend (9 microservices Java 21)** | JUnit 5, Mockito, Spring MockMvc, gRPC in-process | **49 / 49 tests réussis** (0 échec, 0 erreur) |
| **Worker IA Python** (`ai-worker/`) | Pytest, gRPC, FastAPI TestClient | **7 / 7 tests réussis** (`2.44 s`) |
| **Application Mobile Flutter** (`mobile/`) | Flutter Test (Widget & Unit) | **6 / 6 tests réussis** |
| **Audit Sécurité Statique** (`tests/security/run_security_audit.sh`) | Secrets Git, Dockerfiles non-root | **PASS** (0 secret versionné, 10/10 Dockerfiles non-root) |
| **Build Mobile Android Release** | Flutter Gradle (`flutter build apk --release`) | **`app-release.apk` généré (53,7 Mo)** |

### 2.2. Couverture de code JaCoCo mesurée (hors stubs Protobuf générés `**/grpc/v1/**`)

| Microservice | Couverture lignes |
| :--- | :---: |
| `dataset-service` | **94,2 %** |
| `api-gateway` | **93,9 %** |
| `agronomist-review-service` | **89,7 %** |
| `plant-health-alert-service` | **89,2 %** |
| `plant-image-service` | **80,9 %** |
| `notification-service` | **80,9 %** |
| `auth-service` | **79,8 %** |
| `disease-diagnosis-service` | **77,1 %** |
| `discovery-service` | **33,3 %** (1/3 lignes — bootstrap Eureka) |
| **Total Backend consolidé** | **83,4 % (`2 188 / 2 624` lignes)** — objectif Quality Gate `>= 80 %` atteint |

---

## 3. Matrice de conformité Recette (`R01` – `R08`)

| Cas de recette | Règle / Exigence | Statut | Vérification |
| :--- | :--- | :---: | :--- |
| **R01 — Connexion & rôles** | `EF01`, `ENF01`, `RG04` | Validé | Tests `AuthSecurityIntegrationTest` + `run_e2e_smoke_and_security.sh` (401/403 vérifiés) |
| **R02 — Image non conforme** | `EF04`, `RG01`, `ENF03` | Validé | `ImageQualityServiceTest` + `PlantImageWorkflowIntegrationTest` + E2E (MIME, résolution, flou, exposition, EICAR) |
| **R03 — Image valide & diagnostic** | `EF05`–`EF10` | Validé | MinIO + RabbitMQ `image.uploaded` + `diagnosis.requested` + gRPC + `modelVersion` persisté |
| **R04 — Résultat incertain** | `EF08`, `RG02` | Validé | Statut `ABSTAINED` sous seuil (Java + Python), aucune alerte créée |
| **R05 — Décision agronome** | `EF11`–`EF13` | Validé | `AgronomistReviewWorkflowTest` + `DatasetSampleWorkflowTest` + E2E (export CSV) |
| **R06 — Alerte & notification** | `EF14`, `EF15`, `RG03` | Validé | `PlantHealthAlertWorkflowTest` + `NotificationWorkflowTest` + E2E (idempotent, uniquement après confirmation humaine) |
| **R07 — Panne & duplication** | `ENF05`, `EF06` | Validé | Resilience4j fallback + `Idempotency-Key` + `processed_events` + RabbitMQ DLQ |
| **R08 — Livraison automatisée** | `US26`–`US31` | Validé | `Jenkinsfile` + `sonar-project.properties` + `deploy-and-rollback.sh` + APK release |

---

## 4. Limites IA explicites et précautions scientifiques
- Conformément à l'étude expérimentale OLV-2, la plateforme fournit une **aide à la décision** et ne remplace pas l'expertise agronomique (`RG02`, `RG03`).
- Les localisations retournées sont des **boîtes englobantes (détection)** et non des masques de segmentation (aucun masque n'étant disponible dans le dataset initial).
- La robustesse en conditions réelles hors-distribution (OOD : autres appareils, éclairages, régions marocaines) ainsi que la validation terrain de la calibration par *temperature scaling* nécessitent la poursuite de la collecte locale via `dataset-service`.
