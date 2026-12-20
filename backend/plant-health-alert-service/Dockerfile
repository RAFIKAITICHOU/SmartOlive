FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /workspace
COPY pom.xml .
COPY discovery-service/pom.xml discovery-service/
COPY api-gateway/pom.xml api-gateway/
COPY auth-service/pom.xml auth-service/
COPY plant-image-service/pom.xml plant-image-service/
COPY disease-diagnosis-service/pom.xml disease-diagnosis-service/
COPY agronomist-review-service/pom.xml agronomist-review-service/
COPY plant-health-alert-service/pom.xml plant-health-alert-service/
COPY notification-service/pom.xml notification-service/
COPY dataset-service/pom.xml dataset-service/
COPY plant-health-alert-service/src plant-health-alert-service/src
RUN mvn -B -pl plant-health-alert-service -am clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache curl && addgroup -S spring && adduser -S spring -G spring
USER spring:spring
WORKDIR /app
COPY --from=build /workspace/plant-health-alert-service/target/plant-health-alert-service-*.jar app.jar
EXPOSE 8085
HEALTHCHECK --interval=15s --timeout=5s --start-period=35s --retries=5 \
  CMD curl -fsS http://localhost:8085/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
