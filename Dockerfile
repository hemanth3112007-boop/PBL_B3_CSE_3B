# ---------- Stage 1: build the React frontend ----------
FROM node:20-alpine AS frontend
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --legacy-peer-deps
COPY frontend/ ./
RUN npm run build

# ---------- Stage 2: build the Spring Boot JAR ----------
FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /app
COPY pom.xml ./
RUN mvn -q dependency:go-offline
COPY src ./src
# Same as run-app.bat: drop old hashed bundles, then sync the fresh frontend build into static/
RUN rm -f src/main/resources/static/assets/*.js src/main/resources/static/assets/*.css
COPY --from=frontend /app/frontend/dist/ ./src/main/resources/static/
RUN mvn -q package -DskipTests

# ---------- Stage 3: slim runtime image ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=backend /app/target/skillloop-backend-0.0.1-SNAPSHOT.jar app.jar
ENV SPRING_PROFILES_ACTIVE=postgres
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
  CMD wget -qO- "http://localhost:${PORT:-8080}/actuator/health" | grep -q '"status":"UP"' || exit 1
# Most hosts inject $PORT; application.properties already reads server.port=${PORT:8080}
ENTRYPOINT ["sh", "-c", "java -XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1 -jar app.jar"]
