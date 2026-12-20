# Conception UML et Architecture Technique — Plateforme OLV-2

Ce document regroupe les diagrammes d'architecture et de conception UML du Sprint 1 pour la plateforme intelligente de diagnostic précoce des maladies de l'olivier.

---

## 1. Diagramme d'architecture globale

```mermaid
flowchart LR
    Mobile["Application Mobile Flutter\n(Agriculteur / Agronome / Admin)"] -->|REST HTTPS + Bearer JWT| GW["API Gateway\nSpring Cloud Gateway :8080"]
    GW -.->|Service Discovery| EUREKA["Discovery Service\nNetflix Eureka :8761"]

    GW --> AUTH["auth-service :8081"]
    GW --> IMG["plant-image-service :8082"]
    GW --> DIAG["disease-diagnosis-service :8083"]
    GW --> REV["agronomist-review-service :8084"]
    GW --> ALERT["plant-health-alert-service :8085"]
    GW --> NOTIF["notification-service :8086"]
    GW --> DS["dataset-service :8087"]

    AUTH --> DB1[("PostgreSQL\nauth_db")]
    IMG --> DB2[("PostgreSQL\nplant_image_db")]
    IMG --> MINIO[("MinIO\nObject Storage")]
    DIAG --> DB3[("PostgreSQL\ndiagnosis_db")]
    REV --> DB4[("PostgreSQL\nreview_db")]
    ALERT --> DB5[("PostgreSQL\nalert_db")]
    NOTIF --> DB6[("PostgreSQL\nnotification_db")]
    DS --> DB7[("PostgreSQL\ndataset_db")]

    IMG -.->|image.uploaded| MQ(("RabbitMQ"))
    DIAG <-->|diagnosis.requested / completed / failed| MQ
    REV -.->|review.confirmed / corrected| MQ
    ALERT -.->|alert.created| MQ
    MQ -.-> NOTIF
    MQ -.-> DS

    DIAG -->|gRPC / Protobuf| AI["disease-inference-worker\nPython / PyTorch / YOLO11"]
    AI -->|Lecture sécurisée| MINIO
```

---

## 2. Diagramme de cas d'utilisation global

```mermaid
flowchart LR
    Farmer(["Agriculteur"])
    Agronomist(["Agronome"])
    Admin(["Administrateur"])
    AISystem(["Système IA"])

    subgraph Platform["Plateforme OLV-2"]
        UC1["S'inscrire / Se connecter (JWT)"]
        UC2["Gérer ses parcelles"]
        UC3["Photographier et envoyer une image"]
        UC4["Contrôler la qualité de l'image"]
        UC5["Demander un diagnostic IA"]
        UC6["Exécuter l'inférence Deep Learning"]
        UC7["Consulter diagnostic et historique"]
        UC8["Consulter la file de validation"]
        UC9["Confirmer / Corriger / Rejeter diagnostic"]
        UC10["Enregistrer annotation corrigée"]
        UC11["Générer alerte phytosanitaire"]
        UC12["Recevoir notifications et alertes"]
        UC13["Créer et habiliter les agronomes"]
        UC14["Gérer comptes, rôles et supervision"]
    end

    Farmer --> UC1
    Farmer --> UC2
    Farmer --> UC3
    Farmer --> UC5
    Farmer --> UC7
    Farmer --> UC12

    UC3 --> UC4
    UC5 --> UC6
    AISystem --> UC6

    Agronomist --> UC1
    Agronomist --> UC8
    Agronomist --> UC9
    UC9 --> UC10
    UC9 --> UC11
    UC11 --> UC12

    Admin --> UC1
    Admin --> UC13
    Admin --> UC14
```

---

## 3. Diagrammes de séquence

### 3.1. Authentification JWT et accès sécurisé (Sprint 1)

```mermaid
sequenceDiagram
    actor User as Utilisateur (Flutter)
    participant GW as API Gateway
    participant Auth as auth-service
    participant DB as auth_db
    participant Svc as Microservice Métier

    User->>GW: POST /api/auth/login (email, password)
    GW->>Auth: Forward /api/auth/login
    Auth->>DB: findByEmail(email)
    DB-->>Auth: User (passwordHash BCrypt, role, enabled)
    Auth->>Auth: Vérifie BCrypt + génère Access JWT & Refresh Token
    Auth->>DB: Sauvegarde RefreshToken (expiration, non révoqué)
    Auth-->>GW: 200 OK (accessToken, refreshToken, user)
    GW-->>User: 200 OK

    User->>GW: GET /api/plant-images (Authorization: Bearer JWT)
    GW->>GW: JwtAuthenticationFilter valide signature & expiration
    GW->>Svc: Forward avec Bearer JWT + X-Auth-User-Id + X-Auth-User-Role
    Svc->>Svc: Spring Security vérifie JWT + @PreAuthorize(role)
    Svc-->>GW: 200 OK
    GW-->>User: 200 OK
```

### 3.2. Parcours métier complet (Sprints 2 & 3)

```mermaid
sequenceDiagram
    actor Farmer as Agriculteur
    actor Agro as Agronome
    participant GW as API Gateway
    participant IMG as plant-image-service
    participant DIAG as disease-diagnosis-service
    participant MQ as RabbitMQ
    participant AI as disease-inference-worker (gRPC)
    participant REV as agronomist-review-service
    participant ALERT as plant-health-alert-service
    participant NOTIF as notification-service

    Farmer->>GW: POST /api/plant-images (photo + parcelId)
    GW->>IMG: Upload & contrôle qualité
    IMG-->>Farmer: 201 Created (imageId, qualityStatus=VALID)

    Farmer->>GW: POST /api/disease-diagnoses (imageId)
    GW->>DIAG: Crée diagnostic (PENDING)
    DIAG->>MQ: Publish diagnosis.requested
    DIAG-->>Farmer: 202 Accepted (diagnosisId)

    MQ->>DIAG: Consume diagnosis.requested (PROCESSING)
    DIAG->>AI: gRPC AnalyzeImage(imageId, objectKey)
    AI-->>DIAG: DiagnosisResponse(detections, confidence, modelVersion)
    DIAG->>DIAG: Calibration + seuil d'abstention (COMPLETED ou ABSTAINED)
    DIAG->>MQ: Publish diagnosis.completed

    MQ->>REV: Ajoute dossier à la file de validation
    MQ->>NOTIF: Notifie l'agriculteur (résultat provisoire prêt)

    Agro->>GW: POST /api/agronomist-reviews/{diagnosisId}/decision (CONFIRMED)
    GW->>REV: Historise décision experte
    REV->>MQ: Publish review.confirmed (+ review.corrected si corrigé)
    MQ->>ALERT: Crée alerte priorisée (gravité × surface × confiance)
    ALERT->>MQ: Publish alert.created
    MQ->>NOTIF: Notifie l'agriculteur (alerte confirmée)
```

---

## 4. Diagramme de classes par microservice

```mermaid
classDiagram
    namespace auth_service {
        class User {
            +UUID id
            +String fullName
            +String email
            +String passwordHash
            +Role role
            +boolean enabled
            +Instant createdAt
            +Instant updatedAt
        }
        class RefreshToken {
            +UUID id
            +String token
            +UUID userId
            +Instant expiresAt
            +boolean revoked
            +Instant createdAt
        }
        class Role {
            <<enumeration>>
            ROLE_FARMER
            ROLE_AGRONOMIST
            ROLE_ADMIN
        }
    }

    namespace plant_image_service {
        class Parcel {
            +UUID id
            +UUID ownerId
            +String name
            +String region
            +String oliveVariety
            +Double areaHectares
            +Instant createdAt
        }
        class PlantImage {
            +UUID id
            +UUID parcelId
            +UUID ownerId
            +String organType
            +String objectKey
            +String mimeType
            +Long fileSizeBytes
            +String qualityStatus
            +Double qualityScore
            +String rejectionReason
            +Instant capturedAt
        }
    }

    namespace disease_diagnosis_service {
        class Diagnosis {
            +UUID id
            +UUID imageId
            +UUID ownerId
            +String status
            +String primaryDisease
            +Double calibratedConfidence
            +String detectionsJson
            +String modelVersion
            +String correlationId
            +Instant createdAt
        }
    }

    namespace agronomist_review_service {
        class AgronomistReview {
            +UUID id
            +UUID diagnosisId
            +UUID agronomistId
            +String decision
            +String correctedDisease
            +String severityLevel
            +Double affectedAreaPct
            +String comment
            +Instant reviewedAt
        }
    }

    namespace plant_health_alert_service {
        class PlantHealthAlert {
            +UUID id
            +UUID reviewId
            +UUID diagnosisId
            +UUID parcelId
            +UUID ownerId
            +String disease
            +Double priorityScore
            +String priorityLevel
            +String status
            +Instant createdAt
        }
    }

    namespace notification_service {
        class Notification {
            +UUID id
            +UUID recipientId
            +String type
            +String title
            +String message
            +UUID relatedResourceId
            +boolean read
            +Instant createdAt
        }
    }

    namespace dataset_service {
        class AnnotatedSample {
            +UUID id
            +UUID imageId
            +UUID diagnosisId
            +UUID reviewId
            +UUID agronomistId
            +String originalPrediction
            +String correctedLabel
            +String modelVersion
            +Instant validatedAt
        }
    }

    User "1" --> "0..*" RefreshToken : owns
    User --> Role : has
    Parcel "1" --> "0..*" PlantImage : contains
```

---

## 5. Modélisation des bases de données (Database per Service)

Chaque microservice possède sa propre base PostgreSQL isolée, versionnée par **Flyway** :

| Microservice | Base de données | Tables principales (V1) |
| :--- | :--- | :--- |
| `auth-service` | `auth_db` | `users`, `refresh_tokens` |
| `plant-image-service` | `plant_image_db` | `parcels`, `plant_images` |
| `disease-diagnosis-service` | `diagnosis_db` | `diagnoses` |
| `agronomist-review-service` | `review_db` | `agronomist_reviews` |
| `plant-health-alert-service` | `alert_db` | `plant_health_alerts` |
| `notification-service` | `notification_db` | `notifications` |
| `dataset-service` | `dataset_db` | `annotated_samples` |

Aucune clé étrangère inter-bases n'est utilisée : les références inter-services passent par des identifiants `UUID` immuables et des événements métier.

---

## 6. Diagramme de composants (Architecture interne Spring Boot)

```mermaid
flowchart TB
    Client["Requête HTTP / Gateway"] --> Sec["SecurityFilterChain\n(JwtAuthenticationFilter + RBAC)"]
    Sec --> Ctrl["@RestController\n(Validation @Valid + OpenAPI)"]
    Ctrl --> Map["Mapper\n(DTO <-> Entity)"]
    Ctrl --> Svc["@Service\n(Logique métier + Injection constructeur)"]
    Svc --> Repo["@Repository\n(Spring Data JPA)"]
    Repo --> DB[("PostgreSQL + Flyway")]
    Ctrl -.-> Exc["@RestControllerAdvice\n(GlobalExceptionHandler)"]
```

---

## 7. Diagramme de déploiement (Docker Compose — Sprint 1 & Cible)

```mermaid
flowchart TB
    subgraph Host["Serveur / Docker Host (Réseau privé olive-net)"]
        subgraph Edge["Point d'entrée"]
            GW["Container: api-gateway\nPort exposé 8080"]
            EUREKA["Container: discovery-service\nPort 8761"]
        end

        subgraph Services["Conteneurs Spring Boot (JRE 21 non-root)"]
            S1["auth-service :8081"]
            S2["plant-image-service :8082"]
            S3["disease-diagnosis-service :8083"]
            S4["agronomist-review-service :8084"]
            S5["plant-health-alert-service :8085"]
            S6["notification-service :8086"]
            S7["dataset-service :8087"]
        end

        subgraph Data["Persistance"]
            PG["Container: postgres:16-alpine\nVolume persistant pgdata\n(7 bases isolées)"]
        end

        subgraph Sprint2_4["Composants Sprints 2–4"]
            MINIO["MinIO (Sprint 2)"]
            RMQ["RabbitMQ (Sprint 2)"]
            AIW["disease-inference-worker (Sprint 2)"]
            MON["Prometheus + Grafana + SonarQube (Sprint 4)"]
        end
    end

    GW --> Services
    Services --> EUREKA
    Services --> PG
```
