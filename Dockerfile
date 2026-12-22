FROM eclipse-temurin:17-jdk

WORKDIR /app

COPY . .

RUN apt-get update && apt-get install -y maven && \
    mvn package -DskipTests && \
    apt-get clean && rm -rf /var/lib/apt/lists/*

CMD ["java", "-jar", "/app/target/demo-0.0.1-SNAPSHOT.jar"]
