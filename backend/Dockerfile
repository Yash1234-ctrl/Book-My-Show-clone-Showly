FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 10001 showly
COPY --from=build /workspace/target/showly-backend-0.0.1-SNAPSHOT.jar app.jar
USER showly
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
