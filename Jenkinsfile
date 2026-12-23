
pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        timeout(time: 20, unit: 'MINUTES')
    }

    parameters {
        booleanParam(
            name: 'SUBIR_TESTE',
            defaultValue: false,
            description: 'Sobe esta branch no ambiente de teste'
        )
        choice(
            name: 'TTL_HORAS',
            choices: ['2', '4', '8'],
            description: 'Tempo no ar quando subido manualmente'
        )
        string(
            name: 'CORS_ORIGINS',
            defaultValue: '',
            description: 'Origens permitidas no CORS, separadas por virgula (ex.: https://app.exemplo.com)'
        )
    }

    environment {
        PROD_BRANCH = 'main'
        IMAGE = "finances-api:${env.BRANCH_NAME.replace('/', '-')}-${env.BUILD_NUMBER}"
    }

    stages {
        stage('Build') {
            steps {
                sh 'docker build -t "$IMAGE" .'
            }
        }

        stage('Deploy produção') {
            when {
                expression {
                    env.BRANCH_NAME == env.PROD_BRANCH
                }
            }
            steps {
                deploy('prd', '8082')
            }
        }

        stage('Ambiente de teste') {
            steps {
                script {
                    boolean isDev = env.BRANCH_NAME == 'developer'
                    boolean isProd = env.BRANCH_NAME == env.PROD_BRANCH
                    boolean diverged = (isDev || isProd) && developerDiverged()

                    if (isDev && diverged) {
                        deployTest()
                    } else if (params.SUBIR_TESTE && !isProd) {
                        deployTest()
                        scheduleShutdown(params.TTL_HORAS as int)
                    } else if ((isDev || isProd) && !diverged && !manualRunning()) {
                        sh 'docker rm -f finances-api-test || true'
                    }
                }
            }
        }
    }
}

def developerDiverged() {
    withCredentials([
        gitUsernamePassword(
            credentialsId: 'github-token',
            gitToolName: 'Default'
        )
    ]) {
        sh '''
            git fetch --no-tags origin \
                "+refs/heads/$PROD_BRANCH:refs/remotes/origin/$PROD_BRANCH" \
                "+refs/heads/developer:refs/remotes/origin/developer"
        '''
    }

    int status = sh(
        returnStatus: true,
        script: 'git diff --quiet "origin/$PROD_BRANCH" origin/developer'
    )

    if (status > 1) {
        error('Falha ao comparar as branches')
    }

    return status == 1
}

def deployTest() {
    sh 'docker rm -f finances-api-test-ttl || true'
    deploy('test', '8081')
}

def scheduleShutdown(int hours) {
    withEnv(["SECONDS_UP=${hours * 3600}"]) {
        sh '''
            docker run -d --rm --name finances-api-test-ttl \
                -v /var/run/docker.sock:/var/run/docker.sock \
                docker:27-cli \
                sh -c "sleep $SECONDS_UP && docker rm -f finances-api-test"
        '''
    }
}

def manualRunning() {
    return sh(
        returnStatus: true,
        script: 'docker inspect finances-api-test-ttl > /dev/null 2>&1'
    ) == 0
}

def deploy(String profile, String port) {

    // Credenciais cadastradas no Jenkins (Global): finances-db-url, finances-db-user,
    // finances-db-password e github-token. Nao existem credenciais separadas para o
    // ambiente de teste, entao os dois ambientes usam o mesmo banco.
    withCredentials([
        string(
            credentialsId: 'finances-db-url',
            variable: 'DB_URL'
        ),
        string(
            credentialsId: 'finances-db-user',
            variable: 'DB_USER'
        ),
        string(
            credentialsId: 'finances-db-password',
            variable: 'DB_PASSWORD'
        )
    ]) {
        withEnv([
            "PROFILE=${profile}",
            "PORT=${port}",
            "CORS_ALLOWED_ORIGINS=${params.CORS_ORIGINS}"
        ]) {
            sh '''
                docker rm -f "finances-api-$PROFILE" || true

                docker run -d \
                    --name "finances-api-$PROFILE" \
                    --restart unless-stopped \
                    -p "$PORT:$PORT" \
                    -e SERVER_PORT="$PORT" \
                    -e SPRING_PROFILES_ACTIVE="$PROFILE" \
                    -e DB_URL \
                    -e DB_USER \
                    -e DB_PASSWORD \
                    -e CORS_ALLOWED_ORIGINS \
                    "$IMAGE"
            '''
        }
    }
}
