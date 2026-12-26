# One image: the React build is served by Spring Boot, so there is one link and no CORS.
FROM node:22-alpine AS web
WORKDIR /web
COPY frontend/package*.json ./
RUN npm install
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS api
WORKDIR /app
COPY backend/pom.xml ./
COPY backend/src ./src
COPY --from=web /web/dist ./src/main/resources/static
RUN echo '<settings><mirrors><mirror><id>google</id><mirrorOf>central</mirrorOf><url>https://maven-central.storage-download.googleapis.com/maven2/</url></mirror></mirrors></settings>' > /app/settings.xml
RUN mvn -q -s /app/settings.xml -DskipTests package

FROM eclipse-temurin:21-jre
COPY --from=api /app/target/krikbuzz.jar /app.jar
EXPOSE 8080
CMD ["java", "-XX:MaxRAMPercentage=70", "-jar", "/app.jar"]
