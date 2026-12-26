# Stage 1: Build
FROM maven:3.9.11-eclipse-temurin-25 AS builder
WORKDIR /app
COPY pom.xml .
COPY src ./src
# Cache dependencies and fall back to the Google-hosted Maven Central mirror on throttling.
RUN --mount=type=cache,target=/root/.m2 \
    set -eu; \
    printf '%s\n' '<settings><mirrors><mirror><id>google-central</id><name>Google Maven Central mirror</name><url>https://maven-central.storage-download.googleapis.com/maven2/</url><mirrorOf>central</mirrorOf></mirror></mirrors></settings>' > /tmp/maven-mirror.xml; \
    attempt=1; \
    while :; do \
      if [ "$attempt" -eq 1 ]; then set --; else set -- -s /tmp/maven-mirror.xml; fi; \
      if mvn -B -U -Dmaven.wagon.http.retryHandler.count=5 "$@" clean package -Dmaven.test.skip=true > /tmp/maven-build.log 2>&1; then \
        cat /tmp/maven-build.log; break; \
      fi; \
      cat /tmp/maven-build.log; \
      if ! grep -q '429\|Too Many Requests' /tmp/maven-build.log || [ "$attempt" -ge 3 ]; then exit 1; fi; \
      attempt=$((attempt + 1)); sleep $((attempt * 10)); \
    done

# Stage 2: Runtime
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
COPY --from=builder /app/target/kurali-bazaar-api-1.0.0-SNAPSHOT.jar app.jar

# Render injects PORT at runtime; 10000 is the local/default container port.
EXPOSE 10000
ENV PORT=10000
ENTRYPOINT ["java", "-jar", "app.jar"]
