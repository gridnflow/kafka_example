FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app
RUN apk add --no-cache maven

COPY pom.xml ./pom.xml
COPY common-events ./common-events
COPY translation-service ./translation-service
COPY upload-service/pom.xml ./upload-service/pom.xml
COPY metadata-extraction-service/pom.xml ./metadata-extraction-service/pom.xml
COPY storage-service/pom.xml ./storage-service/pom.xml
COPY notification-service/pom.xml ./notification-service/pom.xml
COPY api-gateway/pom.xml ./api-gateway/pom.xml

RUN mvn install -pl common-events -DskipTests -q
RUN mvn package -pl translation-service -DskipTests -q

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=builder /app/translation-service/target/*.jar app.jar
USER appuser
ENTRYPOINT ["java", \
  "-XX:+UseContainerSupport", \
  "-XX:MaxRAMPercentage=75.0", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "app.jar"]
