# Rapport Final de Qualité, Sécurité et Tests — SmartOlive (`v1.1.0`)

**Date d'exécution réelle :** 25 décembre 2026  
**Périmètre :** Durcissement sécurité, validation des entrées, règles métier (`RM01`–`RM10`), tests automatisés (`TC01`–`TC30`) et support Flutter Web.

---

## 1. Résultats réels des tests automatisés exécutés

| Suite de tests | Outil | Exécutés | Réussis | Échecs / Erreurs |
| :--- | :--- | :---: | :---: | :---: |
| **Backend Java 21 (9 microservices)** | Maven Surefire + JUnit 5 + Mockito + MockMvc + gRPC InProcess | **69** | **69** | **0 / 0** |
| **Worker IA Python (`ai-worker/`)** | Pytest + FastAPI `TestClient` + gRPC Servicer | **8** | **8** | **0 / 0** |
| **Application Mobile / Web (`mobile/`)** | `flutter test` (Widget & Unit) | **6** | **6** | **0 / 0** |
| **Total tests unitaires / intégration / sécurité** | — | **83** | **83** | **0 / 0** |
| **Audit Sécurité Statique** | `tests/security/run_security_audit.sh` | **PASS** | **PASS** | 0 secret `.env`, 10/10 Dockerfiles non-root |
| **Scénario E2E Live (`R01`–`R06`, 13 conteneurs)** | `tests/e2e/run_e2e_smoke_and_security.sh` | **PASS** | **PASS** | Validé sur stack Docker complète (`10 s`) |

---

## 2. Couverture de code réelle mesurée (JaCoCo XML — hors stubs Protobuf `**/grpc/v1/**`)

| Microservice | Tests | Lignes couvertes / totales | Couverture mesurée |
| :--- | :---: | :---: | :---: |
| `dataset-service` | 5 | `210 / 223` | **94,2 %** |
| `api-gateway` | 9 | `115 / 127` | **90,6 %** |
| `plant-health-alert-service` | 4 | `265 / 296` | **89,5 %** |
| `agronomist-review-service` | 4 | `342 / 384` | **89,1 %** |
| `auth-service` | 16 | `300 / 357` | **84,0 %** |
| `notification-service` | 4 | `194 / 238` | **81,5 %** |
| `plant-image-service` | 15 | `487 / 605` | **80,5 %** |
| `disease-diagnosis-service` | 11 | `488 / 626` | **78,0 %** |
| `discovery-service` | 1 | `1 / 3` | **33,3 %** (bootstrap Eureka) |
| **TOTAL BACKEND CONSOLIDÉ** | **69** | **`2 402 / 2 859`** | **84,0 %** ✅ (objectif `>= 80 %`) |

---

## 3. Vulnérabilités auditées et corrigées (`AUD-01` – `AUD-12`)

1. **`AUD-01` (Brute-force login)** : ajout de `LoginAttemptService` + `TooManyRequestsException` (`429` après 5 échecs consécutifs).
2. **`AUD-02` (Rate limit & taille max au Gateway)** : ajout de `GatewayRateLimitFilter` (`429` + `Retry-After`) et contrôle `Content-Length > 10 Mo` (`413`) dans `JwtAuthenticationGlobalFilter`.
3. **`AUD-03` (Header spoofing `X-Auth-*`)** : purge systématique des en-têtes `X-Auth-User-Id/Email/Role` entrants sur toutes les routes.
4. **`AUD-04` (Métadonnées EXIF/GPS & polyglottes)** : ré-encodage RGB propre (`ImageQualityService.stripMetadataAndSanitize`) avant stockage dans MinIO.
5. **`AUD-05` (Image decompression / pixel bomb)** : vérification des dimensions via `ImageReader` avant décodage mémoire (`maxPixels = 25 MP`).
6. **`AUD-06` (`RM10` Machine à états diagnostic)** : transitions illégales rejetées par `InvalidDiagnosisStateException` (`409`).
7. **`AUD-07` (CSV Formula Injection)** : neutralisation des préfixes `=`, `+`, `-`, `@`, `\t` dans `DatasetSampleService.exportAsCsv()`.
8. **`AUD-08` (Mass Assignment)** : `fail-on-unknown-properties: true` activé (rejet explicite `400` de toute tentative d'injection de `role` lors de l'inscription).
9. **`AUD-09` (CORS & routes internes)** : origines CORS paramétrables (`CORS_ALLOWED_ORIGINS`), blocage `403` de `/internal/**` et endpoints Actuator sensibles, en-têtes `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`.
10. **`AUD-10` (Durcissement gRPC)** : validation stricte UUID + `organ_type` + `object_key`, liste blanche des 7 classes et bornes `[0,1]` côté Java, limite `4 Mo`, support `x-service-token` et TLS/mTLS par variables d'environnement.
11. **`AUD-11` (Erreurs standardisées)** : `@RestControllerAdvice` uniformisé (`status`, `code`, `message`, `errors`, `correlationId`, sans stack trace) sur tous les microservices.

---

## 4. État SonarQube, Jenkins, Points restants et Recommandations

- **SonarQube & Quality Gate :** Configuration complète prête ([sonar-project.properties](file:///Users/ichou/Documents/Diagnostic%20des%20maladies%20de%20l%E2%80%99olivier/App/sonar-project.properties), `docker-compose.observability.yml` sur `:9002`, couverture JaCoCo locale déjà à **84,0 % >= 80 %**). L'exécution effective sur un serveur SonarQube dédié s'effectue via :
  ```bash
  docker compose -f docker-compose.yml -f docker-compose.observability.yml up -d sonarqube
  mvn -f backend/pom.xml sonar:sonar -Dsonar.host.url=http://localhost:9002 -Dsonar.token=<TOKEN>
  ```
- **Pipeline Jenkins CI/CD :** [Jenkinsfile](file:///Users/ichou/Documents/Diagnostic%20des%20maladies%20de%20l%E2%80%99olivier/App/Jenkinsfile) configuré avec 9 étapes automatisées (Build, Tests parallèles, Quality Gate bloquant, Trivy, Staging + E2E + Rollback automatique). Non exécuté sur une instance Jenkins distante dans cet environnement local.
- **Recommandations avant mise en production réelle :**
  1. Passer la signature JWT de HS256 vers une paire asymétrique **RSA-256 / JWKS** et injecter les secrets via Vault ou Jenkins Credentials.
  2. Activer **HTTPS / TLS** sur le reverse proxy frontal et **mTLS** (`AI_WORKER_GRPC_TLS_*`) + `AI_WORKER_GRPC_SERVICE_TOKEN` entre `disease-diagnosis-service` et `ai-worker`.
  3. Basculer `ANTIVIRUS_MODE=clamav` avec un conteneur `clamav/clamav` dédié et installer `trivy` + OWASP Dependency-Check sur l'agent Jenkins.
  4. Utiliser Redis (`Spring Cloud Gateway RequestRateLimiter`) pour le Rate Limiting distribué si l'API Gateway est répliqué sur plusieurs instances.
  5. Mettre en place des sauvegardes automatisées `pg_dump` + test de restauration périodique des 7 bases PostgreSQL.
