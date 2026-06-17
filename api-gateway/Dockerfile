FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app
RUN apk add --no-cache maven

COPY pom.xml ./pom.xml
COPY api-gateway ./api-gateway
COPY common-events/pom.xml ./common-events/pom.xml
COPY upload-service/pom.xml ./upload-service/pom.xml
COPY metadata-extraction-service/pom.xml ./metadata-extraction-service/pom.xml
COPY translation-service/pom.xml ./translation-service/pom.xml
COPY storage-service/pom.xml ./storage-service/pom.xml
COPY notification-service/pom.xml ./notification-service/pom.xml

RUN mvn package -pl api-gateway -DskipTests -q

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=builder /app/api-gateway/target/*.jar app.jar
USER appuser
ENTRYPOINT ["java", \
  "-XX:+UseContainerSupport", \
  "-XX:MaxRAMPercentage=75.0", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "app.jar"]
