# Politique de Validation des Entrées & Gestion des Erreurs — SmartOlive

## 1. Principes de validation (Jakarta Bean Validation)
- Tous les endpoints REST séparent strictement les **DTO d'entrée/sortie** (`record`) des **entités JPA**.
- `spring.jackson.deserialization.fail-on-unknown-properties: true` est activé sur les services métier exposant des endpoints `POST`/`PUT`/`PATCH` : toute propriété non déclarée dans le contrat API (ex. `role`, `ownerId`, `status`) est rejetée explicitement avec `400 Bad Request` (**OWASP API3 — Mass Assignment**).
- Les paramètres d'URL (`@PathVariable UUID`) et de requête (`@RequestParam`) sont typés et validés (`@Validated`, `@PastOrPresent`).

## 2. Contraintes appliquées par DTO principal

| Service | DTO | Contraintes principales |
| :--- | :--- | :--- |
| `auth-service` | `RegisterRequest` | `fullName` (`@NotBlank`, `2..120`), `email` (`@NotBlank`, `@Email`, `<=180`), `password` (`@NotBlank`, `8..100`) — aucun champ `role` |
| `auth-service` | `LoginRequest` | `email` (`@NotBlank`, `@Email`), `password` (`@NotBlank`) |
| `auth-service` | `AdminCreateUserRequest` | `fullName`, `email`, `password`, `role` (`@NotNull`, enum `Role`) |
| `plant-image-service` | `CreateParcelRequest` | `name` (`@NotBlank`, `2..120`), `region` (`<=100`), `oliveVariety` (`<=100`), `areaHectares` (`@Positive`) |
| `plant-image-service` | `POST /api/plant-images` | `file` (Multipart ≤ 10 Mo, magic bytes JPEG/PNG, anti-pixel bomb ≤ 25 MP, EXIF supprimé), `parcelId` (`UUID`), `organType` (enum `LEAF/FRUIT/TREE`), `capturedAt` (`@PastOrPresent`) |
| `disease-diagnosis-service` | `CreateDiagnosisRequest` | `imageId` (`@NotNull`, `UUID`), `Idempotency-Key` header |
| `agronomist-review-service` | `ReviewDecisionRequest` | `decision` (`@NotNull`, enum `CONFIRMED/CORRECTED/REJECTED`), `correctedDisease` (liste blanche des 7 maladies + `healthy`), `severityLevel` (`LOW/MEDIUM/HIGH/CRITICAL`), `affectedAreaPct` (`0.0..100.0`), `comment` (`<=1000`) |

## 3. Format standardisé des réponses d'erreur (`@RestControllerAdvice`)
Tous les microservices et l'API Gateway retournent un format JSON homogène sans jamais exposer de stack trace, mot de passe ou token :

```json
{
  "timestamp": "2026-12-25T12:00:00Z",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/auth/register",
  "correlationId": "req-12345",
  "errors": {
    "email": "Email must be valid"
  }
}
```

### Codes HTTP standardisés
- `400` (`VALIDATION_ERROR` / `INVALID_REQUEST`) : champs invalides, UUID mal formé, propriété JSON inconnue.
- `401` (`UNAUTHORIZED` / `INVALID_TOKEN`) : JWT absent, expiré ou signature invalide, identifiants incorrects.
- `403` (`FORBIDDEN` / `INTERNAL_ROUTE_FORBIDDEN`) : rôle insuffisant, accès à la ressource d'un autre utilisateur (`RG04`), route interne bloquée.
- `404` (`RESOURCE_NOT_FOUND`) : ressource inexistante.
- `409` (`DUPLICATE_RESOURCE` / `INVALID_DIAGNOSIS_STATE`) : doublon (email, revue déjà soumise) ou transition d'état illégale (`RM10`).
- `413` (`PAYLOAD_TOO_LARGE`) : fichier ou requête dépassant `10 Mo`.
- `415` (`UNSUPPORTED_MEDIA_TYPE`) : Content-Type HTTP non supporté.
- `422` (`INVALID_IMAGE_FOR_DIAGNOSIS`) : tentative de diagnostic sur image non conforme (`RM02`).
- `429` (`TOO_MANY_REQUESTS` / `RATE_LIMIT_EXCEEDED`) : brute-force login ou dépassement de quota Gateway / Resilience4j.
- `500` (`INTERNAL_ERROR`) : erreur interne générique (sans stack trace).
- `503` (`EXTERNAL_SERVICE_UNAVAILABLE` / `EXTERNAL_SERVICE_ERROR`) : indisponibilité MinIO ou worker gRPC.
