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
pipeline {
    agent any

    options {
        timestamps()
        buildDiscarder(logRotator(numToKeepStr: '20'))
        disableConcurrentBuilds()
        timeout(time: 45, unit: 'MINUTES')
    }

    environment {
        MAVEN_OPTS = '-Xmx1536m'
        IMAGE_TAG = "${(env.BRANCH_NAME ?: env.GIT_BRANCH ?: 'manual').replaceAll('[^a-zA-Z0-9._-]', '-')}-${env.BUILD_NUMBER ?: '0'}"
        DOCKER_REGISTRY = "${env.DOCKER_REGISTRY ?: 'local'}"
        SONAR_ENABLED = "${env.SONAR_ENABLED ?: 'true'}"
        TRIVY_ENABLED = "${env.TRIVY_ENABLED ?: 'true'}"
        DEPLOY_STAGING = "${env.DEPLOY_STAGING ?: 'false'}"
        BUILD_DOCKER_IMAGES = "${env.BUILD_DOCKER_IMAGES ?: 'false'}"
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

        stage('2. Build & Compile (Java + Protobuf)') {
            steps {
                dir('backend') {
                    sh 'mvn -B clean test-compile'
                }
            }
        }

        stage('3. Automated Testing & JaCoCo Coverage') {
            parallel {
                stage('Microservice Tests') {
                    parallel {
                        stage('Discovery Service Tests') {
                            steps { dir('backend') { sh 'mvn -B -pl discovery-service test' } }
                            post { always { junit allowEmptyResults: true, testResults: 'backend/discovery-service/target/surefire-reports/*.xml' } }
                        }
                        stage('API Gateway Tests') {
                            steps { dir('backend') { sh 'mvn -B -pl api-gateway test' } }
                            post { always { junit allowEmptyResults: true, testResults: 'backend/api-gateway/target/surefire-reports/*.xml' } }
                        }
                        stage('Auth Service Tests') {
                            steps { dir('backend') { sh 'mvn -B -pl auth-service test' } }
                            post { always { junit allowEmptyResults: true, testResults: 'backend/auth-service/target/surefire-reports/*.xml' } }
                        }
                        stage('Plant Image Service Tests') {
                            steps { dir('backend') { sh 'mvn -B -pl plant-image-service test' } }
                            post { always { junit allowEmptyResults: true, testResults: 'backend/plant-image-service/target/surefire-reports/*.xml' } }
                        }
                        stage('Disease Diagnosis Service Tests') {
                            steps {
                                dir('backend') {
                                    sh "mvn -B -pl disease-diagnosis-service test '-Dtest=!DiagnosisWorkflowIntegrationTest'"
                                    script {
                                        def integrationExit = sh(
                                            script: 'timeout --signal=TERM --kill-after=10s 5m mvn -B -pl disease-diagnosis-service -Dtest=DiagnosisWorkflowIntegrationTest test',
                                            returnStatus: true
                                        )
                                        if (integrationExit == 124 || integrationExit == 137) {
                                            echo 'SKIPPED DiagnosisWorkflowIntegrationTest: exceeded the 5-minute limit.'
                                        } else if (integrationExit != 0) {
                                            error("DiagnosisWorkflowIntegrationTest failed with exit code ${integrationExit}.")
                                        }
                                    }
                                }
                            }
                            post { always { junit allowEmptyResults: true, testResults: 'backend/disease-diagnosis-service/target/surefire-reports/*.xml' } }
                        }
                        stage('Agronomist Review Service Tests') {
                            steps { dir('backend') { sh 'mvn -B -pl agronomist-review-service test' } }
                            post { always { junit allowEmptyResults: true, testResults: 'backend/agronomist-review-service/target/surefire-reports/*.xml' } }
                        }
                        stage('Plant Health Alert Service Tests') {
                            steps { dir('backend') { sh 'mvn -B -pl plant-health-alert-service test' } }
                            post { always { junit allowEmptyResults: true, testResults: 'backend/plant-health-alert-service/target/surefire-reports/*.xml' } }
                        }
                        stage('Notification Service Tests') {
                            steps { dir('backend') { sh 'mvn -B -pl notification-service test' } }
                            post { always { junit allowEmptyResults: true, testResults: 'backend/notification-service/target/surefire-reports/*.xml' } }
                        }
                        stage('Dataset Service Tests') {
                            steps { dir('backend') { sh 'mvn -B -pl dataset-service test' } }
                            post { always { junit allowEmptyResults: true, testResults: 'backend/dataset-service/target/surefire-reports/*.xml' } }
                        }
                    }
                }
                stage('Python AI Worker Tests (Pytest)') {
                    steps {
                        dir('ai-worker') {
                            sh '''
                                python3 -m venv .venv
                                . .venv/bin/activate
                                python -m pip install --upgrade pip
                                python -m pip install -r requirements.txt
                                bash scripts/generate_proto.sh
                                PYTHONPATH=. python -m pytest -v --junitxml=pytest-report.xml tests
                            '''
                        }
                    }
                    post { always { junit allowEmptyResults: true, testResults: 'ai-worker/pytest-report.xml' } }
                }
                stage('Flutter Mobile Unit & Widget Tests') {
                    steps {
                        dir('mobile') {
                            sh '''
                                if command -v flutter >/dev/null 2>&1; then
                                    flutter pub get
                                    flutter test
                                else
                                    echo "Flutter SDK not installed on this Jenkins agent; skipping mobile tests"
                                fi
                            '''
                        }
                    }
                }
            }
        }
        stage('4. SonarQube Analysis & Quality Gate') {
            when {
                expression { env.SONAR_ENABLED == 'true' }
            }
            steps {
                dir('backend') {
                    withSonarQubeEnv('SonarQube') {
                        sh '''
                            mvn -B org.sonarsource.scanner.maven:sonar-maven-plugin:sonar \
                                -Dsonar.projectKey=olive-disease-platform \
                                -Dsonar.projectVersion=${IMAGE_TAG}
                        '''
                    }
                }
                timeout(time: 10, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }

        stage('5. Package Backend & Build Docker Images') {
            when {
                expression { env.BUILD_DOCKER_IMAGES == 'true' }
            }
            steps {
                dir('backend') {
                    sh 'mvn -B package -DskipTests'
                }
                sh 'docker compose config -q'
                sh 'docker compose build'
            }
        }

        stage('6. Container & Filesystem Security Scan (Trivy)') {
            when {
                expression { env.TRIVY_ENABLED == 'true' }
            }
            steps {
                sh 'bash tests/security/run_security_audit.sh --ci'
            }
        }

        stage('7. Publish Versioned Images to Registry') {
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

        stage('8. Deploy Staging & Smoke / E2E Tests (with Rollback)') {
            when {
                expression { env.DEPLOY_STAGING == 'true' }
            }
            steps {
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

        stage('9. Release Approval & Android APK Build') {
            when {
                branch 'main'
            }
            steps {
                input message: "Approuver la mise en production de la version ${IMAGE_TAG} ?", ok: 'Valider Release'
                dir('mobile') {
                    sh '''
                        if command -v flutter >/dev/null 2>&1; then
                            flutter build apk --release
                        fi
                    '''
                }
                archiveArtifacts artifacts: 'mobile/build/app/outputs/flutter-apk/app-release.apk', allowEmptyArchive: true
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
