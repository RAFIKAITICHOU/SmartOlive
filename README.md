# Platforme Intelligente de Diagnostic Précoce des Maladies de l'Olivier (OLV-2)

Plateforme distribuée basée sur une architecture **microservices (Java 21 / Spring Boot 3.4 / Spring Cloud)**, le **Deep Learning (YOLO11n, ConvNeXt-Tiny, ResNet18, ByteTrack)**, une application mobile **Flutter** et une démarche **DevOps (Docker, Jenkins, SonarQube, Prometheus/Grafana)**.

## Avancement par Sprint

- [x] **Sprint 1 — Analyse, conception, architecture et sécurité**
  - Cahier des charges, Product Backlog et diagrammes UML (`docs/`)
  - Structure du dépôt GitHub (`main`, `develop`)
  - 9 microservices Spring Boot initialisés avec architecture en couches et Spring IoC
  - Service Discovery (**Netflix Eureka**) et **Spring Cloud Gateway**
  - **Auth Service** complet : Spring Security, BCrypt, JWT (Access + Refresh Token rotation/révocation), RBAC (`ROLE_FARMER`, `ROLE_AGRONOMIST`, `ROLE_ADMIN`)
  - Validation JWT au niveau de l'API Gateway **et** de chaque microservice métier
  - Pattern **Database per Service** (PostgreSQL + migrations **Flyway**)
  - Documentation interactive **Swagger / OpenAPI 3** avec authentification Bearer JWT
  - **Dockerfiles** multi-stage, **Docker Compose** et **Jenkinsfile** initial + tests unitaires **JUnit 5 / Mockito**
- [x] **Sprint 2 — Intégration Deep Learning, MinIO, gRPC et RabbitMQ**
  - `plant-image-service` : gestion des parcelles (`EF02`), contrôle qualité image (MIME réel, taille, résolution, flou Laplacien, exposition, antivirus) (`EF04`, `RG01`), stockage privé **MinIO** (`EF05`) et publication RabbitMQ `image.uploaded`
  - `ai-worker` (Python / gRPC `:50051` + FastAPI `:8000`) : préchargement des modèles au démarrage, lecteur MinIO sécurisé, calibration *temperature scaling* et seuil d'abstention (`EF07`, `EF08`)
  - `disease-diagnosis-service` : contrat gRPC généré depuis `proto/disease_inference.proto`, file asynchrone RabbitMQ + Dead Letter Queues (`diagnosis.requested`, `diagnosis.completed`, `diagnosis.failed`), idempotence (`Idempotency-Key` + `processed_events`), gestion de l'incertitude (`ABSTAINED`) et résilience **Resilience4j** (Circuit Breaker, Retry, Rate Limiter)
  - Docker Compose enrichi (PostgreSQL, MinIO `:9000/:9001`, RabbitMQ `:5672/:15672`, `disease-inference-worker`) + tests automatisés Java & Pytest
- [x] **Sprint 3 — Validation agronomique, alertes, notifications et application Flutter**
  - `agronomist-review-service` : file de validation priorisant les cas incertains (`ABSTAINED`), décisions expertes historisées (`CONFIRMED`, `CORRECTED`, `REJECTED`), publication RabbitMQ (`review.confirmed`, `review.corrected`, `review.rejected`)
  - `dataset-service` : conservation idempotente des annotations corrigées et export CSV (`/api/dataset/export`)
  - `plant-health-alert-service` : création d'alertes **exclusivement après confirmation humaine (`RG03`)**, priorité `gravité × surface × confiance`, accusé de réception
  - `notification-service` : notifications applicatives événementielles idempotentes (`diagnosis.completed`, `alert.created`, `review.rejected`)
  - Application mobile **Flutter** (`mobile/`) en Clean Architecture + Riverpod + Dio (JWT & auto-refresh) + Secure Storage + Image Picker, couvrant les 3 profils (Agriculteur, Agronome, Administrateur)
- [x] **Sprint 4 — Tests avancés, SonarQube, CI/CD complet, monitoring et déploiement**
  - Observabilité **Micrometer + Prometheus + Grafana** (métriques HTTP/JVM + métriques métier `olive_diagnoses_total`, `ai_worker_inferences_total`, dashboard pré-provisionné) et **SonarQube** (`docker-compose.observability.yml`, `sonar-project.properties`)
  - Pipeline **Jenkinsfile** complet : build, tests parallèles (Maven/JaCoCo, Pytest, Flutter), SonarQube Quality Gate, Trivy security scan, déploiement staging + smoke/E2E + rollback automatique (`infrastructure/scripts/deploy-and-rollback.sh`), release APK Android
  - Suites de tests API (**Postman**), charge (**JMeter** 20 VU), sécurité (**Trivy/audit**) et **End-to-End** (`tests/e2e/run_e2e_smoke_and_security.sh`)
  - Documentation finale (`docs/installation-and-deployment.md`, `docs/user-guide.md`, `docs/final-report-summary.md`) et APK Android Release (`mobile/build/app/outputs/flutter-apk/app-release.apk`)

## Architecture du dépôt

```text
.
├── backend/
│   ├── pom.xml                        # Parent Maven (Java 21, Spring Boot 3.4.4, Spring Cloud 2024.0.1)
│   ├── discovery-service/             # Eureka Server (8761)
│   ├── api-gateway/                   # Spring Cloud Gateway + JWT Filter (8080)
│   ├── auth-service/                  # Authentification, RBAC, JWT, Refresh Tokens (8081)
│   ├── plant-image-service/           # Parcelles, images, contrôle qualité, MinIO (8082)
│   ├── disease-diagnosis-service/     # Orchestration diagnostic IA & historique (8083)
│   ├── agronomist-review-service/     # Validation et correction experte (8084)
│   ├── plant-health-alert-service/    # Alertes phytosanitaires post-validation (8085)
│   ├── notification-service/          # Notifications utilisateurs (8086)
│   └── dataset-service/               # Conservation des annotations corrigées (8087)
├── ai-worker/                         # Worker Python PyTorch / YOLO11 / gRPC (Sprint 2)
├── mobile/                            # Application Flutter (Sprint 3)
├── proto/                             # Contrats Protocol Buffers (gRPC)
├── tests/                             # Collections Postman, JMeter, E2E (Sprints 2–4)
├── infrastructure/
│   └── postgres/                      # Scripts d'initialisation Database per Service
├── docs/
│   ├── requirements.md                # Analyse des besoins, règles de gestion et Backlog
│   └── uml/
│       └── architecture-and-uml.md    # Diagrammes UML et architecture technique
├── docker-compose.yml
├── Jenkinsfile
├── .env.example
└── README.md
```

## Ports et endpoints principaux

| Service | Port | Route Gateway | Swagger UI |
| :--- | :---: | :--- | :--- |
| `discovery-service` | `8761` | — | `http://localhost:8761` |
| `api-gateway` | `8080` | Point d'entrée unique | `http://localhost:8080/swagger-ui.html` |
| `auth-service` | `8081` | `/api/auth/**` | `http://localhost:8081/swagger-ui.html` |
| `plant-image-service` | `8082` | `/api/plant-images/**`, `/api/parcels/**` | `http://localhost:8082/swagger-ui.html` |
| `disease-diagnosis-service` | `8083` | `/api/disease-diagnoses/**` | `http://localhost:8083/swagger-ui.html` |
| `agronomist-review-service` | `8084` | `/api/agronomist-reviews/**` | `http://localhost:8084/swagger-ui.html` |
| `plant-health-alert-service` | `8085` | `/api/alerts/**` | `http://localhost:8085/swagger-ui.html` |
| `notification-service` | `8086` | `/api/notifications/**` | `http://localhost:8086/swagger-ui.html` |
| `dataset-service` | `8087` | `/api/dataset/**` | `http://localhost:8087/swagger-ui.html` |

## Démarrage rapide

### 1. Compilation et tests unitaires (Maven)

```bash
cd backend
mvn clean verify
```

### 2. Lancement avec Docker Compose

```bash
cp .env.example .env
docker compose up --build
```

### 3. Compte administrateur initial (environnement de développement)

Au démarrage de `auth-service` avec le profil par défaut, un compte administrateur initial est provisionné si absent :
- **Email** : `admin@olive-platform.ma` (configurable via `APP_ADMIN_EMAIL`)
- **Mot de passe** : `Admin@2026!` (configurable via `APP_ADMIN_PASSWORD`)

> **Important :** Changez les secrets (`JWT_SECRET`, mots de passe PostgreSQL et admin) avant tout déploiement hors développement.
