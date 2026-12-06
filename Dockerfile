# Stage 1: compile the app into a runnable jar
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app

# copy just the wrapper + pom first so Docker can cache the downloaded
# dependencies as a separate layer (only re-downloads when pom.xml changes)
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw
RUN ./mvnw -B dependency:go-offline

COPY src ./src
RUN ./mvnw -B package -DskipTests

# Stage 2: copy only the built jar into a small runtime image
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/target/krc-pos-backend-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
