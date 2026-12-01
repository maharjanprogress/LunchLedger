# ---- build ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -q package -DskipTests

# ---- run ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /app/target/mail-service-*.jar app.jar
USER app
ENV TZ=Asia/Kathmandu
# No ports: the service only reads from Kafka and calls the Resend API.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
