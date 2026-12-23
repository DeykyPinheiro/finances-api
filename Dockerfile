# ---- build ----
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn -B -DskipTests package

# Keystore JWT: usa o keystore do projeto se existir (src/main/resources/keys/keystore.jks, ignorado pelo git);
# caso contrario gera um par de chaves novo. A senha vem do build arg KEYSTORE_PASSWORD
# (sem valor padrao); se nao for informada, uma senha aleatoria e gerada e gravada em
# /app/keys/keystore.password para ser lida no startup.
ARG KEYSTORE_PASSWORD
RUN mkdir -p /app/keys && \
    if [ -f /app/src/main/resources/keys/keystore.jks ]; then \
        cp /app/src/main/resources/keys/keystore.jks /app/keys/keystore.jks; \
        : > /app/keys/keystore.password; \
    else \
        PASS="${KEYSTORE_PASSWORD}"; \
        if [ -z "$PASS" ]; then \
            PASS="$(head -c 32 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24)"; \
        fi; \
        keytool -genkeypair -alias finances -keyalg RSA -keysize 2048 \
            -keystore /app/keys/keystore.jks -storepass "$PASS" \
            -keypass "$PASS" -dname "CN=finances-api" -validity 3650; \
        printf '%s' "$PASS" > /app/keys/keystore.password; \
    fi

# ---- runtime ----
FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /app/target/demo-0.0.1-SNAPSHOT.jar /app/app.jar
COPY --from=build /app/keys/keystore.jks /app/keys/keystore.jks
COPY --from=build /app/keys/keystore.password /app/keys/keystore.password

ENV JWT_KEYSTORE_LOCATION=file:/app/keys/keystore.jks \
    JWT_KEYSTORE_ALIAS=finances

ENTRYPOINT ["sh", "-c", "if [ -z \"$JWT_KEYSTORE_PASSWORD\" ] && [ -f /app/keys/keystore.password ]; then export JWT_KEYSTORE_PASSWORD=\"$(cat /app/keys/keystore.password)\"; fi; exec java -jar /app/app.jar"]
