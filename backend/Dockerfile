# Stage 1: Build the Spring Boot fat JAR
FROM eclipse-temurin:21-jdk AS builder
WORKDIR /app

# Copy Gradle wrapper and build metadata first to cache dependencies
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew \
    && ./gradlew dependencies --no-daemon || true

# Copy source and build the executable JAR (skip tests here; run tests in CI/locally)
COPY src ./src
RUN ./gradlew bootJar -x test --no-daemon \
    && cp "$(ls build/libs/*.jar | grep -v -- '-plain.jar' | head -n 1)" /app/app.jar

# Stage 2: Minimal Java 21 runtime
FROM eclipse-temurin:21-jre
WORKDIR /app

RUN apt-get update \
    && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends fonts-liberation tzdata \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system appuser && useradd --system --gid appuser appuser \
    && mkdir -p /data/uploads \
    && chown -R appuser:appuser /app /data/uploads

COPY --from=builder --chown=appuser:appuser /app/app.jar /app/app.jar

USER appuser

ENV TZ=Asia/Ho_Chi_Minh \
    SERVER_PORT=8081 \
    UPLOAD_DIR=/data/uploads \
    JAVA_OPTS="-XX:MaxRAMPercentage=70.0 -Duser.timezone=Asia/Ho_Chi_Minh"

EXPOSE 8081

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
