# Règles Métier Implémentées et Vérifiées (`RM01` – `RM10`) — SmartOlive

| ID | Règle métier | Implémentation technique | Vérification automatisée |
| :--- | :--- | :--- | :--- |
| **RM01** | Une parcelle doit appartenir à un utilisateur autorisé. | `ParcelService.getAuthorizedParcelEntity` + contrôle `ownerId == principal.userId()` (`plant-image-service`). | `PlantImageWorkflowIntegrationTest`, `run_e2e_smoke_and_security.sh` (`403`) |
| **RM02** | Une image doit être validée avant le diagnostic (`RG01`). | `PlantImageService` ne publie `image.uploaded` que si `qualityStatus == VALID` ; `DiagnosisService` rejette toute image non `VALID` (`422`). | `PlantImageWorkflowIntegrationTest`, `DiagnosisWorkflowIntegrationTest`, `ImageSecurityHardeningTest` |
| **RM03** | Un diagnostic doit être associé à une image existante. | `DiagnosisService` vérifie la présence dans `known_images` avant création (`404` sinon). | `DiagnosisWorkflowIntegrationTest` |
| **RM04** | Un résultat IA incertain doit produire une abstention (`EF08`). | Double garde : `evaluate_abstention()` dans `ai-worker` et `shouldAbstain` dans `DiagnosisOrchestratorService` (seuil `0.45`). | `DiagnosisOrchestratorServiceTest`, `test_worker.py` |
| **RM05** | Seul un agronome habilité peut valider un diagnostic. | `@PreAuthorize("hasAnyRole('AGRONOMIST', 'ADMIN')")` sur `AgronomistReviewController` ; provisionnement exclusif par `ROLE_ADMIN` (`EF01`). | `AgronomistReviewControllerSecurityTest`, `AuthSecurityIntegrationTest` |
| **RM06** | Une décision experte doit être historisée. | Table `agronomist_reviews` (horodatage `reviewed_at`, `agronomist_id`, prédiction initiale, correction, commentaire) + unicité `diagnosis_id` (`409` en cas de doublon). | `AgronomistReviewWorkflowTest` |
| **RM07** | Une alerte d'intervention nécessite une confirmation humaine (`RG03`). | `PlantHealthAlertService` consomme uniquement `review.confirmed` et vérifie `decision ∈ {CONFIRMED, CORRECTED}` ; aucune route publique de création d'alerte. | `PlantHealthAlertWorkflowTest`, `run_e2e_smoke_and_security.sh` |
| **RM08** | Un événement RabbitMQ répété ne doit pas créer de doublon. | Table `processed_events` (`event_id` PK) dans les 5 microservices consommateurs + `Idempotency-Key` sur `POST /api/disease-diagnoses`. | `DiagnosisOrchestratorServiceTest`, `PlantHealthAlertWorkflowTest`, `DatasetSampleWorkflowTest`, `NotificationWorkflowTest` |
| **RM09** | Un diagnostic doit conserver la version du modèle utilisé. | Colonne `model_version` persistée sur `diagnoses`, propagée vers `review_queue_items`, `agronomist_reviews` et `annotated_samples`. | `DiagnosisOrchestratorServiceTest`, `GrpcInferenceWorkerClientContractTest`, E2E |
| **RM10** | Une transition de statut non autorisée doit être rejetée. | Machine à états stricte dans `Diagnosis` (`PENDING → PROCESSING → COMPLETED\|ABSTAINED\|FAILED`, `COMPLETED\|ABSTAINED → CONFIRMED`) levant `InvalidDiagnosisStateException`. | `DiagnosisSecurityAndStateTest` |

## Cycle de vie validé du diagnostic (`RM10`)

```mermaid
stateDiagram-v2
    [*] --> PENDING: POST /api/disease-diagnoses (image VALID)
    PENDING --> PROCESSING: Consommation diagnosis.requested
    PROCESSING --> COMPLETED: Confiance >= seuil (provisoire)
    PROCESSING --> ABSTAINED: Confiance < seuil / 0 détection
    PROCESSING --> FAILED: Erreur technique / worker indisponible
    FAILED --> PROCESSING: Reprise contrôlée
    COMPLETED --> CONFIRMED: Validation agronome (review.confirmed)
    ABSTAINED --> CONFIRMED: Validation/correction agronome
    CONFIRMED --> [*]
```
