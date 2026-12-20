FROM eclipse-temurin:25-jdk AS builder
WORKDIR /workspace
COPY gradle/wrapper/ gradle/wrapper/
COPY gradlew .
COPY modules/homework-4/ .
RUN chmod +x gradlew && ./gradlew :payments-service:bootJar --no-daemon

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=builder /workspace/payments-service/build/libs/payments-service.jar application.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "application.jar"]
