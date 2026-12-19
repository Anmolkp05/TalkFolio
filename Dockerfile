# syntax=docker/dockerfile:1
# ============================================================================
#  TalkFolio container image.
#
#  Two stages ("multi-stage build"):
#    1. build : a big image with Maven + JDK that compiles the app into a jar
#    2. run   : a small image with only a Java runtime (JRE) and the app
#  The final image doesn't contain Maven, the JDK or the source code, so it is
#  smaller, starts faster and gives attackers less to work with.
# ============================================================================

# ---------- Stage 1: build ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Copy pom.xml first and download dependencies. Docker caches each step, so
# as long as pom.xml doesn't change, rebuilds skip this slow download.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# Now the source code (changes often, so it comes after the cached step).
# Tests are skipped here because they need Docker (Testcontainers); they run
# in GitHub Actions on every push instead.
COPY src ./src
RUN mvn -B -q package -DskipTests

# Split the jar into layers (libraries / app code) so a code change only
# replaces the small app layer, not all ~100 MB of libraries.
RUN java -Djarmode=tools -jar target/talkfolio-*.jar extract --layers --launcher --destination extracted

# ---------- Stage 2: run ----------
FROM eclipse-temurin:21-jre-alpine

# Run as a normal user, not root: if someone ever broke into the app,
# they couldn't change system files inside the container.
RUN addgroup -S talkfolio && adduser -S talkfolio -G talkfolio
WORKDIR /app

# App files stay owned by root and read-only for the app user, so even a
# compromised app could not modify its own code.
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER talkfolio

# Production settings (application-prod.properties) are switched on here.
ENV SPRING_PROFILES_ACTIVE=prod

# JVM tuned for Render's free plan (512 MB RAM, 0.1 CPU):
#   MaxRAMPercentage=60     heap = 60% of the container's memory, the rest is left
#                           for class metadata, threads and the JIT
#   UseSerialGC             the simplest garbage collector, lowest memory use
#   TieredStopAtLevel=1     quicker JIT: faster startup on a tiny CPU
#   Xss512k                 smaller thread stacks
#   ExitOnOutOfMemoryError  crash cleanly so Render restarts us, instead of limping
ENV JAVA_OPTS="-XX:MaxRAMPercentage=60 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k -XX:+ExitOnOutOfMemoryError"

EXPOSE 8080

# Lets `docker ps` show healthy/unhealthy. Uses the liveness check (no database).
HEALTHCHECK --interval=30s --timeout=5s --start-period=180s --retries=3 \
  CMD wget -qO- "http://localhost:${PORT:-8080}/actuator/health/liveness" || exit 1

# "exec" replaces the shell with Java, so Java receives Render's stop signal
# and can shut down gracefully.
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
