# React UI -> Spring Boot jar (serves the UI and the API on one port) -> small runtime image
FROM node:20-alpine AS ui
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npx vite build

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml ./
RUN mvn -B -ntp -q dependency:go-offline
COPY backend/ backend/
COPY --from=ui /app/dist frontend/dist
RUN mvn -B -ntp -q package -DskipTests

FROM eclipse-temurin:21-jre
RUN useradd --system app
USER app
COPY --from=build /app/target/pharmapack-qms-*.jar /app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
