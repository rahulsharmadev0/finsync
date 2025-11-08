# Simplified Dockerfile - build locally first, then package in Docker
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Copy the pre-built jar file (build using: mvn clean package -DskipTests)
COPY target/*.jar app.jar

# Expose ports
EXPOSE 8082 9092

# Set environment variables
ENV SPRING_PROFILES_ACTIVE=prod

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]
