pipeline {
    agent any

    options {
        timestamps()
        buildDiscarder(logRotator(numToKeepStr: '15'))
        disableConcurrentBuilds()
    }

    environment {
        MAVEN_OPTS = '-Xmx1024m'
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Build & Compile Backend (Java + Protobuf)') {
            steps {
                dir('backend') {
                    sh 'mvn -B clean test-compile'
                }
            }
        }

        stage('Backend Unit, Security & gRPC Contract Tests (JaCoCo)') {
            steps {
                dir('backend') {
                    sh 'mvn -B test'
                }
            }
            post {
                always {
                    junit allowEmptyResults: false, testResults: 'backend/**/target/surefire-reports/*.xml'
                }
            }
        }

        stage('Python AI Worker Tests (Pytest)') {
            steps {
                dir('ai-worker') {
                    sh 'python3 -m pytest -v'
                }
            }
        }

        stage('Package Backend Artifacts') {
            steps {
                dir('backend') {
                    sh 'mvn -B package -DskipTests'
                }
            }
        }

        stage('Docker Compose Config Validation') {
            steps {
                sh 'docker compose config -q'
            }
        }
    }

    post {
        success {
            echo 'CI pipeline succeeded: backend microservices and Python AI worker compiled and passed tests.'
        }
        failure {
            echo 'CI pipeline failed: check Maven/Pytest logs or Docker configuration.'
        }
    }
}
