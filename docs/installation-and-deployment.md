# Guide d'Installation, Déploiement, Observabilité et Rollback (OLV-2)

## 1. Prérequis
- **Java 21** & **Apache Maven 3.9+**
- **Docker 24+** & **Docker Compose v2+**
- **Python 3.11+** (pour les tests locaux du worker IA)
- **Flutter SDK 3.24+** & **Android SDK** (pour l'application mobile / APK)

## 2. Configuration des variables d'environnement

```bash
cp .env.example .env
# Éditez .env pour définir vos secrets (JWT_SECRET, POSTGRES_PASSWORD, MINIO_*, RABBITMQ_*)
```

> **Sécurité (`ENF02`) :** Le fichier `.env` est ignoré par Git et ne doit jamais être committé.

## 3. Compilation et tests complets

```bash
# Backend Java (9 microservices + génération Protobuf + rapports JaCoCo)
cd backend && mvn clean package && cd ..

# Worker IA Python (génération stubs gRPC + Pytest)
bash ai-worker/scripts/generate_proto.sh
PYTHONPATH=ai-worker pytest -v ai-worker/tests

# Application Mobile Flutter
cd mobile && flutter pub get && flutter test && cd ..
```

## 4. Démarrage de la plateforme Docker

### 4.1. Stack applicative (13 conteneurs)
```bash
docker compose up -d --build
docker compose ps
```

### 4.2. Stack complète avec Observabilité & SonarQube (16 conteneurs)
```bash
docker compose -f docker-compose.yml -f docker-compose.observability.yml up -d
```

| Interface | URL | Identifiants par défaut (dev) |
| :--- | :--- | :--- |
| API Gateway & Swagger agrégé | `http://localhost:8080/swagger-ui.html` | Bearer JWT (`/api/auth/login`) |
| Eureka Service Discovery | `http://localhost:8761` | — |
| MinIO Console | `http://localhost:9001` | `olive_minio` / `olive_minio_secret_change_me` |
| RabbitMQ Management UI | `http://localhost:15672` | `olive_mq` / `olive_mq_secret_change_me` |
| AI Worker Health & Metrics | `http://localhost:8000/health` · `/metrics` | — |
| Prometheus | `http://localhost:9090` | — |
| Grafana (Dashboard OLV-2) | `http://localhost:3000` | `admin` / `OliveGrafana2026!` |
| SonarQube | `http://localhost:9002` | `admin` / `admin` (à changer au 1er login) |

## 5. Activation des poids Deep Learning entraînés
Déposez vos poids entraînés (ex. `yolo11n_olive.pt`) dans `ai-worker/weights/`. Ce répertoire est monté en lecture seule sur `/app/weights` dans le conteneur `olive-ai-worker`, qui bascule automatiquement du mode déterministe de développement au moteur Ultralytics YOLO11.

## 6. Pipeline Jenkins et rollback local

Le pipeline Jenkins utilise le projet Compose local `smartolive`. `DEPLOY_LOCAL` est désactivé par défaut ; activez-le pour déployer localement les services qui ont réussi leurs tests.

Comme Jenkins utilise le socket Docker de l'hôte, `SMARTOLIVE_HOST_PROJECT_DIR` dans le Jenkinsfile doit pointer vers le chemin du dépôt visible par le daemon Docker Desktop. Mettez à jour cette valeur si le dépôt change de chemin.

Ajoutez `JWT_SECRET` dans Jenkins comme identifiant **Secret text** `smartolive-jwt-secret`. Le Jenkinsfile ne contient que cet identifiant, jamais la valeur. Pour un lancement local, copiez `.env.example` vers `.env` et remplacez le placeholder ; `.env` reste ignoré par Git.

Après un échec de vérification, Jenkins restaure les images précédentes des seuls services déployés par ce build. PostgreSQL, RabbitMQ et MinIO ne sont pas arrêtés.

Le script de rollback est appelé par Jenkins avec le dossier de marqueurs du build ; il ne constitue plus une commande de déploiement manuel.

## 7. Génération de l'APK Android Release

```bash
cd mobile
flutter build apk --release
# APK produit : mobile/build/app/outputs/flutter-apk/app-release.apk
```
