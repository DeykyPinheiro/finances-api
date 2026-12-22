pipeline {
    agent any

    environment {
        IMAGE_NAME = "finances-api"
        TEST_CONTAINER = "finances-api-test"
        TEST_PORT = "8081"
        // Variaveis de banco usadas pelos containers (application.properties / application-prod.properties):
        //   DB_URL      (opcional) ex.: jdbc:postgresql://179.43.29.188:5432/postgres?sslmode=disable
        //   DB_USER     (opcional) ex.: postgres
        //   DB_PASSWORD (obrigatoria) senha do PostgreSQL do Coolify
        // Defina em Jenkins > Manage Jenkins > System > Global properties (ou como credencial e
        // referencie aqui: DB_PASSWORD = credentials('finances-db-password')).
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Validar variaveis de banco') {
            steps {
                sh '''
                    if [ -z "$DB_PASSWORD" ]; then
                        echo "ERRO: DB_PASSWORD nao definida. Configure a variavel/credencial no Jenkins."
                        exit 1
                    fi
                '''
            }
        }

        stage('Build imagem Docker') {
            steps {
                sh 'docker build -t "$IMAGE_NAME:$BRANCH_NAME" .'
            }
        }

        stage('Subir ambiente de teste (developer)') {
            when {
                branch 'developer'
            }
            steps {
                sh '''
                    docker rm -f "$TEST_CONTAINER" || true
                    set -- -e SPRING_PROFILES_ACTIVE=test -e DB_PASSWORD
                    if [ -n "$DB_URL" ]; then set -- "$@" -e "DB_URL=$DB_URL"; fi
                    if [ -n "$DB_USER" ]; then set -- "$@" -e "DB_USER=$DB_USER"; fi
                    docker run -d --name "$TEST_CONTAINER" \
                        --restart unless-stopped \
                        -p "$TEST_PORT":8080 \
                        "$@" \
                        "$IMAGE_NAME:$BRANCH_NAME"
                '''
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
                sh 'docker rm -f "$TEST_CONTAINER" || true'
            }
        }

        stage('Deploy produção (main)') {
            when {
                branch 'main'
            }
            steps {
                sh '''
                    docker rm -f finances-api-prod || true
                    set -- -e SPRING_PROFILES_ACTIVE=prod -e DB_PASSWORD
                    if [ -n "$DB_URL" ]; then set -- "$@" -e "DB_URL=$DB_URL"; fi
                    if [ -n "$DB_USER" ]; then set -- "$@" -e "DB_USER=$DB_USER"; fi
                    docker run -d --name finances-api-prod \
                        --restart unless-stopped \
                        -p 8082:8080 \
                        "$@" \
                        "$IMAGE_NAME:$BRANCH_NAME"
                '''
            }
        }
    }
}
