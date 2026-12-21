FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /workspace/backend
COPY proto /workspace/proto
COPY backend/pom.xml .
COPY backend/discovery-service/pom.xml discovery-service/
COPY backend/api-gateway/pom.xml api-gateway/
COPY backend/auth-service/pom.xml auth-service/
COPY backend/plant-image-service/pom.xml plant-image-service/
COPY backend/disease-diagnosis-service/pom.xml disease-diagnosis-service/
COPY backend/agronomist-review-service/pom.xml agronomist-review-service/
COPY backend/plant-health-alert-service/pom.xml plant-health-alert-service/
COPY backend/notification-service/pom.xml notification-service/
COPY backend/dataset-service/pom.xml dataset-service/
COPY backend/disease-diagnosis-service/src disease-diagnosis-service/src
RUN mvn -B -pl disease-diagnosis-service -am clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache curl && addgroup -S spring && adduser -S spring -G spring
USER spring:spring
WORKDIR /app
COPY --from=build /workspace/backend/disease-diagnosis-service/target/disease-diagnosis-service-*.jar app.jar
EXPOSE 8083
HEALTHCHECK --interval=15s --timeout=5s --start-period=35s --retries=5 \
  CMD curl -fsS http://localhost:8083/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
