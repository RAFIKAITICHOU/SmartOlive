def publishGitHubCommitStatus(String status, String message) {
    try {
        step([
            $class: 'GitHubCommitStatusSetter',
            reposSource: [$class: 'ManuallyEnteredRepositorySource', url: 'https://github.com/RAFIKAITICHOU/SmartOlive'],
            contextSource: [$class: 'ManuallyEnteredCommitContextSource', context: 'jenkins/SmartOlive-CI'],
            statusResultSource: [
                $class: 'ConditionalStatusResultSource',
                results: [[$class: 'AnyBuildResult', state: status, message: message]]
            ]
        ])
    } catch (err) {
        echo "GitHub commit status was not published: ${err.getMessage()}"
    }
}

def runJavaServiceBranch(String service, boolean deployLocal) {
    stage('Build (tests)') {
        try {
            lock(resource: 'smartolive-heavy') {
                dir('backend') {
                    sh "mvn -B -pl ${service} -am package"
                }
            }
        } finally {
            junit allowEmptyResults: true,
                testResults: "backend/${service}/target/surefire-reports/*.xml"
        }
    }
    stage('Image') {
        lock(resource: 'smartolive-heavy') {
                sh """
                    if docker image inspect 'app-${service}:latest' >/dev/null 2>&1; then
                        docker tag 'app-${service}:latest' 'app-${service}:previous'
                    fi
                    docker compose -p smartolive build '${service}'
                """
        }
    }
    stage('Deploy (local test)') {
        if (deployLocal) {
            try {
                lock(resource: 'smartolive-heavy') {
                    sh "docker compose -p smartolive up -d --no-build --no-deps '${service}'"
                }
                writeFile file: ".rollback/${env.BUILD_NUMBER}/${service}", text: 'deployed\n'
            } catch (deployError) {
                try {
                    lock(resource: 'smartolive-heavy') {
                        sh """
                            if docker image inspect 'app-${service}:previous' >/dev/null 2>&1; then
                                docker tag 'app-${service}:previous' 'app-${service}:latest'
                                docker compose -p smartolive up -d --no-build --no-deps '${service}'
                            else
                                echo 'No prior image available to roll back ${service}.'
                            fi
                        """
                    }
                } catch (rollbackError) {
                    echo "Rollback of ${service} also failed: ${rollbackError.getMessage()}"
                }
                throw deployError
            }
        } else {
            echo "Local deployment disabled for ${service}"
        }
    }
}

def runWorkerBranch(boolean deployLocal) {
    stage('Tests') {
        try {
            lock(resource: 'smartolive-heavy') {
                dir('ai-worker') {
                    sh '''
                        python3 -m venv .venv
                        . .venv/bin/activate
                        python -m pip install -r requirements.txt
                        bash scripts/generate_proto.sh
                        PYTHONPATH=. python -m pytest -v --junitxml=pytest-report.xml tests
                    '''
                }
            }
        } finally {
            junit allowEmptyResults: true, testResults: 'ai-worker/pytest-report.xml'
        }
    }
    stage('Image') {
        lock(resource: 'smartolive-heavy') {
            sh '''
                if docker image inspect app-disease-inference-worker:latest >/dev/null 2>&1; then
                    docker tag app-disease-inference-worker:latest app-disease-inference-worker:previous
                fi
                docker compose -p smartolive build disease-inference-worker
            '''
        }
    }
    stage('Deploy (local test)') {
        if (deployLocal) {
            try {
                lock(resource: 'smartolive-heavy') {
                    sh 'docker compose -p smartolive up -d --no-build --no-deps disease-inference-worker'
                }
                writeFile file: ".rollback/${env.BUILD_NUMBER}/disease-inference-worker", text: 'deployed\n'
            } catch (deployError) {
                try {
                    lock(resource: 'smartolive-heavy') {
                        sh '''
                            if docker image inspect app-disease-inference-worker:previous >/dev/null 2>&1; then
                                docker tag app-disease-inference-worker:previous app-disease-inference-worker:latest
                                docker compose -p smartolive up -d --no-build --no-deps disease-inference-worker
                            else
                                echo 'No prior AI worker image available to roll back.'
                            fi
                        '''
                    }
                } catch (rollbackError) {
                    echo "Rollback of AI worker also failed: ${rollbackError.getMessage()}"
                }
                throw deployError
            }
        } else {
            echo 'Local deployment disabled for AI inference worker'
        }
    }
}

pipeline {
    agent any

    options {
        timestamps()
        buildDiscarder(logRotator(numToKeepStr: '20'))
        disableConcurrentBuilds()
        timeout(time: 180, unit: 'MINUTES')
    }

    environment {
        MAVEN_OPTS = '-Xmx1536m'
        COMPOSE_PROJECT_NAME = 'smartolive'
        SMARTOLIVE_HOST_PROJECT_DIR = '/run/desktop/mnt/host/d/Emsi S9/JEE/projet/SmartOlive'
        IMAGE_TAG = "${(env.BRANCH_NAME ?: env.GIT_BRANCH ?: 'manual').replaceAll('[^a-zA-Z0-9._-]', '-')}-${env.BUILD_NUMBER ?: '0'}"
        DOCKER_REGISTRY = "${env.DOCKER_REGISTRY ?: 'local'}"
    }

    parameters {
        booleanParam(name: 'DEPLOY_LOCAL', defaultValue: false, description: 'Deploy passing services to the existing local smartolive Compose project')
        booleanParam(name: 'RUN_FLUTTER', defaultValue: false, description: 'Run Flutter tests and build the Android APK')
    }

    stages {
        stage('1. Checkout SCM') {
            steps {
                checkout scm
                script {
                    publishGitHubCommitStatus('PENDING', 'Jenkins pipeline is running')
                }
            }
        }

        stage('2. Preparation') {
            steps {
                sh '''
                    docker version
                    docker compose -p "$COMPOSE_PROJECT_NAME" -f docker-compose.yml config -q
                    mkdir -p ".rollback/$BUILD_NUMBER"
                    echo "Using existing Compose project: $COMPOSE_PROJECT_NAME"
                '''
            }
        }

        stage('3. Gitleaks (secrets)') {
            steps {
                lock(resource: 'smartolive-heavy') {
                    sh '''
                        docker run --rm \\
                            --mount source=olive-jenkins-home,target=/var/jenkins_home,readonly \\
                            zricethezav/gitleaks:latest detect \\
                            --source="$WORKSPACE" --redact --exit-code 1
                    '''
                }
            }
        }

        stage('4. Start Infrastructure') {
            steps {
                lock(resource: 'smartolive-heavy') {
                    sh '''
                        docker compose -p "$COMPOSE_PROJECT_NAME" -f docker-compose.yml up -d --no-recreate --no-deps postgres rabbitmq minio
                        for attempt in $(seq 1 30); do
                            if docker compose -p "$COMPOSE_PROJECT_NAME" exec -T postgres sh -c 'pg_isready -U "$POSTGRES_USER"' && \
                               docker compose -p "$COMPOSE_PROJECT_NAME" exec -T rabbitmq rabbitmq-diagnostics -q ping && \
                               curl -fsS --max-time 3 http://host.docker.internal:9000/minio/health/live >/dev/null; then
                                echo "PostgreSQL, RabbitMQ, and MinIO are ready."
                                exit 0
                            fi
                            if [ "$attempt" -eq 30 ]; then
                                echo "Infrastructure did not become ready within 60 seconds."
                                exit 1
                            fi
                            sleep 2
                        done
                    '''
                }
            }
        }

        stage('5. Build, Image & Deploy par service') {
            steps {
                script {
                    def branches = [:]
                    def services = [
                        'discovery-service', 'api-gateway', 'auth-service',
                        'plant-image-service', 'disease-diagnosis-service',
                        'agronomist-review-service', 'plant-health-alert-service',
                        'notification-service', 'dataset-service'
                    ]
                    services.each { serviceName ->
                        def svc = serviceName
                        branches[svc] = {
                            stage(svc) {
                                runJavaServiceBranch(svc, params.DEPLOY_LOCAL)
                            }
                        }
                    }
                    branches['disease-inference-worker'] = {
                        stage('disease-inference-worker') {
                            runWorkerBranch(params.DEPLOY_LOCAL)
                        }
                    }
                    branches.failFast = false
                    parallel branches
                }
            }
        }
        stage('6. SonarQube (Quality Gate)') {
            steps {
                lock(resource: 'smartolive-heavy') {
                    dir('backend') {
                        withSonarQubeEnv('SonarQube') {
                            sh '''
                                mvn -B org.sonarsource.scanner.maven:sonar-maven-plugin:sonar \
                                    -Dsonar.projectKey=olive-disease-platform \
                                    -Dsonar.projectVersion=${IMAGE_TAG}
                            '''
                        }
                    }
                }
                timeout(time: 10, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }

        stage('7. Flutter Tests (RUN_FLUTTER only)') {
            when {
                expression { params.RUN_FLUTTER }
            }
            steps {
                lock(resource: 'smartolive-heavy') {
                    dir('mobile') {
                        sh '''
                            if ! command -v flutter >/dev/null 2>&1; then
                                echo "ERROR: RUN_FLUTTER=true, but Flutter SDK is not installed on this Jenkins agent."
                                exit 1
                            fi
                            flutter pub get
                            flutter test
                        '''
                    }
                }
            }
        }

        stage('8. Build Frontend') {
            when {
                expression { params.RUN_FLUTTER }
            }
            steps {
                lock(resource: 'smartolive-heavy') {
                    dir('mobile') {
                        sh '''
                            if ! command -v flutter >/dev/null 2>&1; then
                                echo "ERROR: RUN_FLUTTER=true, but Flutter SDK is not installed on this Jenkins agent."
                                exit 1
                            fi
                            flutter pub get
                            flutter build web --release
                        '''
                    }
                }
            }
        }

        stage('9. Image Frontend') {
            when {
                expression { params.RUN_FLUTTER }
            }
            steps {
                lock(resource: 'smartolive-heavy') {
                    sh '''
                        if docker image inspect app-web-frontend:latest >/dev/null 2>&1; then
                            docker tag app-web-frontend:latest app-web-frontend:previous
                        fi
                        docker compose -p "$COMPOSE_PROJECT_NAME" build web-frontend
                    '''
                }
            }
        }

        stage('10. Deploy Frontend') {
            when {
                allOf {
                    expression { params.RUN_FLUTTER }
                    expression { params.DEPLOY_LOCAL }
                }
            }
            steps {
                script {
                    try {
                        lock(resource: 'smartolive-heavy') {
                            sh 'docker compose -p "$COMPOSE_PROJECT_NAME" up -d --no-build --no-deps web-frontend'
                        }
                        writeFile file: ".rollback/${env.BUILD_NUMBER}/web-frontend", text: 'deployed\n'
                    } catch (deployError) {
                        try {
                            lock(resource: 'smartolive-heavy') {
                                sh '''
                                    if docker image inspect app-web-frontend:previous >/dev/null 2>&1; then
                                        docker tag app-web-frontend:previous app-web-frontend:latest
                                        docker compose -p "$COMPOSE_PROJECT_NAME" up -d --no-build --no-deps web-frontend
                                    else
                                        echo 'No prior web frontend image available to roll back.'
                                    fi
                                '''
                            }
                        } catch (rollbackError) {
                            echo "Rollback of web frontend also failed: ${rollbackError.getMessage()}"
                        }
                        throw deployError
                    }
                }
            }
        }

        stage('11. Trivy Security Scan') {
            steps {
                lock(resource: 'smartolive-heavy') {
                    sh '''
                        bash tests/security/run_security_audit.sh --ci
                        docker run --rm \\
                            --mount source=olive-jenkins-home,target=/var/jenkins_home,readonly \\
                            -v smartolive-trivy-cache:/root/.cache/trivy \\
                            aquasec/trivy:0.58.2 fs --exit-code 1 \\
                            --scanners vuln,secret,misconfig --severity CRITICAL,HIGH "$WORKSPACE"
                        services="discovery-service api-gateway auth-service plant-image-service disease-diagnosis-service agronomist-review-service plant-health-alert-service notification-service dataset-service disease-inference-worker"
                        if [ "$RUN_FLUTTER" = "true" ]; then services="$services web-frontend"; fi
                        for svc in $services; do
                            docker run --rm \\
                                -v smartolive-trivy-cache:/root/.cache/trivy \\
                                -v /var/run/docker.sock:/var/run/docker.sock \\
                                aquasec/trivy:0.58.2 image --exit-code 1 \\
                                --severity CRITICAL,HIGH "app-${svc}:latest"
                        done
                    '''
                }
            }
        }

        stage('12. Publish Versioned Images to Registry') {
            when {
                expression { env.DOCKER_REGISTRY != 'local' }
            }
            steps {
                lock(resource: 'smartolive-heavy') {
                    withCredentials([usernamePassword(
                        credentialsId: 'docker-registry-creds',
                        usernameVariable: 'REG_USER',
                        passwordVariable: 'REG_PASS'
                    )]) {
                        sh '''
                            echo "$REG_PASS" | docker login "$DOCKER_REGISTRY" -u "$REG_USER" --password-stdin
                            services="discovery-service api-gateway auth-service plant-image-service disease-diagnosis-service agronomist-review-service plant-health-alert-service notification-service dataset-service disease-inference-worker"
                            if [ "$RUN_FLUTTER" = "true" ]; then services="$services web-frontend"; fi
                            for svc in $services; do
                                image_id="app-${svc}:latest"
                                if ! docker image inspect "$image_id" >/dev/null 2>&1; then
                                    echo "No image found for Compose service: $svc"
                                    exit 1
                                fi
                                docker tag "$image_id" "${DOCKER_REGISTRY}/olive-${svc}:${IMAGE_TAG}"
                                docker push "${DOCKER_REGISTRY}/olive-${svc}:${IMAGE_TAG}"
                            done
                        '''
                    }
                }
            }
        }

        stage('13. Release Approval') {
            when {
                branch 'main'
            }
            steps {
                input message: "Approuver la release ${IMAGE_TAG} après les contrôles qualité et sécurité ?", ok: 'Valider Release'
            }
        }

        stage('14. Build Android APK (RUN_FLUTTER only)') {
            when {
                allOf {
                    branch 'main'
                    expression { params.RUN_FLUTTER }
                }
            }
            steps {
                lock(resource: 'smartolive-heavy') {
                dir('mobile') {
                    sh '''
                        if ! command -v flutter >/dev/null 2>&1; then
                            echo "ERROR: RUN_FLUTTER=true, but Flutter SDK is not installed on this Jenkins agent."
                            exit 1
                        fi
                        flutter build apk --release
                    '''
                }
                }
                archiveArtifacts artifacts: 'mobile/build/app/outputs/flutter-apk/app-release.apk', allowEmptyArchive: true
            }
        }

        stage('15. Final Verification (health checks)') {
            steps {
                lock(resource: 'smartolive-heavy') {
                    script {
                        def verificationStatus = sh(
                            returnStatus: true,
                            script: '''
                                failed=0
                                urls="http://host.docker.internal:8761/actuator/health
http://host.docker.internal:18080/actuator/health
http://host.docker.internal:18081/actuator/health
http://host.docker.internal:8082/actuator/health
http://host.docker.internal:8083/actuator/health
http://host.docker.internal:8084/actuator/health
http://host.docker.internal:8085/actuator/health
http://host.docker.internal:8086/actuator/health
http://host.docker.internal:8087/actuator/health
http://host.docker.internal:8000/health
http://host.docker.internal:9000/minio/health/live"
                                if [ "$RUN_FLUTTER" = "true" ] && [ "$DEPLOY_LOCAL" = "true" ]; then
                                    urls="$urls
http://host.docker.internal:8090/"
                                fi
                                check_health() {
                                    url="$1"
                                    attempt=1
                                    while [ "$attempt" -le 12 ]; do
                                        if curl -fsS --max-time 8 "$url" >/dev/null; then
                                            echo "HEALTHY $url"
                                            return 0
                                        fi
                                        sleep 5
                                        attempt=$((attempt + 1))
                                    done
                                    echo "UNHEALTHY $url after 12 attempts"
                                    return 1
                                }
                                pids=""
                                for url in $urls; do
                                    check_health "$url" &
                                    pids="$pids $!"
                                done
                                for pid in $pids; do
                                    if ! wait "$pid"; then failed=1; fi
                                done
                                if [ "$failed" -eq 0 ]; then
                                    if docker compose -p "$COMPOSE_PROJECT_NAME" exec -T postgres sh -c 'pg_isready -U "$POSTGRES_USER"' && \\
                                       docker compose -p "$COMPOSE_PROJECT_NAME" exec -T rabbitmq rabbitmq-diagnostics -q ping && \\
                                       bash tests/e2e/run_e2e_smoke_and_security.sh http://host.docker.internal:18080; then
                                        echo "Infrastructure and E2E checks passed."
                                    else
                                        echo "Infrastructure or E2E verification failed."
                                        failed=1
                                    fi
                                else
                                    echo "Skipping E2E checks because a health endpoint already failed."
                                fi
                                exit "$failed"
                            '''
                        )
                        if (verificationStatus != 0) {
                            error('Final health verification failed; local image rollback will run in post actions when enabled.')
                        }
                    }
                }
            }
        }
    }

    post {
        success {
            publishGitHubCommitStatus('SUCCESS', 'Jenkins pipeline passed')
            echo "Pipeline CI/CD OLV-2 réussi pour ${IMAGE_TAG}."
        }
        aborted {
            script {
                if (params.DEPLOY_LOCAL) {
                    lock(resource: 'smartolive-heavy') {
                        sh '''
                            marker_dir=".rollback/$BUILD_NUMBER"
                            if [ -d "$marker_dir" ] && find "$marker_dir" -type f -print -quit | grep -q .; then
                                bash infrastructure/scripts/deploy-and-rollback.sh rollback "$marker_dir" || \
                                    echo "Rollback after abort was unsuccessful; inspect the rollback log above."
                            fi
                        '''
                    }
                }
            }
            publishGitHubCommitStatus('ERROR', 'Jenkins pipeline was aborted')
        }
        failure {
            script {
                if (params.DEPLOY_LOCAL) {
                    lock(resource: 'smartolive-heavy') {
                        sh '''
                            marker_dir=".rollback/$BUILD_NUMBER"
                            if [ -d "$marker_dir" ] && find "$marker_dir" -type f -print -quit | grep -q .; then
                                bash infrastructure/scripts/deploy-and-rollback.sh rollback "$marker_dir" || \
                                    echo "Rollback after pipeline failure was unsuccessful; inspect the rollback log above."
                            fi
                        '''
                    }
                }
            }
            publishGitHubCommitStatus('FAILURE', 'Jenkins pipeline failed')
            echo "Pipeline CI/CD OLV-2 en échec pour ${IMAGE_TAG}. Consultez les rapports JUnit, SonarQube ou Trivy."
        }
        always {
            archiveArtifacts artifacts: 'backend/**/target/site/jacoco/jacoco.xml', allowEmptyArchive: true
        }
    }
}
