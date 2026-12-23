# finances-api

API de finanças pessoais em Spring Boot 3.5 (Java 17), PostgreSQL 18, migrations com Flyway e autenticação JWT (keystore JKS).

## Estrutura

```
./config
./config/values_dev.yaml      # valores do ambiente local
./config/values_hml.yaml      # valores do ambiente de homologação
./config/values_prd.yaml      # valores do ambiente de produção (preencher antes do deploy)
./etc
./etc/eclipse                 # prefs de formatação/compilador do Eclipse
./etc/intellij                # code style do IntelliJ
./docker-compose.yaml         # ambiente local: API + PostgreSQL
./config/init                 # scripts executados na primeira inicialização do Postgres (cria finances_test)
./Dockerfile
./Jenkinsfile
./pom.xml
./src/main/resources/application.yml        # configuração comum
./src/main/resources/application-local.yml  # perfil local (padrão)
./src/main/resources/application-dev.yml    # perfil dev
./src/main/resources/application-hml.yml    # perfil hml
./src/main/resources/application-prd.yml    # perfil prd
./src/test/resources/application-test.yml   # perfil de testes
```

Nenhum valor sensível tem padrão no código ou no compose: o ambiente local lê
`config/values_dev.yaml` (via `--env-file`), e o compose referencia as variáveis sem valor de fallback.

## Subir o ambiente local

```bash
docker compose --env-file config/values_dev.yaml up -d --build
```

A API responde em `http://localhost:${API_PORT}/v1`. As migrations do Flyway rodam no startup.

O compose é só do ambiente local (API + PostgreSQL). Homologação e produção não usam compose:
o deploy é feito pelo `Jenkinsfile` com `docker run`, e os valores de produção ficam em
`config/values_prd.yaml`.

## Variáveis

| Variável | Descrição |
| --- | --- |
| `API_PORT` | porta publicada e usada pela API (`SERVER_PORT`) |
| `POSTGRES_PORT` | porta do Postgres publicada no host |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | banco criado pelo serviço `postgres` |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | conexão usada pela API |
| `SPRING_PROFILES_ACTIVE` | perfil Spring (`local`, `dev`, `hml`, `prd`) |
| `CORS_ALLOWED_ORIGINS` | origens permitidas, separadas por vírgula |
| `JWT_KEYSTORE_LOCATION`, `JWT_KEYSTORE_PASSWORD`, `JWT_KEYSTORE_ALIAS` | keystore JWT |

O Postgres publica `${POSTGRES_PORT}` no host, então dá para abrir um cliente SQL em
`localhost:${POSTGRES_PORT}` ou usar `docker compose exec postgres psql -U $POSTGRES_USER -d $POSTGRES_DB`.

`JWT_KEYSTORE_PASSWORD` também é usado como build arg do keystore gerado na imagem. Se o build
não receber a senha, o `Dockerfile` gera uma senha aleatória e a lê no startup do container.

## Rodar no IntelliJ

As run configurations estão em `.idea/runConfigurations` (a pasta `.idea` é ignorada pelo git, então
elas valem para esta máquina):

| Configuração | O que faz |
| --- | --- |
| `postgres (dev)` | sobe o serviço `postgres` do `docker-compose.yaml` com a porta publicada no host |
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

O `Jenkinsfile` builda a imagem e faz deploy com `docker run`. Credenciais usadas (Global, no Jenkins):
`finances-db-url`, `finances-db-user`, `finances-db-password` (Secret text) e `github-token`
(Username with password, para o `git fetch`). As origens de CORS vêm do parâmetro de build
`CORS_ORIGINS`. O deploy de produção usa o perfil `prd`.
