# Stage 1: Build the application using Maven and JDK 21
FROM maven:3.9.6-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
# Build the app without running tests to speed up the process
RUN mvn clean package -DskipTests

# Stage 2: Create a lightweight runtime image
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
# Copy the compiled JAR file from the build stage
COPY --from=build /app/target/*.jar app.jar
# Expose the default port
EXPOSE 8080
# Run the Spring Boot application (dynamically mapping Render's PORT environment variable)
ENTRYPOINT ["sh", "-c", "java -Dserver.port=${PORT:=8080} -jar app.jar"]
