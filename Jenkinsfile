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
                    sh "mvn -B -pl ${service} -am test"
                }
            }
        } finally {
            junit allowEmptyResults: true,
                testResults: "backend/${service}/target/surefire-reports/*.xml"
        }
    }
    stage('Image') {
        lock(resource: 'smartolive-heavy') {
            sh "docker compose build ${service}"
        }
    }
    stage('Deploy (local test)') {
        if (deployLocal) {
            lock(resource: 'smartolive-heavy') {
                sh "docker compose up -d --no-build ${service}"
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
            sh 'docker compose build disease-inference-worker'
        }
    }
    stage('Deploy (local test)') {
        if (deployLocal) {
            lock(resource: 'smartolive-heavy') {
                sh 'docker compose up -d --no-build disease-inference-worker'
            }
        } else {
            echo 'Local deployment disabled for AI inference worker'
        }
    }
}

def runFlutterTests() {
    stage('Build (tests)') {
        lock(resource: 'smartolive-heavy') {
            dir('mobile') {
                sh '''
                    if ! command -v flutter >/dev/null 2>&1; then
                        echo "ERROR: Flutter SDK is not installed on this Jenkins agent; mobile tests cannot run."
                        exit 1
                    fi
                    flutter pub get
                    flutter test
                '''
            }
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
        IMAGE_TAG = "${(env.BRANCH_NAME ?: env.GIT_BRANCH ?: 'manual').replaceAll('[^a-zA-Z0-9._-]', '-')}-${env.BUILD_NUMBER ?: '0'}"
        DOCKER_REGISTRY = "${env.DOCKER_REGISTRY ?: 'local'}"
    }

    parameters {
        booleanParam(name: 'DEPLOY_LOCAL', defaultValue: false, description: 'Deploy passing service branches to the local Docker test environment')
        booleanParam(name: 'RUN_FLUTTER', defaultValue: false, description: 'Run Flutter tests and build the Android APK')
        booleanParam(name: 'DEPLOY_STAGING', defaultValue: false, description: 'Deploy the full stack to staging after approval')
    }

    stages {
        stage('1. Checkout') {
            steps {
                checkout scm
                script {
                    publishGitHubCommitStatus('PENDING', 'Jenkins pipeline is running')
                }
            }
        }

        stage('2. Build, Image & Deploy par service') {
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
                    branches['mobile (Flutter)'] = {
                        stage('mobile (Flutter)') {
                            if (params.RUN_FLUTTER) {
                                runFlutterTests()
                            } else {
                                catchError(buildResult: 'SUCCESS', stageResult: 'NOT_BUILT', message: 'RUN_FLUTTER=false; Flutter tests skipped') {
                                    error('Flutter tests skipped because RUN_FLUTTER=false')
                                }
                            }
                        }
                    }
                    parallel branches
                }
            }
        }
        stage('3. SonarQube Analysis & Quality Gate') {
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

        stage('4. Validate Compose Configuration') {
            steps {
                sh 'docker compose config -q'
            }
        }

        stage('5. Container & Filesystem Security Scan (Trivy)') {
            steps {
                lock(resource: 'smartolive-heavy') {
                    sh '''
                        bash tests/security/run_security_audit.sh --ci
                        docker run --rm \\
                            -v smartolive-trivy-cache:/root/.cache/trivy \\
                            -v "$PWD:/src:ro" \\
                            aquasec/trivy:0.58.2 fs --exit-code 1 \\
                            --scanners vuln,secret,misconfig --severity CRITICAL,HIGH /src
                        for svc in discovery-service api-gateway auth-service plant-image-service disease-diagnosis-service agronomist-review-service plant-health-alert-service notification-service dataset-service disease-inference-worker; do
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

        stage('6. Publish Versioned Images to Registry') {
            when {
                expression { env.DOCKER_REGISTRY != 'local' }
            }
            steps {
                withCredentials([usernamePassword(
                    credentialsId: 'docker-registry-creds',
                    usernameVariable: 'REG_USER',
                    passwordVariable: 'REG_PASS'
                )]) {
                    sh '''
                        echo "$REG_PASS" | docker login "$DOCKER_REGISTRY" -u "$REG_USER" --password-stdin
                        for svc in discovery-service api-gateway auth-service plant-image-service disease-diagnosis-service agronomist-review-service plant-health-alert-service notification-service dataset-service disease-inference-worker; do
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

        stage('7. Release Approval & Android APK Build') {
            when {
                allOf {
                    branch 'main'
                    expression { params.RUN_FLUTTER }
                }
            }
            steps {
                input message: "Approuver la release ${IMAGE_TAG} après les contrôles qualité et sécurité ?", ok: 'Valider Release'
                dir('mobile') {
                    sh '''
                        if ! command -v flutter >/dev/null 2>&1; then
                            echo "ERROR: Flutter SDK is not installed; APK build cannot run."
                            exit 1
                        fi
                        flutter build apk --release
                    '''
                }
                archiveArtifacts artifacts: 'mobile/build/app/outputs/flutter-apk/app-release.apk', allowEmptyArchive: true
            }
        }

        stage('8. Deploy Staging & Smoke / E2E Tests (with Rollback)') {
            when {
                allOf {
                    branch 'main'
                    expression { params.DEPLOY_STAGING }
                }
            }
            steps {
                lock(resource: 'smartolive-heavy') {
                    sh '''
                        bash infrastructure/scripts/deploy-and-rollback.sh deploy "${IMAGE_TAG}"
                        if ! bash tests/e2e/run_e2e_smoke_and_security.sh http://localhost:8080; then
                            echo "Smoke & E2E tests FAILED -> initiating automatic rollback!"
                            bash infrastructure/scripts/deploy-and-rollback.sh rollback
                            exit 1
                        fi
                    '''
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
            publishGitHubCommitStatus('ERROR', 'Jenkins pipeline was aborted')
        }
        failure {
            publishGitHubCommitStatus('FAILURE', 'Jenkins pipeline failed')
            echo "Pipeline CI/CD OLV-2 en échec pour ${IMAGE_TAG}. Consultez les rapports JUnit, SonarQube ou Trivy."
        }
        always {
            archiveArtifacts artifacts: 'backend/**/target/site/jacoco/jacoco.xml', allowEmptyArchive: true
        }
    }
}
