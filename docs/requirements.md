# Analyse des Besoins et Product Backlog — Projet OLV-2

**Projet :** Conception et réalisation d'une plateforme intelligente de diagnostic précoce des maladies de l'olivier  
**Référence :** Sujet OLV-2 (EMSI — AIT ICHOU Rafik)  
**Modèles IA acquis :** YOLO11n (2,61 M params), YOLO11n Far-view (960 px), ByteTrack, ConvNeXt-Tiny (84,3 % Macro-F1), ResNet18 (83,2 % Macro-F1), EfficientNet-B0 (81,5 %), ViT-Tiny (80,3 %), SVM (56,3 %) sur 7 classes (`peacock_spot`, `aculus`, `tuberculosis`, `psyllid`, `black_scale`, `anthracnose`, `olive_fly`).

---

## 1. Acteurs du système

| Acteur | Rôle JWT | Responsabilités principales |
| :--- | :--- | :--- |
| **Agriculteur** | `ROLE_FARMER` | S'inscrire, se connecter, gérer ses parcelles, envoyer des photos d'oliviers (feuille, fruit, arbre), consulter ses diagnostics et ses alertes phytosanitaires. |
| **Agronome** | `ROLE_AGRONOMIST` | Consulter la file de diagnostics à valider, examiner l'image et les lésions détectées, confirmer, corriger ou rejeter un diagnostic, documenter la gravité et la surface affectée. |
| **Administrateur** | `ROLE_ADMIN` | Créer et habiliter les comptes agronomes (pas d'auto-inscription libre pour les experts), gérer les rôles et statuts utilisateurs, superviser la plateforme. |
| **Système IA** | Interne (gRPC) | Exécuter l'inférence Deep Learning (détection/classification), retourner les classes top-k, scores, boîtes englobantes et version du modèle. Ne déclenche jamais d'alerte seul. |

---

## 2. Règles de gestion fondamentales

- **RG01 — Filtrage qualité préalable :** Une image inexploitable (floue, mal exposée, mauvais MIME, trop petite, infectée) est rejetée ou marquée `INVALID_IMAGE` et ne doit jamais être envoyée au worker IA.
- **RG02 — Caractère provisoire du diagnostic IA :** Toute prédiction automatique reste provisoire tant qu'un agronome ne l'a pas validée.
- **RG03 — Validation humaine obligatoire avant alerte :** Aucune alerte d'intervention phytosanitaire n'est créée sans décision humaine confirmée par un agronome.
- **RG04 — Cloisonnement des données :** Chaque ressource (parcelle, image, diagnostic, alerte, notification) est rattachée à un propriétaire ou à un périmètre d'accès vérifié au niveau métier.

---

## 3. Besoins fonctionnels (EF01 – EF15)

| ID | Exigence | Priorité | Microservice(s) | Sprint |
| :--- | :--- | :---: | :--- | :---: |
| **EF01** | Authentification, inscription agriculteur, habilitation agronome par admin, JWT Access/Refresh & RBAC | M | `auth-service`, `api-gateway` | 1 |
| **EF02** | Gestion des parcelles (nom, variété, région, propriétaire) | M | `plant-image-service` | 2 |
| **EF03** | Capture et import de photos (feuille, fruit, arbre) depuis Flutter | M | `plant-image-service`, `mobile` | 2–3 |
| **EF04** | Contrôle qualité image (MIME réel, taille, résolution, flou, exposition, antivirus) | M | `plant-image-service` | 2 |
| **EF05** | Stockage objet privé dans MinIO + métadonnées PostgreSQL | M | `plant-image-service` | 2 |
| **EF06** | Demande asynchrone de diagnostic via RabbitMQ (`202 Accepted`, idempotence) | M | `disease-diagnosis-service` | 2 |
| **EF07** | Inférence synchrone Java → Python via gRPC / Protobuf | M | `disease-diagnosis-service`, `ai-worker` | 2 |
| **EF08** | Gestion de l'incertitude, calibration (temperature scaling) et statut `ABSTAINED` | M | `disease-diagnosis-service`, `ai-worker` | 2 |
| **EF09** | Présentation claire du diagnostic (boîtes si disponibles, score, `model_version`, avertissement provisoire) | M | `mobile`, `disease-diagnosis-service` | 3 |
| **EF10** | Historique persistant des diagnostics et transitions d'états | M | `disease-diagnosis-service` | 2 |
| **EF11** | File de validation agronomique filtrée par périmètre | M | `agronomist-review-service` | 3 |
| **EF12** | Décision experte horodatée (CONFIRMED, CORRECTED, REJECTED + gravité, surface, commentaire) | M | `agronomist-review-service` | 3 |
| **EF13** | Conservation et export des annotations corrigées pour futurs réentraînements | M | `dataset-service` | 3 |
| **EF14** | Création d'alertes phytosanitaires uniquement après confirmation humaine (priorité = gravité × surface × confiance) | M | `plant-health-alert-service` | 3 |
| **EF15** | Notifications applicatives idempotentes et historique lu/non lu | M | `notification-service` | 3 |

---

## 4. Besoins non fonctionnels (ENF01 – ENF09)

| ID | Catégorie | Critères vérifiables |
| :--- | :--- | :--- |
| **ENF01** | Sécurité & RBAC | JWT signé HS256/RS256, mots de passe hachés BCrypt, défense en profondeur (Gateway + chaque microservice), contrôle de propriété. |
| **ENF02** | Confidentialité | Aucun secret committé dans Git, MinIO privé, variables d'environnement / secrets Jenkins. |
| **ENF03** | Sécurité fichiers | Validation MIME magique, taille max, résolution minimale, netteté, exposition et scan antivirus avant traitement. |
| **ENF04** | Traçabilité & Audit | `correlationId`, journalisation des décisions expertes, traçabilité de `model_version`, aucun token/secret dans les logs. |
| **ENF05** | Résilience & Fiabilité | Resilience4j (Circuit Breaker, Timeout, Retry, Rate Limiter), RabbitMQ ACK manuel, retries bornés, DLQ, idempotence. |
| **ENF06** | Performance | Cible proposée p95 ≤ 1 s sur GET métier hors inférence (20 utilisateurs simulés sous JMeter) ; temps IA mesuré séparément. |
| **ENF07** | Maintenabilité | Architecture en couches, injection par constructeur (Spring IoC), Flyway, OpenAPI 3, couverture ≥ 80 % et duplication ≤ 3 % (SonarQube). |
| **ENF08** | Disponibilité | Health checks Actuator & Docker, pattern Database per Service, sauvegardes PostgreSQL et MinIO. |
| **ENF09** | Qualité IA | Suivi Macro-F1, rappel par classe, ECE/calibration, taux d'abstention et limites OOD explicites. |

---

## 5. Product Backlog global (US01 – US32)

| ID | User Story / Tâche technique | Priorité | Sprint | Statut |
| :--- | :--- | :---: | :---: | :---: |
| US01 | Analyse des besoins et règles de gestion | Haute | 1 | Terminé |
| US02 | Conception UML et architecture technique | Haute | 1 | Terminé |
| US03 | Initialisation Spring Boot, architecture en couches et Spring IoC | Haute | 1 | En cours |
| US04 | Service Discovery avec Netflix Eureka | Haute | 1 | En cours |
| US05 | API Gateway (routage centralisé + filtre JWT) | Haute | 1 | En cours |
| US06 | Authentification Spring Security, BCrypt, Refresh Tokens | Haute | 1 | En cours |
| US07 | Gestion des rôles JWT (`FARMER`, `AGRONOMIST`, `ADMIN`) | Haute | 1 | En cours |
| US08 | Documentation Swagger / OpenAPI 3 et bases Flyway | Haute | 1 | En cours |
| US09 | Dockerfiles, Docker Compose et Jenkinsfile initial | Haute | 1 | En cours |
| US10–US17 | Plant Image Service, MinIO, Worker IA, gRPC, RabbitMQ, Diagnosis Service, Résilience | Haute | 2 | Planifié |
| US18–US24 | Validation agronomique, Dataset, Alertes, Notifications, Flutter, Tests E2E | Haute | 3 | Planifié |
| US25–US32 | Tests complets, SonarQube/JaCoCo, CI/CD complet, Monitoring, JMeter, Soutenance | Haute | 4 | Planifié |
