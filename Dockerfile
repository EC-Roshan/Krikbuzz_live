# syntax=docker/dockerfile:1

# Stage 1: Build React + Vite frontend for same-origin serving
FROM node:22-alpine AS frontend-build
WORKDIR /workspace/frontend

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci

COPY frontend/ ./
ENV VITE_API_BASE_URL=
ENV VITE_WS_BASE_URL=
RUN npm run build

# Stage 2: Build Spring Boot application with embedded frontend static assets
FROM maven:3.9.9-eclipse-temurin-21-alpine AS backend-build
WORKDIR /workspace/backend

COPY backend/pom.xml ./
RUN mvn -B -q dependency:go-offline

COPY backend/src ./src
COPY --from=frontend-build /workspace/frontend/dist ./src/main/resources/static
RUN mvn -B -DskipTests package

# Stage 3: Minimal Java 21 JRE runtime tuned for Railway 512 MB container
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S krikbuzz && adduser -S krikbuzz -G krikbuzz \
    && mkdir -p /app/certs \
    && chown -R krikbuzz:krikbuzz /app

COPY --from=backend-build /workspace/backend/target/live-*.jar /app/app.jar
COPY deploy/railway-entrypoint.sh /app/railway-entrypoint.sh
RUN sed -i 's/\r$//' /app/railway-entrypoint.sh && chmod +x /app/railway-entrypoint.sh && chown krikbuzz:krikbuzz /app/app.jar /app/railway-entrypoint.sh

USER krikbuzz
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=5 \
  CMD sh -c 'wget -qO- "http://127.0.0.1:${PORT:-8080}/api/health" || exit 1'

ENTRYPOINT ["/app/railway-entrypoint.sh"]
