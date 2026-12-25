# Architecture et Politique de Sécurité — SmartOlive (OLV-2)

## 1. Défense en profondeur (Defense in Depth)
La plateforme applique deux couches indépendantes de contrôle d'accès :
1. **API Gateway (`api-gateway`, `:8080`)** :
   - **Rate Limiting par IP** (`GatewayRateLimitFilter`, ordre `-150`) : fenêtre glissante/fixe configurable (`GATEWAY_RATE_LIMIT_MAX_REQUESTS=120/60s`), réponse `429 Too Many Requests` + en-têtes `Retry-After`, `X-RateLimit-Limit`, `X-RateLimit-Remaining`.
   - **Purge des en-têtes d'identité non fiables** (`JwtAuthenticationGlobalFilter`, ordre `-100`) : suppression systématique de tout `X-Auth-User-Id`, `X-Auth-User-Email`, `X-Auth-User-Role` fourni par un client externe avant validation JWT.
   - **Blocage des routes internes** : rejet explicite `403 Forbidden` sur `/internal/**`, `/actuator/gateway`, `/actuator/env`, `/actuator/beans`, `/actuator/heapdump`, `/actuator/configprops`.
   - **Limite de taille des requêtes** : rejet `413 Payload Too Large` au-delà de `10 Mo` (`GATEWAY_MAX_REQUEST_BYTES`).
   - **Validation JWT** : signature vérifiée, expiration contrôlée, réinjection des claims vérifiés + propagation `X-Correlation-Id`.
   - **En-têtes de sécurité HTTP** : `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`.
   - **CORS restreint** : origines configurables via `CORS_ALLOWED_ORIGINS` (`http://localhost:*,http://127.0.0.1:*,http://10.0.2.2:*` en dev).
2. **Microservices métier (validation indépendante)** :
   - Chaque service embarque son propre `JwtAuthenticationFilter` + `SecurityConfig` stateless + `@EnableMethodSecurity` (`@PreAuthorize`).
   - Contrôle d'autorisation au niveau ressource (**OWASP API1 — BOLA/IDOR**, règle `RG04`) : un `ROLE_FARMER` ne peut accéder qu'aux parcelles, images, diagnostics, alertes et notifications dont `ownerId == principal.userId()`.

---

## 2. Authentification, Sessions et Protection Brute-Force (`auth-service`)
- **Hachage des mots de passe** : `BCryptPasswordEncoder` (jamais stockés ni logués en clair).
- **Access Token JWT** : courte durée (`15 min` par défaut, `JWT_ACCESS_EXPIRATION_MS=900000`).
- **Refresh Token opaque** : 384 bits générés via `SecureRandom`, persistés en PostgreSQL (`refresh_tokens`), **rotation obligatoire à chaque rafraîchissement**, et révocation globale via `POST /api/auth/logout`.
- **Protection brute-force (`LoginAttemptService`)** : verrouillage temporaire (`15 min`, HTTP `429 Too Many Requests`) après `5` échecs consécutifs de connexion par email (`APP_LOGIN_MAX_ATTEMPTS`, `APP_LOGIN_LOCK_SECONDS`).
- **Anti-élévation de privilèges (`EF01` / `TC10`)** : `POST /api/auth/register` attribue exclusivement `ROLE_FARMER` et rejette explicitement (`400`) toute propriété JSON inconnue telle que `role` (`fail-on-unknown-properties: true`). Les comptes `ROLE_AGRONOMIST` sont provisionnés uniquement par `ROLE_ADMIN`.
- **Évolution production (RSA / TLS)** : la signature actuelle utilise HS256 avec secret Base64 ≥ 256 bits injecté par variable d'environnement `JWT_SECRET` (à remplacer par une paire de clés RSA/JWKS et terminaison HTTPS/TLS sur reverse proxy en production).

---

## 3. Matrice RBAC

| Fonctionnalité | `ROLE_FARMER` | `ROLE_AGRONOMIST` | `ROLE_ADMIN` |
| :--- | :---: | :---: | :---: |
| Créer / consulter ses parcelles (`RG04`) | ✅ (propres) | ✅ (lecture) | ✅ |
| Téléverser / consulter une image | ✅ (propres) | ✅ (lecture) | ✅ |
| Lancer / consulter un diagnostic | ✅ (propres) | ✅ (lecture) | ✅ |
| File de validation & décision experte (`RM05`) | ❌ (`403`) | ✅ | ✅ |
| Consulter / exporter le dataset corrigé | ❌ (`403`) | ✅ | ✅ |
| Consulter / acquitter les alertes | ✅ (propres) | ✅ | ✅ |
| Consulter / marquer ses notifications | ✅ (propres) | ✅ (propres) | ✅ (propres) |
| Gérer les utilisateurs & attribuer les rôles | ❌ (`403`) | ❌ (`403`) | ✅ |

---

## 4. Sécurité des fichiers images, gRPC, RabbitMQ et Données
- **Images (`plant-image-service`)** : limite `10 Mo`, scan antivirus (`DefaultAntivirusScanner` heuristique EICAR ou ClamAV `clmd`), vérification des magic bytes réels (`JPEG`/`PNG`), contrôle préalable des dimensions via `ImageReader` anti-*pixel bomb* (`maxPixels=25 MP`), contrôle qualité (résolution, netteté Laplacien, luminosité), **suppression des métadonnées EXIF/GPS par ré-encodage RGB** avant stockage dans un bucket **MinIO privé** avec UUID généré.
- **gRPC (`disease-diagnosis-service` ↔ `ai-worker`)** : limite `4 Mo` par message, deadline `15 s`, authentification interservices optionnelle `x-service-token`, support TLS/mTLS par variables d'environnement (`AI_WORKER_GRPC_TLS_*`), validation stricte côté serveur (`UUID`, `organ_type`, `object_key` sans `..` ni URL) et côté client Java (liste blanche des 7 maladies + `healthy`, bornes `[0,1]` sur confiances et boîtes englobantes).
- **RabbitMQ** : comptes dédiés par variables d'environnement, Dead Letter Queues (`olive.events.dlx`), `TypePrecedence.INFERRED`, idempotence via table `processed_events` (`RM08`).
- **Base de données & Conteneurs** : requêtes paramétrées Spring Data JPA (protection SQLi), **Database per Service**, neutralisation CSV Injection (`CWE-1236`), réseau Docker isolé `olive-net`, **10/10 Dockerfiles non-root**, aucun secret `.env` commité.
