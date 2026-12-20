FROM eclipse-temurin:25-jdk AS builder
WORKDIR /workspace
COPY gradle/wrapper/ gradle/wrapper/
COPY gradlew .
COPY modules/homework-4/ .
RUN chmod +x gradlew && ./gradlew :gateway:bootJar --no-daemon

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=builder /workspace/gateway/build/libs/gateway.jar application.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "application.jar"]
