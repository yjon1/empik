FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app
COPY .mvn/ .mvn
COPY mvnw pom.xml ./
RUN ./mvnw dependency:go-offline

COPY src ./src
# Kopiuję też bazę GeoLite by mogła zostać skompilowana i wrzucona do kontenera wynikowego
COPY GeoLite2-Country.mmdb ./GeoLite2-Country.mmdb
RUN ./mvnw clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=builder /app/target/empik-1.0.0.jar app.jar
COPY --from=builder /app/GeoLite2-Country.mmdb ./GeoLite2-Country.mmdb

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
