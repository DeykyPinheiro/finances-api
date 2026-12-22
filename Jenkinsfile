pipeline {
    agent any

    environment {
        IMAGE_NAME = "finances-api"
        TEST_CONTAINER = "finances-api-test"
        TEST_PORT = "8081"
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Build imagem Docker') {
            steps {
                sh "docker build -t ${IMAGE_NAME}:${BRANCH_NAME} ."
            }
        }

        stage('Subir ambiente de teste (developer)') {
            when {
                branch 'developer'
            }
            steps {
                sh """
                    docker rm -f ${TEST_CONTAINER} || true
                    docker run -d --name ${TEST_CONTAINER} \
                        -p ${TEST_PORT}:8080 \
                        -e SPRING_PROFILES_ACTIVE=test \
                        ${IMAGE_NAME}:${BRANCH_NAME}
                """
            }
        }

        stage('Derrubar ambiente de teste (developer == main)') {
            when {
                allOf {
                    branch 'developer'
                    expression {
                        def devCommit = sh(script: "git rev-parse origin/developer", returnStdout: true).trim()
                        def mainCommit = sh(script: "git rev-parse origin/main", returnStdout: true).trim()
                        return devCommit == mainCommit
                    }
                }
            }
            steps {
                sh "docker rm -f ${TEST_CONTAINER} || true"
            }
        }

        stage('Deploy produção (main)') {
            when {
                branch 'main'
            }
            steps {
                sh """
                    docker rm -f finances-api-prod || true
                    docker run -d --name finances-api-prod \
                        -p 8082:8080 \
                        -e SPRING_PROFILES_ACTIVE=prod \
                        ${IMAGE_NAME}:${BRANCH_NAME}
                """
            }
        }
    }
}
