pipeline {
    agent any

    environment {
        IMAGE_NAME = "finances-api"
        TEST_CONTAINER = "finances-api-test"
        TEST_PORT = "8081"
        // ID da credencial (Secret text) com a senha do Postgres.
        // Pode ser sobrescrito por uma variavel de ambiente DB_CREDENTIAL_ID.
        DB_CREDENTIAL_ID = "finances-db-password"
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Validar variaveis de banco') {
            steps {
                script {
                    // Senha: usa a variavel de ambiente DB_PASSWORD se existir; senao, a credencial Secret text.
                    def password = env.DB_PASSWORD?.trim()
                    if (!password) {
                        try {
                            withCredentials([string(credentialsId: env.DB_CREDENTIAL_ID, variable: 'CREDENTIAL_DB_PASSWORD')]) {
                                password = env.CREDENTIAL_DB_PASSWORD
                            }
                        } catch (Exception e) {
                            password = null
                        }
                    }
                    if (!password) {
                        error("DB_PASSWORD nao definida. Crie uma credencial Secret text com ID '${env.DB_CREDENTIAL_ID}' em Manage Jenkins > Credentials > System > Global credentials (unrestricted) > Add Credentials, ou defina a variavel de ambiente DB_PASSWORD em Manage Jenkins > System > Global properties > Environment variables.")
                    }

                    // URL JDBC: usa DB_URL se existir; senao, o Postgres do Coolify na rede local.
                    def url = env.DB_URL?.trim() ?: 'jdbc:postgresql://192.168.100.212:5432/postgres?sslmode=disable'
                    if (!url.startsWith('jdbc:postgresql://')) {
                        error("DB_URL invalida. Use o formato JDBC: jdbc:postgresql://host:5432/banco?sslmode=disable")
                    }
                    if (url.contains('@')) {
                        error("DB_URL nao deve conter usuario/senha. Use DB_USER e DB_PASSWORD.")
                    }

                    env.DB_PASSWORD = password
                    env.DB_URL = url
                    env.DB_USER = env.DB_USER?.trim() ?: 'postgres'
                    echo "Banco configurado: ${env.DB_URL} (usuario ${env.DB_USER})"
                }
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
                    docker run -d --name "$TEST_CONTAINER" \
                        --restart unless-stopped \
                        -p "$TEST_PORT":8080 \
                        -e SPRING_PROFILES_ACTIVE=test \
                        -e DB_URL -e DB_USER -e DB_PASSWORD \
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
                    docker run -d --name finances-api-prod \
                        --restart unless-stopped \
                        -p 8082:8080 \
                        -e SPRING_PROFILES_ACTIVE=prod \
                        -e DB_URL -e DB_USER -e DB_PASSWORD \
                        "$IMAGE_NAME:$BRANCH_NAME"
                '''
            }
        }
    }
}
