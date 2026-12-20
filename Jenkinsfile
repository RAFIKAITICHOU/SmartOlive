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

        stage('Build & Compile Backend') {
            steps {
                dir('backend') {
                    sh 'mvn -B clean test-compile'
                }
            }
        }

        stage('Unit & Security Tests (JaCoCo)') {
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

        stage('Package Artifacts') {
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
            echo 'Sprint 1 CI pipeline succeeded: all 9 microservices compiled and passed tests.'
        }
        failure {
            echo 'Sprint 1 CI pipeline failed: check Maven test logs or Docker configuration.'
        }
    }
}
