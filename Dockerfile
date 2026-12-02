# Imagen de Evalúa Concursos para Render (o cualquier servicio con Docker).
# Se arma en tres pasos para que la imagen final sea liviana y no lleve Node ni Maven.

# 1) Frontend: compila React y deja los archivos en src/main/resources/static
FROM node:20-alpine AS frontend
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json frontend/.npmrc ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2) Backend: compila Spring Boot con el frontend ya adentro
FROM maven:3.9.9-eclipse-temurin-21 AS backend
WORKDIR /app
COPY pom.xml ./
RUN mvn -q -B dependency:go-offline
COPY src ./src
COPY --from=frontend /app/src/main/resources/static ./src/main/resources/static
RUN mvn -q -B -DskipTests package && cp target/*.jar app.jar

# 3) Imagen final: solo Java y el .jar, corriendo con un usuario sin permisos de administrador
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S evalua && adduser -S evalua -G evalua
COPY --from=backend /app/app.jar ./app.jar
USER evalua
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s CMD wget -qO- http://localhost:${PORT:-8080}/actuator/health || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
