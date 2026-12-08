# Builds the Spring Boot server into one image.
# The same image runs as the api, realtime or worker role; pick one with SPRING_PROFILES_ACTIVE.

# ---- Build stage: compile the jar with the Maven wrapper ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Copy only the Maven files first and download the dependencies.
# Docker caches this layer, so dependencies are only downloaded again when pom.xml changes.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN ./mvnw --batch-mode --no-transfer-progress dependency:go-offline

# Now copy the source code and build the jar.
# Tests are skipped here because they need Docker (Testcontainers); CI runs them instead.
COPY src src
RUN ./mvnw --batch-mode --no-transfer-progress package -DskipTests

# ---- Run stage: a smaller image with only the Java runtime and the jar ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Run as a normal user instead of root.
RUN addgroup -S app && adduser -S app -G app
USER app

COPY --from=build /app/target/server-0.0.1-SNAPSHOT.jar app.jar

# 8080 = api, 8081 = realtime, 8082 = worker (see the application-*.yml files).
EXPOSE 8080 8081 8082

ENTRYPOINT ["java", "-jar", "app.jar"]
