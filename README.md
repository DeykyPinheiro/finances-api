# finances-api

API de finanças pessoais em Spring Boot 3.5 (Java 17), PostgreSQL 18, migrations com Flyway e autenticação JWT (keystore JKS).

## Estrutura

```
./config
./config/values_dev.yaml      # valores do ambiente local
./config/values_hml.yaml      # valores do ambiente de desenvolvimento efêmero (branch developer)
./config/values_prd.yaml      # valores do ambiente de produção (preencher antes do deploy)
./etc
./etc/eclipse                 # prefs de formatação/compilador do Eclipse
./etc/intellij                # code style do IntelliJ
./.tools
./.tools/compose-local.ps1    # sobe/derruba o ambiente local (Windows)
./.tools/compose-local.sh     # sobe/derruba o ambiente local (Linux/macOS)
./.tools/validate-compose.ps1 # valida o compose contra os três arquivos de valores
./.tools/postgres             # imagem do Postgres com o SQL de inicialização embutido
./docker-compose.yaml         # compose único: API + PostgreSQL (postgres só no profile dev)
./Dockerfile
./Jenkinsfile
./pom.xml
./src/main/resources/application.yml        # configuração comum
./src/main/resources/application-local.yml  # perfil local (padrão)
./src/main/resources/application-dev.yml    # perfil dev
./src/main/resources/application-hml.yml    # perfil hml
./src/main/resources/application-prd.yml    # perfil prd
./src/test/resources/application-test.yml   # perfil de testes
./src/main/java/com/finances/common/springdoc  # OpenAPI / Swagger UI
```

Nenhum valor sensível tem padrão no código ou no compose: cada ambiente lê o seu
`config/values_<env>.yaml` (via `--env-file`), e o compose referencia as variáveis sem valor de fallback.

## Subir o ambiente local

```bash
docker compose --env-file config/values_dev.yaml --profile dev up -d --build
```

Ou pelos scripts em `.tools`:

```powershell
powershell -ExecutionPolicy Bypass -File .\.tools\compose-local.ps1 up
```

A API responde em `http://localhost:${API_PORT}/v1`. As migrations do Flyway rodam no startup.

O serviço `postgres` usa o profile `dev`, então não sobe em produção (banco externo no Coolify).
O SQL de inicialização fica em `.tools/postgres/init` e é copiado para dentro da imagem do Postgres,
porque um bind mount de `./config/init` não resolveria quando o compose roda a partir do container
do Jenkins (o caminho é resolvido no host).

## Variáveis

| Variável | Descrição |
| --- | --- |
| `API_PORT` | porta publicada e usada pela API (`SERVER_PORT`) |
| `API_IMAGE` | tag da imagem da API construída pelo compose |
| `POSTGRES_HOST_PORT` | porta do Postgres publicada no host |
| `POSTGRES_PORT` | porta interna do Postgres (container e URL da API) |
| `POSTGRES_IMAGE` | tag da imagem do Postgres com o SQL de inicialização |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | banco criado pelo serviço `postgres` |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | conexão usada pela API |
| `SPRING_PROFILES_ACTIVE` | perfil Spring (`local`, `dev`, `hml`, `prd`) |
| `CORS_ALLOWED_ORIGINS` | origens permitidas, separadas por vírgula |
| `JWT_KEYSTORE_LOCATION`, `JWT_KEYSTORE_PASSWORD`, `JWT_KEYSTORE_ALIAS` | keystore JWT |

O Postgres publica `${POSTGRES_HOST_PORT}` no host, então dá para abrir um cliente SQL em
`localhost:${POSTGRES_HOST_PORT}` ou usar `docker compose exec postgres psql -U $POSTGRES_USER -d $POSTGRES_DB`.

`JWT_KEYSTORE_PASSWORD` é a senha do keystore que já existe no projeto
(`src/main/resources/keys/keystore.jks`). A imagem apenas copia esse arquivo; nada é gerado no build.

## Rodar no IntelliJ

As run configurations estão em `.idea/runConfigurations` (a pasta `.idea` é ignorada pelo git, então
elas valem para esta máquina):

| Configuração | O que faz |
| --- | --- |
| `postgres (dev)` | sobe o serviço `postgres` do `docker-compose.yaml` com `--profile dev` e a porta publicada no host |
| `finances-api (local)` | roda `com.finances.Application` com perfil `local`, JDK 21 e as variáveis de ambiente já preenchidas |
| `testes (perfil test)` | roda os testes de `com.finances` com o perfil `test` apontando para o banco `finances_test` |

Ordem: suba `postgres (dev)` e depois `finances-api (local)`. A API fica em
`http://localhost:8080/v1`.

O projeto usa JDK 21 (`azul-21.0.12.1`) porque o Lombok não funciona no JDK 26 que estava
configurado antes; o `pom.xml` continua compilando com `release 17`.

O keystore de desenvolvimento fica em `src/main/resources/keys/keystore.jks` (ignorado pelo git),
alias `finances` e senha `dev-keystore`. Para recriar:

```bash
keytool -genkeypair -alias finances -keyalg RSA -keysize 2048 -storetype JKS \
  -keystore src/main/resources/keys/keystore.jks -storepass dev-keystore \
  -keypass dev-keystore -dname "CN=finances-api" -validity 3650
```

## Rodar localmente sem Docker

```bash
export DB_URL=jdbc:postgresql://localhost:5432/finances?sslmode=disable
export DB_USER=postgres
export DB_PASSWORD=postgres
export CORS_ALLOWED_ORIGINS=http://localhost:4200
export JWT_KEYSTORE_LOCATION=classpath:keys/keystore.jks
export JWT_KEYSTORE_PASSWORD=...
export JWT_KEYSTORE_ALIAS=finances
./mvnw spring-boot:run
```

## Testes

Os testes usam o perfil `test` e precisam de um PostgreSQL acessível:

```bash
export TEST_DB_URL=jdbc:postgresql://localhost:5432/finances_test?sslmode=disable
export TEST_DB_USER=postgres
export TEST_DB_PASSWORD=postgres
export TEST_CORS_ALLOWED_ORIGINS=http://localhost:4200
export TEST_JWT_KEYSTORE_LOCATION=classpath:keys/keystore.jks
export TEST_JWT_KEYSTORE_PASSWORD=...
export TEST_JWT_KEYSTORE_ALIAS=finances
./mvnw test
```

O Swagger UI fica em `http://localhost:${API_PORT}/v1/swagger-ui.html`
e o OpenAPI em `http://localhost:${API_PORT}/v1/v3/api-docs`.
Nas operações autenticadas, use **Authorize** com o JWT retornado pelo login.

## Endpoints

| Método | Caminho | Descrição |
| --- | --- | --- |
| `POST` | `/v1/auth/login` | autentica e devolve o token JWT |
| `GET` | `/v1/auth/jwks` | chave pública do keystore |
| `POST` | `/v1/users` | cria usuário |
| `GET` | `/v1/users` | lista usuários (paginado) |
| `GET` | `/v1/users/{id}` | busca usuário |
| `PUT` | `/v1/users/{id}` | atualiza usuário |
| `DELETE` | `/v1/users/{id}` | remove usuário |

## CI/CD

O `Jenkinsfile` builda a imagem e faz deploy com `docker compose`, usando um projeto Compose por
ambiente: `finances-api-prod` (branch `main`, só a API, banco externo do Coolify na porta 8082) e
`finances-api-dev` (branch `developer`, API + PostgreSQL próprios nas portas 8081 e 5433).

Os valores vêm de `config/values_prd.yaml` e `config/values_hml.yaml`, lidos com `readYaml` e
convertidos em `.jenkins.env` (o `--env-file` do Compose não aceita YAML). O arquivo temporário é
removido no `post` do pipeline.

O parâmetro `ACAO_TESTE` controla o ambiente de desenvolvimento: `AUTOMATICO` compara `main` com
`developer` e sobe/desliga conforme a divergência, `SUBIR` sobe e agenda a remoção em 4 horas, e
`DESLIGAR` remove containers e volume (`down -v`).

Credenciais usadas (Global, no Jenkins): `finances-db-url`, `finances-db-user` e
`finances-db-password` (Secret text) para o banco de produção, e `github-token`
(Username with password) para o `git fetch`. O banco de desenvolvimento é criado pelo próprio
Compose, com a senha definida em `config/values_hml.yaml`.

## Qualidade

O `verify` já roda Spotless, PMD e SpotBugs. Para corrigir formatação e gerar os relatórios à parte:

```bash
./mvnw spotless:apply
./mvnw spotless:check
./mvnw pmd:check
./mvnw pmd:pmd
./mvnw clean compile spotbugs:spotbugs
./mvnw clean verify


export SONAR_TOKEN='SEU_TOKEN_NOVO'
./mvnw clean verify sonar:sonar \
  -Dsonar.host.url=URL DO SONAR \
  -Dsonar.token="$SONAR_TOKEN"
  
  target/site/jacoco/jacoco.xml
  ./mvnw clean verify
  start target/site/jacoco/index.html
  
  ./mvnw -Ppitest test-compile org.pitest:pitest-maven:mutationCoverage
  target/pit-reports/index.html
  target/pit-reports/mutations.xml
  
  
  ./mvnw test jacoco:report jacoco:check
  ./mvnw compile pmd:check
  ./mvnw -Ppitest test-compile org.pitest:pitest-maven:mutationCoverage
  
  ./mvnw test
  target/modulith-docs/
  
  ./mvnw clean test
  target/surefire-reports/

  
```

Relatórios: `target/reports/pmd.html`, `target/reports/cpd.html`, `target/reports/spotbugs.html`, `target/spotbugsXml.xml`, `target/site/jacoco/index.html` e `target/pit-reports/index.html`.
O filtro `config/spotbugs-exclude.xml` ignora `EI_EXPOSE_REP2` só em colaboradores injetados pelo Spring.