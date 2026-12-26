pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        timeout(time: 30, unit: 'MINUTES')
    }

    // Build automatico: a cada push o pollSCM detecta a mudanca e roda o pipeline.
    // main -> sempre faz o deploy de producao.
    // developer -> usa ACAO_TESTE=AUTOMATICO (padrao): sobe se divergir da main, derruba se igual.
    // ROLLBACK_VERSION diferente de NENHUM -> nao builda, apenas sobe a imagem ja salva.
    // Tag da imagem: ambiente-AAAAMMDD-HHMM-hash (data e hora do commit).
    // Os parametros sao criados pela funcao refreshParameters() no fim de cada build.
    triggers {
        pollSCM('* * * * *')
    }

    environment {
        PROD_BRANCH = 'main'
        DEV_BRANCH = 'developer'

        PROD_PROJECT = 'finances-api-prod'
        DEV_PROJECT = 'finances-api-dev'

        PROD_PORT = '8082'
        DEV_PORT = '8081'
        DEV_DB_PORT = '5433'
        KEEP_IMAGES = '5'
    }

    stages {
        stage('Validar branch') {
            steps {
                script {
                    if (!(env.BRANCH_NAME in ['main', 'developer'])) {
                        error("Branch nao autorizada: ${env.BRANCH_NAME}")
                    }
                }
            }
        }

        stage('Validar rollback') {
            when {
                expression { isRollback() }
            }

            steps {
                script {
                    String prefix = env.BRANCH_NAME == 'main' ? 'prod' : 'dev'

                    if (!(params.ROLLBACK_VERSION ==~ "${prefix}-[0-9]{8}-[0-9]{4}Z?-[0-9a-f]{4,40}")) {
                        error("ROLLBACK_VERSION invalida para ${env.BRANCH_NAME}. Ex.: ${prefix}-20261226-1442-42b4")
                    }

                    String image = "finances-api:${params.ROLLBACK_VERSION}"

                    echo 'Versoes salvas neste servidor:'
                    sh 'docker image ls finances-api'
                    sh "docker image inspect ${image} > /dev/null"
                }
            }
        }

        stage('Qualidade') {
            when {
                expression { !isRollback() }
            }

            stages {
                stage('Spotless - Formatacao') {
                    steps {
                        echo 'Verificando formatacao Java com Spotless...'
                        sh './mvnw -B -ntp spotless:check'
                    }
                }

                stage('Testes + JaCoCo') {
                    steps {
                        echo 'Executando testes automatizados e gerando cobertura com JaCoCo...'

                        sh './mvnw -B -ntp test jacoco:report jacoco:check'

                        sh '''
                            test -f target/site/jacoco/jacoco.xml || {
                                echo "ERRO: Relatorio XML do JaCoCo nao foi gerado."
                                exit 1
                            }
                        '''
                    }

                    post {
                        always {
                            archiveArtifacts(
                                artifacts: 'target/site/jacoco/**',
                                allowEmptyArchive: true
                            )

                            publishHTML(target: [
                                allowMissing: true,
                                alwaysLinkToLastBuild: true,
                                keepAll: true,
                                reportDir: 'target/site/jacoco',
                                reportFiles: 'index.html',
                                reportName: 'Relatorio JaCoCo'
                            ])
                        }
                    }
                }

                stage('PIT - Mutation Testing') {
                    when {
                        branch 'developer'
                    }

                    steps {
                        echo 'Executando testes de mutacao com PIT...'

                        sh './mvnw -B -ntp -Ppitest test-compile org.pitest:pitest-maven:mutationCoverage'

                        sh '''
                            test -f target/pit-reports/index.html || {
                                echo "ERRO: Relatorio HTML do PIT nao foi gerado."
                                exit 1
                            }

                            test -f target/pit-reports/mutations.xml || {
                                echo "ERRO: Relatorio XML do PIT nao foi gerado."
                                exit 1
                            }
                        '''
                    }

                    post {
                        always {
                            archiveArtifacts(
                                artifacts: 'target/pit-reports/**',
                                allowEmptyArchive: true
                            )

                            publishHTML(target: [
                                allowMissing: true,
                                alwaysLinkToLastBuild: true,
                                keepAll: true,
                                reportDir: 'target/pit-reports',
                                reportFiles: 'index.html',
                                reportName: 'Relatorio PIT - Mutation Testing'
                            ])
                        }
                    }
                }

                stage('PMD - Relatorio') {
                    steps {
                        echo 'Gerando relatorio de analise estatica com PMD...'
                        sh './mvnw -B -ntp pmd:pmd'
                    }

                    post {
                        always {
                            archiveArtifacts(
                                artifacts: 'target/reports/pmd.html,target/pmd.xml',
                                allowEmptyArchive: true
                            )

                            publishHTML(target: [
                                allowMissing: true,
                                alwaysLinkToLastBuild: true,
                                keepAll: true,
                                reportDir: 'target/reports',
                                reportFiles: 'pmd.html',
                                reportName: 'Relatorio PMD'
                            ])
                        }
                    }
                }

                stage('PMD - Verificar violacoes') {
                    steps {
                        echo 'Verificando violacoes encontradas pelo PMD...'
                        sh './mvnw -B -ntp pmd:check'
                    }
                }

                stage('CPD - Duplicacao de codigo') {
                    steps {
                        echo 'Verificando duplicacao de codigo com PMD CPD...'
                        sh './mvnw -B -ntp pmd:cpd pmd:cpd-check'
                    }

                    post {
                        always {
                            archiveArtifacts(
                                artifacts: 'target/reports/cpd.html,target/cpd.xml',
                                allowEmptyArchive: true
                            )

                            publishHTML(target: [
                                allowMissing: true,
                                alwaysLinkToLastBuild: true,
                                keepAll: true,
                                reportDir: 'target/reports',
                                reportFiles: 'cpd.html',
                                reportName: 'Relatorio CPD'
                            ])
                        }
                    }
                }

                stage('Checkstyle - Tamanho e complexidade') {
                    steps {
                        echo 'Verificando limites de tamanho e complexidade com Checkstyle...'
                        sh './mvnw -B -ntp checkstyle:check'
                    }
                }

                stage('SpotBugs - Relatorio') {
                    steps {
                        echo 'Executando analise estatica de bytecode com SpotBugs...'
                        sh './mvnw -B -ntp spotbugs:spotbugs'
                    }

                    post {
                        always {
                            archiveArtifacts(
                                artifacts: 'target/spotbugsXml.xml,target/reports/spotbugs.html',
                                allowEmptyArchive: true
                            )

                            publishHTML(target: [
                                allowMissing: true,
                                alwaysLinkToLastBuild: true,
                                keepAll: true,
                                reportDir: 'target/reports',
                                reportFiles: 'spotbugs.html',
                                reportName: 'Relatorio SpotBugs'
                            ])
                        }
                    }
                }

                stage('SpotBugs - Verificar violacoes') {
                    steps {
                        echo 'Verificando bugs encontrados pelo SpotBugs...'
                        sh './mvnw -B -ntp spotbugs:check'
                    }
                }

                stage('SonarQube - Analise de qualidade') {
                    when {
                        branch 'developer'
                    }

                    steps {
                        echo 'Executando analise de qualidade com SonarQube...'

                        withSonarQubeEnv('SonarQube') {
                            sh """
                                ./mvnw -B -ntp \
                                  -DskipTests \
                                  compile \
                                  org.sonarsource.scanner.maven:sonar-maven-plugin:sonar \
                                  -Dsonar.projectKey=finances-api \
                                  -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml
                            """
                        }
                    }
                }

                stage('SonarQube - Quality Gate') {
                    when {
                        branch 'developer'
                    }

                    steps {
                        timeout(time: 10, unit: 'MINUTES') {
                            script {
                                def qualityGate = waitForQualityGate(abortPipeline: true)

                                if (qualityGate.status != 'OK') {
                                    error(
                                        "Quality Gate reprovado: ${qualityGate.status}"
                                    )
                                }

                                echo 'Quality Gate aprovado pelo SonarQube.'
                            }
                        }
                    }
                }
            }
        }

        stage('Deploy producao') {
            when {
                branch 'main'
            }

            steps {
                script {
                    deployProduction()
                }
            }
        }

        stage('Rollback desenvolvimento') {
            when {
                branch 'developer'
                expression { isRollback() }
            }

            steps {
                script {
                    deployDevelopment()
                }
            }
        }

        stage('Controlar desenvolvimento') {
            when {
                anyOf {
                    branch 'main'
                    branch 'developer'
                }
                expression { !isRollback() }
            }

            steps {
                script {
                    boolean diverged = developerDiverged()

                    if (env.BRANCH_NAME == 'main') {
                        if (diverged) {
                            echo 'As branches sao diferentes. Solicitando atualizacao do ambiente developer.'
                            triggerDeveloperBuild()
                        } else {
                            echo 'As branches estao iguais. Desligando o ambiente de desenvolvimento.'
                            stopDevelopment()
                        }
                    }

                    if (env.BRANCH_NAME == 'developer') {
                        switch (params.ACAO_TESTE ?: 'AUTOMATICO') {
                            case 'DESLIGAR':
                                stopDevelopment()
                                break

                            case 'SUBIR':
                                deployDevelopment()
                                scheduleShutdown()
                                break

                            case 'AUTOMATICO':
                                if (diverged) {
                                    deployDevelopment()
                                } else {
                                    stopDevelopment()
                                }
                                break
                        }
                    }
                }
            }
        }
    }

    post {
        always {
            script {
                refreshParameters()
            }
            sh 'rm -f .jenkins.env || true'
        }
    }
}

def isRollback() {
    String version = params.ROLLBACK_VERSION?.trim()
    return version && version != 'NENHUM' ? true : false
}

// Recria os parametros com as versoes salvas, da mais recente para a mais antiga.
def refreshParameters() {
    if (!(env.BRANCH_NAME in ['main', 'developer'])) {
        return
    }

    String prefix = env.BRANCH_NAME == 'main' ? 'prod' : 'dev'

    String output = sh(
        script: """
            docker image ls finances-api --format '{{.Tag}}' \
              | grep -E '^${prefix}-[0-9]{8}-[0-9]{4}Z?-' \
              | sort -r || true
        """,
        returnStdout: true
    ).trim()

    List versions = ['NENHUM']
    versions.addAll(output.tokenize('\n'))

    // properties() substitui as configuracoes do job, por isso repetimos todas
    properties([
        disableConcurrentBuilds(),
        pipelineTriggers([pollSCM('* * * * *')]),
        parameters([
            choice(
                name: 'ACAO_TESTE',
                choices: ['AUTOMATICO', 'SUBIR', 'DESLIGAR'],
                description: 'Controle do ambiente de desenvolvimento'
            ),
            choice(
                name: 'ROLLBACK_VERSION',
                choices: versions,
                description: 'Versoes salvas, da mais recente para a mais antiga. NENHUM = fluxo normal'
            )
        ])
    ])
}

def imageVersion() {
    return sh(
        script: 'TZ=UTC git log -1 --abbrev=4 --date=format-local:%Y%m%d-%H%MZ --format=%cd-%h',
        returnStdout: true
    ).trim()
}

// Mantem as KEEP_IMAGES imagens mais recentes de cada ambiente.
def cleanOldImages(String prefix) {
    int firstToRemove = env.KEEP_IMAGES.toInteger() + 1

    sh """
        docker image ls finances-api --format '{{.Tag}}' \
          | grep -E '^${prefix}-[0-9]{8}-[0-9]{4}Z?-' \
          | sort -r \
          | tail -n +${firstToRemove} \
          | xargs -r -I {} docker rmi finances-api:{} || true
    """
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
              "+refs/heads/main:refs/remotes/origin/main" \
              "+refs/heads/developer:refs/remotes/origin/developer"
        '''
    }

    String mainCommit = sh(
        script: 'git rev-parse origin/main',
        returnStdout: true
    ).trim()

    String devCommit = sh(
        script: 'git rev-parse origin/developer',
        returnStdout: true
    ).trim()

    return mainCommit != devCommit
}

def triggerDeveloperBuild() {
    String parentJob = env.JOB_NAME.substring(
        0,
        env.JOB_NAME.lastIndexOf('/')
    )

    build(
        job: "${parentJob}/developer",
        wait: false
    )
}

def deployProduction() {
    def config = readYaml file: 'config/values_prd.yaml'
    String version = isRollback() ? params.ROLLBACK_VERSION : "prod-${imageVersion()}"
    String buildFlag = isRollback() ? '--no-build' : '--build'

    withCredentials([
        string(credentialsId: 'finances-db-url', variable: 'DB_URL_SECRET'),
        string(credentialsId: 'finances-db-user', variable: 'DB_USER_SECRET'),
        string(credentialsId: 'finances-db-password', variable: 'DB_PASSWORD_SECRET')
    ]) {
        config.API_PORT = env.PROD_PORT
        config.API_IMAGE = "finances-api:${version}"
        config.DB_URL = env.DB_URL_SECRET
        config.DB_USER = env.DB_USER_SECRET
        config.DB_PASSWORD = env.DB_PASSWORD_SECRET

        writeComposeEnv(config)

        cleanLegacyContainers()

        sh """
            docker compose \
              --env-file .jenkins.env \
              -p finances-api-prod \
              up -d ${buildFlag} api
        """
    }

    cleanOldImages('prod')
}

def deployDevelopment() {
    def config = readYaml file: 'config/values_hml.yaml'
    String version = isRollback() ? params.ROLLBACK_VERSION : "dev-${imageVersion()}"
    String buildFlag = isRollback() ? '--no-build' : '--build'

    config.API_PORT = env.DEV_PORT
    config.POSTGRES_HOST_PORT = env.DEV_DB_PORT
    config.API_IMAGE = "finances-api:${version}"

    stopTtl()

    writeComposeEnv(config)

    cleanLegacyContainers()

    sh """
        docker compose \
          --env-file .jenkins.env \
          -p finances-api-dev \
          --profile dev \
          up -d --build postgres

        docker compose \
          --env-file .jenkins.env \
          -p finances-api-dev \
          --profile dev \
          up -d ${buildFlag} api
    """

    cleanOldImages('dev')
}

def stopDevelopment() {
    stopTtl()

    def config = readYaml file: 'config/values_hml.yaml'

    config.API_PORT = env.DEV_PORT
    config.POSTGRES_HOST_PORT = env.DEV_DB_PORT
    config.API_IMAGE = 'finances-api:dev-cleanup'

    writeComposeEnv(config)

    sh '''
        docker compose \
          --env-file .jenkins.env \
          -p finances-api-dev \
          down -v --remove-orphans
    '''
}

def scheduleShutdown() {
    stopTtl()

    sh '''
        docker run -d \
          --name finances-api-dev-ttl \
          -v /var/run/docker.sock:/var/run/docker.sock \
          docker:27-cli \
          sh -c '
            sleep 14400

            docker ps -aq \
              --filter label=com.docker.compose.project=finances-api-dev \
              | xargs -r docker rm -f

            docker volume ls -q \
              --filter label=com.docker.compose.project=finances-api-dev \
              | xargs -r docker volume rm
          '
    '''

    echo 'Ambiente de desenvolvimento programado para desligar em 4 horas.'
}

def stopTtl() {
    sh 'docker rm -f finances-api-dev-ttl || true'
}

// Remove containers criados pelo modelo antigo (docker run),
// que seguravam as portas 8081/8082 e faziam o compose falhar.
def cleanLegacyContainers() {
    sh 'docker rm -f finances-api-prod finances-api-test || true'
}

def writeComposeEnv(Map config) {
    String content = config.collect { key, value ->
        if (value == null) {
            return null
        }

        String escaped = value.toString()
            .replace('\\', '\\\\')
            .replace('"', '\\"')
            .replace('$', '\\$')
            .replace('\n', '\\\n')

        return "${key}=\"${escaped}\""
    }.findAll { it != null }.join('\n')

    writeFile(
        file: '.jenkins.env',
        text: content + '\n'
    )
}