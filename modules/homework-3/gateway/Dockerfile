FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY . .
RUN ./gradlew :modules:homework-3:gateway:bootJar --no-daemon

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /src/modules/homework-3/gateway/build/libs/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]