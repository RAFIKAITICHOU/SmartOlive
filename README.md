<h1>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="./assets/logo-dark.svg">
    <img src="./assets/logo.svg" alt="SmartOlive" width="360">
  </picture>
</h1>

*Olive disease diagnosis from a photo, checked by an agronomist.*

## Table of Contents

- **The project**
  - [Overview](#overview)
  - [Built With](#built-with)
  - [Why SmartOlive?](#why-smartolive)
  - [Features](#features)
- **Design**
  - [Software Architecture](#software-architecture)
  - [How a Photo Is Processed](#how-a-photo-is-processed)
  - [The Detection Model](#the-detection-model)
  - [Project Structure](#project-structure)
- **Run it**
  - [Getting Started](#getting-started)
  - [Usage](#usage)
  - [Mobile Application](#mobile-application)
  - [Swagger API Documentation](#swagger-api-documentation)
  - [Docker Configuration](#docker-configuration)
- **Quality and operations**
  - [Tests](#tests)
  - [CI/CD Pipeline](#cicd-pipeline)
  - [Monitoring](#monitoring)
  - [Known Limits](#known-limits)
- **Demo and team**
  - [Demo Video](#demo-video)
  - [Contributing](#contributing)
  - [Contributors](#contributors)
  - [Contact](#contact)
  - [Acknowledgments](#acknowledgments)
  - [License](#license)

## Overview

SmartOlive is a mobile and microservice platform for olive growers. The farmer photographs a leaf, a fruit or a tree. A YOLO11n detector looks for seven diseases and pests, and an agronomist confirms, corrects or rejects the result. No treatment alert is created without that human decision.

## Built With

![Java](https://img.shields.io/badge/Java_21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_4.2-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Flutter](https://img.shields.io/badge/Flutter-02569B?style=for-the-badge&logo=flutter&logoColor=white)
![Python](https://img.shields.io/badge/Python_3.12-3776AB?style=for-the-badge&logo=python&logoColor=white)
![PyTorch](https://img.shields.io/badge/PyTorch-EE4C2C?style=for-the-badge&logo=pytorch&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL_16-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)
![RabbitMQ](https://img.shields.io/badge/RabbitMQ-FF6600?style=for-the-badge&logo=rabbitmq&logoColor=white)
![MinIO](https://img.shields.io/badge/MinIO-C72E49?style=for-the-badge&logo=minio&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)
![Jenkins](https://img.shields.io/badge/Jenkins-D24939?style=for-the-badge&logo=jenkins&logoColor=white)
![Prometheus](https://img.shields.io/badge/Prometheus-E6522C?style=for-the-badge&logo=prometheus&logoColor=white)
![Grafana](https://img.shields.io/badge/Grafana-F46800?style=for-the-badge&logo=grafana&logoColor=white)

### Backend
- Java 21, Spring Boot 4.2.1, Spring Cloud 2026.0.1 (Gateway, Eureka)
- Spring Security with JWT, Resilience4j 2.2
- PostgreSQL 16 with Flyway, RabbitMQ 3.13, MinIO
- gRPC 1.68 and Protocol Buffers, Maven 3.9+

### AI Worker
- Python 3.12, PyTorch (CPU), Ultralytics YOLO11
- gRPC server, FastAPI for health and metrics

### Mobile Application
- Flutter 3.24+, Dart 3.5+
- Riverpod, Dio, Flutter Secure Storage, Image Picker

### DevOps
- Docker Compose, Jenkins, SonarQube, Trivy
- Prometheus and Grafana, Postman, Apache JMeter

## Why SmartOlive?

Most tools for olive diseases stop at the prediction of a model. SmartOlive adds what comes before and after it.

### Image Control
Blurry, dark, too small or suspicious files are refused before they reach the model, and the farmer sees the reason.

### Honest Answers
When its confidence is below 0.45, the model does not answer and the case goes to an expert.

### Human Validation
An agronomist confirms, corrects or rejects each diagnosis. Only a validated case can create an alert.

### Reusable Corrections
Each correction is stored with the old label, the new label and the model version, ready for a later training.

## Features

**Farmer**
- create plots and send photos from the camera or the gallery
- see at once why a photo is refused (too blurry, too dark, too small)
- follow diagnoses, alerts and notifications

**Agronomist**
- review the diagnoses, with uncertain cases first
- confirm, correct or reject, with severity, affected area and comment
- export the corrected samples through the API

**Administrator**
- create agronomist accounts, enable or disable users

**Platform**
- removes the GPS position and other metadata from photos
- abstains when the confidence is below 0.45
- keeps the model version with every diagnosis
- survives a stopped worker (deadline, retries, circuit breaker)

## Software Architecture

![SmartOlive architecture](./assets/architecture.png)

The Flutter application only talks to the API Gateway. Behind it, each service has its own PostgreSQL database. Services exchange events through RabbitMQ, and the diagnosis service calls the Python worker with gRPC. Photos are kept in a private MinIO bucket.

| Component | Port | Gateway route | Role |
|---|---|---|---|
| `api-gateway` | 8080 | entry point | JWT check, rate limit, size limit |
| `discovery-service` | 8761 | | Eureka registry |
| `auth-service` | 8081 | `/api/auth/**` | accounts, roles, tokens |
| `plant-image-service` | 8082 | `/api/plant-images/**`, `/api/parcels/**` | plots, image control, storage |
| `disease-diagnosis-service` | 8083 | `/api/disease-diagnoses/**` | diagnosis requests and history |
| `agronomist-review-service` | 8084 | `/api/agronomist-reviews/**` | validation queue and decisions |
| `plant-health-alert-service` | 8085 | `/api/alerts/**` | alerts after validation |
| `notification-service` | 8086 | `/api/notifications/**` | messages to users |
| `dataset-service` | 8087 | `/api/dataset/**` | corrected samples, CSV export |
| `disease-inference-worker` | 50051, 8000 | internal | YOLO11n inference (gRPC), health and metrics (HTTP) |

## How a Photo Is Processed

![Path of one photo](./assets/workflow.png)

Dashed arrows show a refused photo or a rejected diagnosis. A diagnosis goes through these states: `PENDING`, `PROCESSING`, then `COMPLETED`, `ABSTAINED` or `FAILED`, and finally `CONFIRMED` once an agronomist has validated or corrected it.

### Sequence: from the photo to the provisional result

```mermaid
sequenceDiagram
    autonumber
    actor F as Farmer app
    participant G as API Gateway
    participant I as plant-image-service
    participant D as disease-diagnosis-service
    participant W as Python worker
    F->>G: upload photo
    G->>I: forward
    I->>I: check quality and store
    I--)D: image.uploaded (RabbitMQ)
    F->>G: request diagnosis
    G->>D: forward
    D-->>F: 202 Accepted
    D--)D: diagnosis.requested (RabbitMQ)
    D->>W: AnalyzeImage (gRPC)
    W-->>D: detections
    D->>D: abstain if confidence below 0.45
```

### Sequence: from the review to the notification

The gateway is not drawn.

```mermaid
sequenceDiagram
    autonumber
    participant D as disease-diagnosis-service
    participant R as agronomist-review-service
    actor A as Agronomist
    participant L as plant-health-alert-service
    participant N as notification-service
    participant S as dataset-service
    D--)R: diagnosis.completed
    D--)N: diagnosis.completed
    A->>R: open the queue
    A->>R: save the decision
    alt confirmed or corrected
        R--)D: review.confirmed
        R--)L: review.confirmed
        L--)N: alert.created
        opt corrected
            R--)S: review.corrected
        end
    else rejected
        R--)N: review.rejected
    end
```

## The Detection Model

| | |
|---|---|
| Model | YOLO11n, 960 px, 2.6 M parameters |
| Classes | peacock spot, *Aculus* mites, anthracnose, black scale, psyllid, olive knot (`tuberculosis`), olive fly |
| mAP@0.5 | 0.518 on 234 test images with hand-drawn boxes |
| Macro-F1 | 0.518 |

Olive fly and psyllid are the weak classes. The test photos come from the web, not from an orchard. See [`ai-worker/weights/MODEL_CARD.md`](./ai-worker/weights/MODEL_CARD.md) for the results per class. Training and evaluation code: [OLV-Smart](https://github.com/LayhiRayan/OLV-Smart).

## Project Structure

```text
SmartOlive/
├── backend/                  # nine Spring Boot modules (Maven)
├── ai-worker/                # Python worker, model weights and model card
├── mobile/                   # Flutter application
├── proto/                    # gRPC contract shared by Java and Python
├── infrastructure/           # database script, monitoring, Jenkins, deployment
├── tests/                    # Postman, JMeter, end-to-end and security scripts
├── docs/                     # detailed documentation (in French)
├── docker-compose.yml
├── docker-compose.observability.yml
└── Jenkinsfile
```

The business services of the backend share the same layers:

| Package | Content |
|---|---|
| `controller` | REST endpoints, validated and documented with OpenAPI |
| `service` | business rules, event consumers and publishers |
| `repository`, `entity` | access to the database with Spring Data JPA |
| `dto`, `mapper` | exchanged objects and their conversion |
| `security` | JWT filter and access rules |
| `config`, `exception` | RabbitMQ, OpenAPI, common error format |

## Getting Started

### Prerequisites

- Docker 24+ with Docker Compose v2
- a few GB of free disk space (the worker image contains PyTorch)
- for development only: JDK 21, Maven 3.9+, Python 3.12, Flutter 3.24+

### Installation

1. **Clone the repository**

   ```bash
   git clone https://github.com/RAFIKAITICHOU/SmartOlive.git
   cd SmartOlive
   ```

2. **Create the environment file**

   ```bash
   cp .env.example .env
   ```

   The values in `.env.example` are for local development. Change `JWT_SECRET`, the administrator password and all other passwords before any other use.

3. **Build and start the platform**

   ```bash
   docker compose up --build -d
   docker compose ps
   ```

4. **Check that the trained model is loaded**

   ```bash
   curl http://localhost:8000/health
   ```

   The answer must contain `"backendMode": "yolo11"`. The value `"mock"` means that the weights were not found and that the answers have no diagnostic value.

## Usage

1. The administrator creates an agronomist account in the application.
2. The farmer signs up, creates a plot and sends a photo.
3. The result appears in the diagnosis list, marked as provisional.
4. The agronomist opens the queue and records a decision.
5. The farmer receives the alert, or the information that the diagnosis was rejected.

The same steps can be done with the API:

```bash
# log in with the account created from .env
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"<APP_ADMIN_EMAIL>","password":"<APP_ADMIN_PASSWORD>"}'

# send a photo, then ask for a diagnosis
curl -X POST http://localhost:8080/api/plant-images \
  -H "Authorization: Bearer <accessToken>" \
  -F parcelId=<parcelId> -F organType=LEAF -F file=@leaf.jpg

curl -X POST http://localhost:8080/api/disease-diagnoses \
  -H "Authorization: Bearer <accessToken>" \
  -H "Content-Type: application/json" \
  -d '{"imageId":"<imageId>"}'
```

`organType` is `LEAF`, `FRUIT` or `TREE`. A plot is created with `POST /api/parcels`.

## Mobile Application

```bash
cd mobile
flutter pub get
flutter run
```

On the Android emulator the application reaches the gateway at `http://10.0.2.2:8080`. On a real phone, give the address of your computer:

```bash
flutter run --dart-define=API_BASE_URL=http://<computer-ip>:8080
```

To build the Android package: `flutter build apk --release`.

## Swagger API Documentation

Swagger UI for all the services is available through the gateway: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)

A Postman collection is provided in `tests/postman/`.

## Docker Configuration

`docker-compose.yml` starts 13 containers on a private network: PostgreSQL, MinIO, RabbitMQ, the Python worker and the nine Spring Boot applications. `docker-compose.observability.yml` adds Prometheus, Grafana and SonarQube.

```bash
docker compose ps                                  # state of the containers
docker compose logs -f disease-inference-worker    # logs of one service
docker compose down                                # stop everything
```

The main settings are in `.env`:

| Variable | Role |
|---|---|
| `POSTGRES_PASSWORD`, `MINIO_SECRET_KEY`, `RABBITMQ_PASSWORD` | passwords of the infrastructure |
| `JWT_SECRET` | key that signs the tokens |
| `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD` | first administrator account |
| `DIAGNOSIS_ABSTENTION_THRESHOLD` | confidence below which the model abstains (0.45) |
| `GATEWAY_RATE_LIMIT_MAX_REQUESTS` | requests allowed per minute and per address (120) |

## Tests

```bash
# Java services
cd backend && mvn clean verify && cd ..

# Python worker
pip install -r ai-worker/requirements.txt
bash ai-worker/scripts/generate_proto.sh
PYTHONPATH=ai-worker pytest -v ai-worker/tests

# Flutter application
cd mobile && flutter test && cd ..

# complete scenario, with the platform running
bash tests/e2e/run_e2e_smoke_and_security.sh http://localhost:8080
```

### Load test (Apache JMeter)

The plan `tests/performance/olive-platform-load-test.jmx` simulates 5 users, with a ramp-up of 10 s and 3 loops over four requests: log in, list diagnoses, list alerts and list notifications.

![JMeter test plan and thread group](./assets/jmeter-config.png)

![JMeter View Results Tree](./assets/jmeter-results.png)

## CI/CD Pipeline

![A successful run of the Jenkins pipeline](./assets/jenkins-pipeline.jpg)

*A successful run. This capture comes from an earlier version of the `Jenkinsfile`, where build, image and deployment were grouped in one stage.*

The current `Jenkinsfile` runs these stages:

| Stage | What it does |
|---|---|
| 1. Checkout | gets the code and reports a pending status to GitHub |
| 2. Preparation | checks Docker and validates the Compose file |
| 3. Gitleaks | stops the run if a secret is found in the repository |
| 4. Start Infrastructure | starts PostgreSQL, RabbitMQ and MinIO and waits for them |
| 5. Build and test | nine Java services and the Python worker, in parallel |
| 6. Build images | one Docker image per service, in parallel |
| 7. Trivy | scans sources and images, fails on critical vulnerabilities that have a fix |
| 8. SonarQube | analysis and quality gate |
| 9. Deploy | only when `DEPLOY_LOCAL` is selected, with rollback on failure |
| 10. Final verification | health endpoints, database, broker and end-to-end script |

## Monitoring

```bash
docker compose -f docker-compose.yml -f docker-compose.observability.yml up -d
```

Grafana is then on port 3000, Prometheus on port 9090 and SonarQube on port 9002.

## Known Limits

- The boxes are returned by the API but not drawn in the application.
- The model has no "healthy" class: a healthy leaf gives `ABSTAINED`.
- The platform has not been tested by growers. It supports a decision and does not replace an agronomist.

## Demo Video

https://github.com/user-attachments/assets/f9384dd8-be37-46c9-9f14-76731fcf9cb5

## Contributing

1. Fork the repository
2. Create a branch from `develop`
3. Commit your changes and run the tests
4. Open a pull request towards `develop`

## Contributors

- Rafik Ait Ichou ([RAFIKAITICHOU](https://github.com/RAFIKAITICHOU))
- Hatim Koubri ([hatim-koubri](https://github.com/hatim-koubri))
- Rayan Layhi ([LayhiRayan](https://github.com/LayhiRayan))

## Contact

For any question,  feedback or support:

- [rayanlayhi1332@gmail.com](mailto:rayanlayhi1332@gmail.com)

## Acknowledgments

- Prof. Mohamed Lachgar, for supervising the project
- Moroccan School of Engineering Science (EMSI), Marrakech
- the authors of the public olive image collections used to train the detector

## License

This project is licensed under the MIT License. See the [LICENSE](./LICENSE) file.

The inference worker depends on [Ultralytics](https://github.com/ultralytics/ultralytics), which has its own license (AGPL-3.0).
