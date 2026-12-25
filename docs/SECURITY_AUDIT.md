# Audit de Sécurité, Validation et Qualité — SmartOlive (OLV-2)

**Date :** 25 décembre 2026  
**Périmètre :** 9 microservices Java 21 / Spring Boot 3.4.4, worker IA Python (`ai-worker`), application Flutter (`mobile/`), contrat Protobuf (`proto/`), Docker Compose et pipeline Jenkins CI/CD.  
**Référentiels :** OWASP Top 10 (2021), OWASP API Security Top 10 (2023), OWASP File Upload Cheat Sheet, Cahier des Charges OLV-2 (`EF01`–`EF15`, `ENF01`–`ENF06`, `RG01`–`RG04`, `RM01`–`RM10`).

---

## 1. Cartographie des surfaces d'attaque auditées

| Composant | Exposition / Protocole | Authentification | Base / Stockage |
| :--- | :--- | :--- | :--- |
| `api-gateway` (`:8080`) | HTTP REST entrant (externe) | JWT GlobalFilter + CORS | Aucune |
| `discovery-service` (`:8761`) | Eureka interne | Réseau Docker privé | Mémoire |
| `auth-service` (`:8081`) | REST (`/api/auth/**`) | Public (`login/register/refresh`) + JWT/RBAC | PostgreSQL `olive_auth_db` |
| `plant-image-service` (`:8082`) | REST Multipart (`/api/plant-images/**`, `/api/parcels/**`) | JWT + RBAC + ownership (`RG04`) | PostgreSQL `olive_image_db` + MinIO privé |
| `disease-diagnosis-service` (`:8083`) | REST + RabbitMQ + client gRPC | JWT + RBAC + ownership (`RG04`) | PostgreSQL `olive_diagnosis_db` |
| `agronomist-review-service` (`:8084`) | REST + RabbitMQ | JWT + `ROLE_AGRONOMIST`/`ROLE_ADMIN` | PostgreSQL `olive_review_db` |
| `plant-health-alert-service` (`:8085`) | REST + RabbitMQ | JWT + RBAC + ownership (`RG04`) | PostgreSQL `olive_alert_db` |
| `notification-service` (`:8086`) | REST + RabbitMQ | JWT + ownership strict (`RG04`) | PostgreSQL `olive_notification_db` |
| `dataset-service` (`:8087`) | REST + Export CSV + RabbitMQ | JWT + `ROLE_AGRONOMIST`/`ROLE_ADMIN` | PostgreSQL `olive_dataset_db` |
| `ai-worker` (`:50051` / `:8000`) | gRPC interne + FastAPI `/health`, `/metrics` | Réseau Docker privé (+ token interservices ajouté) | MinIO lecture seule |
| `mobile/` (Flutter) | Android / iOS / Web (Chrome) | Bearer JWT + refresh auto + `FlutterSecureStorage` | Stockage sécurisé local |

---

## 2. Vulnérabilités et écarts identifiés lors de l'audit

| ID | Criticité | Catégorie OWASP | Problème détecté | Fichiers concernés | Correction appliquée |
| :--- | :---: | :--- | :--- | :--- | :--- |
| **AUD-01** | **Haute** | API2:2023 Broken Auth | Absence de protection contre le brute-force sur `POST /api/auth/login` (tentatives illimitées). | `auth-service/.../AuthService.java`, `LoginAttemptService.java` | Ajout d'un mécanisme de verrouillage temporaire (`5` échecs consécutifs → blocage `15 min`, HTTP `429 Too Many Requests`). |
| **AUD-02** | **Haute** | API4:2023 Unrestricted Resource Consumption | Absence de Rate Limiting et de limite explicite de taille de requête (`10 Mo`) au niveau de l'`api-gateway`. | `api-gateway/.../GatewayRateLimitFilter.java`, `JwtAuthenticationGlobalFilter.java` | Filtre Rate Limiting par IP (`429 Too Many Requests` + `Retry-After`) et contrôle `Content-Length > 10 Mo` (`413 Payload Too Large`) au Gateway. |
| **AUD-03** | **Haute** | A01:2021 / Header Spoofing | Les en-têtes `X-Auth-User-Id`, `X-Auth-User-Email`, `X-Auth-User-Role` envoyés par un client externe n'étaient pas systématiquement purgés sur les routes publiques au Gateway. | `api-gateway/.../JwtAuthenticationGlobalFilter.java` | Purge systématique des en-têtes `X-Auth-*` entrants sur toutes les requêtes avant ré-injection depuis le JWT vérifié. |
| **AUD-04** | **Haute** | File Upload / Privacy (CWE-200) | Les métadonnées EXIF (GPS, modèle de téléphone, commentaires, payloads polyglottes) n'étaient pas supprimées avant l'envoi dans MinIO. | `plant-image-service/.../PlantImageService.java`, `ImageQualityService.java` | Ré-encodage propre de l'image décodée (`BufferedImage` → JPEG/PNG neuf) avant stockage dans MinIO afin d'éliminer toute métadonnée EXIF/XMP/ICC. |
| **AUD-05** | **Haute** | API4:2023 / DoS (CWE-409) | Risque de bombe de décompression image (*pixel bomb*) : `ImageIO.read()` était appelé avant de lire les dimensions de l'image. | `plant-image-service/.../ImageQualityService.java`, `ImageQualityProperties.java` | Lecture préalable des dimensions via `ImageReader` avant décodage mémoire et rejet au-delà de `maxPixels` (25 MP) et `maxWidth`/`maxHeight`. |
| **AUD-06** | **Haute** | API6:2023 Business Flow (`RM10`) | Absence de garde sur les transitions d'état dans `Diagnosis` (`markConfirmed` ou `markProcessing` possibles depuis un état invalide). | `disease-diagnosis-service/.../entity/Diagnosis.java`, `InvalidDiagnosisStateException.java` | Machine à états stricte dans `Diagnosis` rejetant toute transition illégale (`InvalidDiagnosisStateException` → HTTP `422`/`409`). |
| **AUD-07** | **Moyenne** | A03:2021 Injection (CWE-1236) | Injection de formules CSV (*CSV Formula Injection*) possible dans `DatasetSampleService.exportAsCsv()` si un libellé commence par `=`, `+`, `-`, `@`. | `dataset-service/.../DatasetSampleService.java` | Neutralisation stricte des cellules CSV (`'` devant `=`, `+`, `-`, `@`, `\t`, `\r`) + échappement RFC 4180. |
| **AUD-08** | **Moyenne** | API3:2023 Mass Assignment | Les DTO acceptaient implicitement les propriétés JSON inconnues (`role` envoyé dans `POST /api/auth/register` silencieusement ignoré au lieu d'être rejeté explicitement). | `auth-service/src/main/resources/application.yml`, `RegisterRequest.java` | Activation de `spring.jackson.deserialization.fail-on-unknown-properties: true` sur les microservices métier : toute tentative d'envoi de `role` ou `ownerId` sur une requête publique est rejetée (`400 Bad Request`, `TC10`). |
| **AUD-09** | **Moyenne** | A05:2021 Security Misconfiguration | CORS configuré avec `allowedOriginPatterns: "*"` et absence d'en-têtes de sécurité HTTP (`X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`) + routes internes non filtrées au Gateway. | `api-gateway/src/main/resources/application.yml`, `JwtAuthenticationGlobalFilter.java` | Origines CORS paramétrées via `${CORS_ALLOWED_ORIGINS:http://localhost:*,http://127.0.0.1:*}`, blocage des routes internes `/internal/**`, ajout des en-têtes de sécurité HTTP. |
| **AUD-10** | **Moyenne** | API8 / gRPC Trust Boundary | Absence d'authentification interservices gRPC (`x-service-token`), de limite explicite de taille des messages gRPC, et de validation stricte côté Java des classes/confiances/bounding boxes retournées par le worker. | `disease-diagnosis-service/.../GrpcInferenceWorkerClient.java`, `GrpcClientConfig.java`, `ai-worker/app/grpc_server.py`, `ai-worker/app/config.py` | Validation des classes autorisées (7 maladies de l'olivier), bornes `[0,1]` sur confiances et boîtes englobantes, validation UUID `image_id` + `organ_type`, limite `4 Mo` gRPC, token interservices optionnel/configurable et support TLS/mTLS par variables d'environnement. |
| **AUD-11** | **Moyenne** | Error Handling / Observability | Les réponses d'erreur REST variaient légèrement entre microservices et n'exposaient pas uniformément `code`, `errors` et `correlationId` (ni `413`/`415`/`422`/`429`/`503`). | `GlobalExceptionHandler.java` & `ApiErrorResponse.java` des microservices | Uniformisation des réponses d'erreur avec `status`, `code`, `message`, `errors`, `correlationId`, sans aucune fuite de stack trace. |
| **AUD-12** | **Faible** | A02:2021 Cryptographic Failures | Clés JWT et secrets de développement disposaient de valeurs par défaut dans `application.yml` (adapté au local uniquement ; signature HMAC HS256 active, RSA asymétrique documentée pour la production). | `application.yml`, `.env.example`, `docs/SECURITY.md` | Maintien du chargement par variables d'environnement sans secret commité, documentation de la migration RSA/Vault et avertissement explicite pour les déploiements staging/production. |

---

## 3. Synthèse des points déjà conformes avant remédiation
- Aucun fichier `.env` ni clé privée suivi dans Git (`.gitignore` vérifié).
- Tous les **10 Dockerfiles** (9 Java + 1 Python) s'exécutent déjà en utilisateur non-root (`spring` / `worker`).
- Défense en profondeur déjà en place : chaque microservice valide lui-même le JWT et applique `@PreAuthorize` indépendamment du Gateway.
- Pattern **Database per Service** respecté (7 bases PostgreSQL distinctes + Flyway), zéro SQL concaténé (Spring Data JPA paramétré).
- Règle critique **`RG03`** (aucune alerte sans confirmation humaine) et **`RG01`** (aucune inférence sur image invalide) déjà appliquées dans l'architecture événementielle.
