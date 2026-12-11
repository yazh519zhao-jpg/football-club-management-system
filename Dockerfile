# Stage 1: Build shaded JAR with Maven and JDK 21
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Lightweight Java 21 runtime for Google Cloud Run
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=builder /build/target/football-club-management-1.0-SNAPSHOT-shaded.jar /app/app.jar

ENV PORT=8080
EXPOSE 8080

ENTRYPOINT ["java", "-cp", "/app/app.jar", "com.football.WebMain"]
