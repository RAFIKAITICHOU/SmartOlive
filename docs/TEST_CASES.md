# Matrice de Traçabilité des Cas de Test (`TC01` – `TC30`) — SmartOlive

| ID | Scénario | Résultat attendu | Preuve / Test automatisé | Statut |
| :--- | :--- | :--- | :--- | :---: |
| **TC01** | Connexion valide | `200 OK` + JWT Access/Refresh | `AuthSecurityIntegrationTest`, `AuthServiceTest`, E2E | ✅ |
| **TC02** | Mot de passe incorrect | `401 Unauthorized` (+ verrouillage `429` après 5 échecs) | `AuthSecurityValidationTest.tc02_and_bruteForceLockoutAfterFiveFailedAttempts` | ✅ |
| **TC03** | Email invalide | `400 Bad Request` (`VALIDATION_ERROR`) | `AuthSecurityValidationTest.tc03_shouldRejectInvalidEmailWith400` | ✅ |
| **TC04** | JWT expiré | `401 Unauthorized` | `AuthSecurityValidationTest`, `GatewaySecurityFiltersTest` | ✅ |
| **TC05** | JWT signature invalide | `401 Unauthorized` | `AuthSecurityValidationTest`, `GatewaySecurityFiltersTest` | ✅ |
| **TC06** | Requête sans JWT | `401 Unauthorized` | `AuthSecurityIntegrationTest`, `JwtAuthenticationGlobalFilterTest`, E2E | ✅ |
| **TC07** | Rôle non autorisé | `403 Forbidden` | `*ControllerSecurityTest` (7 services) + E2E | ✅ |
| **TC08** | Accès à une parcelle d'autrui | `403 Forbidden` (`RG04`) | `PlantImageWorkflowIntegrationTest`, E2E (`R01/RG04`) | ✅ |
| **TC09** | Inscription email existant | `409 Conflict` | `AuthSecurityValidationTest.tc09_shouldRejectDuplicateEmailWith409` | ✅ |
| **TC10** | Tentative d'attribution rôle Admin | `400 Bad Request` (propriété `role` rejetée) | `AuthSecurityValidationTest.tc10_shouldRejectRoleMassAssignmentOnPublicRegister` | ✅ |
| **TC11** | Image valide | `VALID`, EXIF supprimé, stockée MinIO | `ImageSecurityHardeningTest`, `PlantImageWorkflowIntegrationTest`, E2E | ✅ |
| **TC12** | Exécutable renommé en `.jpg` | Rejet (`INVALID_IMAGE`) | `ImageSecurityHardeningTest.tc12_shouldRejectExecutableRenamedAsJpg` | ✅ |
| **TC13** | Image trop volumineuse (> 10 Mo) | `413 Payload Too Large` (Gateway/Controller) & rejet service | `GatewaySecurityFiltersTest.shouldRejectOversizedPayloadWith413`, `ImageSecurityHardeningTest` | ✅ |
| **TC14** | Image corrompue | Rejet (`INVALID_IMAGE`) | `ImageSecurityHardeningTest.tc14_shouldRejectCorruptedJpegPayload` | ✅ |
| **TC15** | Image trop floue | Rejet (`INVALID_IMAGE`) | `ImageQualityServiceTest` | ✅ |
| **TC16** | Fichier malveillant (EICAR) | Rejet (`INFECTED` / `INVALID_IMAGE`) | `ImageSecurityHardeningTest.tc16_shouldRejectMaliciousEicarPayload` | ✅ |
| **TC17** | Diagnostic sans image validée | Refus (`404` / `422`) | `DiagnosisWorkflowIntegrationTest` | ✅ |
| **TC18** | Score IA inférieur au seuil | Statut `ABSTAINED` | `DiagnosisOrchestratorServiceTest`, `test_worker.py` | ✅ |
| **TC19** | Validation par un agriculteur | `403 Forbidden` | `AgronomistReviewControllerSecurityTest`, E2E | ✅ |
| **TC20** | Validation par un agronome habilité | Décision enregistrée (`200/201`) | `AgronomistReviewWorkflowTest`, E2E (`R05`) | ✅ |
| **TC21** | Alerte sans validation humaine | Aucune alerte créée (`RG03`) | `PlantHealthAlertWorkflowTest`, E2E (`RG03`) | ✅ |
| **TC22** | Événement RabbitMQ dupliqué | Aucun doublon (`processed_events`) | `DiagnosisOrchestratorServiceTest`, `PlantHealthAlertWorkflowTest`, `DatasetSampleWorkflowTest`, `NotificationWorkflowTest` | ✅ |
| **TC23** | Worker Python indisponible | Erreur contrôlée (`FAILED` + fallback Resilience4j) | `DiagnosisOrchestratorServiceTest`, `GrpcInferenceWorkerClientContractTest` | ✅ |
| **TC24** | Message gRPC invalide / falsifié | Rejet client & serveur (`INVALID_ARGUMENT` / `UNAUTHENTICATED`) | `DiagnosisSecurityAndStateTest`, `test_worker.py` | ✅ |
| **TC25** | Création d'une alerte confirmée | Alerte créée + notification livrée | `PlantHealthAlertWorkflowTest`, `NotificationWorkflowTest`, E2E (`R06`) | ✅ |
| **TC26** | Tentative d'injection SQL / CSV | Rejetée sans exécution SQL / formule neutralisée | `AuthSecurityValidationTest.tc26_shouldSafelyRejectSqlInjectionPayloadInLogin`, `DatasetCsvSecurityTest` | ✅ |
| **TC27** | Dépassement du Rate Limit | `429 Too Many Requests` + `Retry-After` | `GatewaySecurityFiltersTest.shouldReturn429WhenRateLimitExceeded` | ✅ |
| **TC28** | Redémarrage d'un microservice | Persistance PostgreSQL + MinIO (volumes Docker) | `docker-compose.yml` (`pgdata`, `minio_data`, `rabbitmq_data`) | ✅ |
| **TC29** | Échec du Quality Gate | Pipeline Jenkins bloqué (`abortPipeline: true`) | `Jenkinsfile` (`waitForQualityGate abortPipeline: true`) | ✅ |
| **TC30** | Parcours utilisateur complet | Succès de bout en bout (`R01`–`R06`) | `tests/e2e/run_e2e_smoke_and_security.sh` (exécuté en live : **PASS en 10 s**) | ✅ |
