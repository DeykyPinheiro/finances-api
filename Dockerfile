# ---- build ----
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn -B -DskipTests package

# Keystore JWT: usa o keystore do projeto se existir (src/main/resources/keys/keystore.jks, ignorado pelo git);
# caso contrario gera um par de chaves novo (senha padrao 123456, a mesma do application.properties)
# para a imagem nao subir sem chave de assinatura.
RUN mkdir -p /app/keys && \
    if [ -f /app/src/main/resources/keys/keystore.jks ]; then \
        cp /app/src/main/resources/keys/keystore.jks /app/keys/keystore.jks; \
    else \
        keytool -genkeypair -alias finances -keyalg RSA -keysize 2048 \
            -keystore /app/keys/keystore.jks -storepass 123456 \
            -keypass 123456 -dname "CN=finances-api" -validity 3650; \
    fi

# ---- runtime ----
FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /app/target/demo-0.0.1-SNAPSHOT.jar /app/app.jar
COPY --from=build /app/keys/keystore.jks /app/keys/keystore.jks

ENV JWT_KEYSTORE_LOCATION=file:/app/keys/keystore.jks \
    JWT_KEYSTORE_ALIAS=finances

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
