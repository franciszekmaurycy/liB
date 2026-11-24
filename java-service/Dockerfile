FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
COPY java-service ./java-service
COPY scala-service/build.gradle ./scala-service/build.gradle
RUN chmod +x gradlew && ./gradlew :java-service:bootJar --no-daemon

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /workspace/java-service/build/libs/*.jar app.jar
COPY data/catalog.json /app/data/catalog.json
ENV LIB_CATALOG_PATH=/app/data/catalog.json
EXPOSE 8080
ENTRYPOINT ["java", "-Xmx128m", "-jar", "app.jar"]
