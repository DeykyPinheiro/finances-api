# ---- build ----
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn -B -DskipTests package

# ---- runtime ----
FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /app/target/finances-api-0.0.1-SNAPSHOT.jar /app/app.jar

# Keystore JWT vem do projeto (src/main/resources/keys/keystore.jks). Nao e gerado no build:
# se o arquivo nao estiver no contexto, o build falha aqui em vez de criar uma chave nova.
COPY src/main/resources/keys/keystore.jks /app/keys/keystore.jks

ENV JWT_KEYSTORE_LOCATION=file:/app/keys/keystore.jks \
    JWT_KEYSTORE_ALIAS=finances

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
