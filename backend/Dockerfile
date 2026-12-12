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
# /app/data/uploads holds payment QR images (a volume); created here so the volume starts owned by app.
RUN addgroup -S app && adduser -S app -G app && mkdir -p /app/data/uploads && chown -R app:app /app/data
COPY --from=build /app/target/lunchledger-*.jar app.jar
USER app
ENV TZ=Asia/Kathmandu
EXPOSE 9030
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
