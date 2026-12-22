pipeline {
    agent any

    environment {
        IMAGE_NAME = "finances-api"
        TEST_CONTAINER = "finances-api-test"
        TEST_PORT = "8081"
        // Variaveis de banco usadas pelos containers (application.properties / application-prod.properties):
        //   DB_URL      (opcional) URL JDBC, ex.: jdbc:postgresql://192.168.100.212:5432/postgres?sslmode=disable
        //               (nao usar postgres:// e nao embutir usuario/senha na URL)
        //   DB_USER     (opcional) ex.: postgres
        //   DB_PASSWORD (obrigatoria) senha do PostgreSQL do Coolify
        // Defina em Jenkins > Manage Jenkins > System > Global properties > Environment variables
        // (ou como credencial e referencie aqui: DB_PASSWORD = credentials('finances-db-password')).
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
                        echo "ERRO: DB_PASSWORD nao definida. Configure em Manage Jenkins > System > Global properties > Environment variables."
                        exit 1
                    fi
                    if [ -n "$DB_URL" ]; then
                        case "$DB_URL" in
                            jdbc:postgresql://*) ;;
                            *) echo "ERRO: DB_URL deve ser uma URL JDBC (jdbc:postgresql://host:5432/banco?sslmode=disable)."; exit 1 ;;
                        esac
                        case "$DB_URL" in
                            *@*) echo "ERRO: DB_URL nao deve conter usuario/senha; use DB_USER e DB_PASSWORD."; exit 1 ;;
                        esac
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
