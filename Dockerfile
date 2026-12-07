# ---- Stage 1: build (Maven + JDK 21) ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---- Stage 2: runtime (somente JRE 21) ----
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home movieflix
COPY --from=build /build/target/movieflix.jar app.jar
USER movieflix
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
