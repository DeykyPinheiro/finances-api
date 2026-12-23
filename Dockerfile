# ---- build ----
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn -B -DskipTests package

# ---- runtime ----
FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /app/target/demo-0.0.1-SNAPSHOT.jar /app/app.jar

# Keystore JWT: nao e gerado nem copiado no build. Ele e montado em /app/keys pelo
# compose (volume read-only), a partir do caminho definido em JWT_KEYSTORE_HOST_PATH.
RUN mkdir -p /app/keys

ENV JWT_KEYSTORE_LOCATION=file:/app/keys/keystore.jks \
    JWT_KEYSTORE_ALIAS=finances

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
