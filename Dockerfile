# Etapa 1: Construcción reproducible con Maven Wrapper y Java 21
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline
COPY src/ src/
RUN ./mvnw -B clean package -DskipTests

# Etapa 2: Runtime JRE mínimo sin privilegios root
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup \
    && mkdir -p /var/app/storage /run/certs \
    && chown -R appuser:appgroup /app /var/app/storage /run/certs
COPY --from=build /app/target/*.jar app.jar
USER appuser
EXPOSE 8080
ENV SERVER_PORT=8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
