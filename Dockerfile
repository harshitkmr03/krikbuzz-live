# ---- Stage 1: Build React + Vite Frontend ----
FROM node:22-alpine AS frontend-build
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm install --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

# ---- Stage 2: Build Spring Boot Backend (with React dist embedded) ----
FROM maven:3.9.9-eclipse-temurin-21-alpine AS backend-build
WORKDIR /app/backend
COPY backend/pom.xml ./
RUN mvn dependency:go-offline -B
COPY backend/src ./src
# Embed built SPA into Spring Boot static resources so ONE URL serves everything
COPY --from=frontend-build /app/frontend/dist ./src/main/resources/static
RUN mvn package -DskipTests -B

# ---- Stage 3: Lean Production Runtime (fits 512MB containers comfortably) ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S krikbuzz && adduser -S krikbuzz -G krikbuzz && mkdir -p /app/data && chown -R krikbuzz:krikbuzz /app
COPY --from=backend-build /app/backend/target/krikbuzz-live-1.0.0.jar app.jar
USER krikbuzz

ENV PORT=8080 \
    JAVA_OPTS="-XX:MaxRAMPercentage=70.0 -XX:+UseSerialGC -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=25s --retries=3 \
  CMD wget -qO- http://localhost:${PORT}/api/health | grep -q '"ok"' || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
