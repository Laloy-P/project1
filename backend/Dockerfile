FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
# Tests need Docker (Testcontainers), so they run outside the image build.
RUN mvn -B -q package -DskipTests

# The Redactor draws its labels ([IBAN]...) with Java2D, which needs a system font.
# This image already ships fontconfig and fonts-dejavu-core: keep them if the base image changes.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/redaction-*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
