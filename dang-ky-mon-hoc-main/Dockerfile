# Build stage: đóng gói Maven Fat JAR (kèm MySQL Connector/J)
FROM maven:3.9.6-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn clean package -DskipTests

# Run stage: chạy Java 17 JRE siêu nhẹ trên Cloud
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/app.jar app.jar
COPY web ./web
COPY data ./data
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]
