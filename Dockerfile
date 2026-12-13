FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /build
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*
RUN curl -I --fail --show-error --location https://www.google.com

FROM eclipse-temurin:21-jre

WORKDIR /app
COPY --from=build /build/target/movieflix.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
