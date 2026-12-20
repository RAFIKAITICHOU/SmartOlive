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
COPY api-gateway/src api-gateway/src
RUN mvn -B -pl api-gateway -am clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache curl && addgroup -S spring && adduser -S spring -G spring
USER spring:spring
WORKDIR /app
COPY --from=build /workspace/api-gateway/target/api-gateway-*.jar app.jar
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=5 \
  CMD curl -fsS http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
