FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build

COPY pom.xml ./
COPY src/main/ src/main/
RUN mvn -B -Papi -Dmaven.test.skip=true package

FROM eclipse-temurin:25-jre-noble
WORKDIR /app
COPY --from=build /build/target/api/sistema-de-banco-1.0.0.jar app.jar
ENV SPRING_PROFILES_ACTIVE=deploy
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
