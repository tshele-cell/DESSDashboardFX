FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:copy-dependencies -DoutputDirectory=target/dependency -B
COPY src ./src
RUN rm -f src/main/java/module-info.java && mkdir -p target/classes && javac -d target/classes -cp "target/dependency/*" src/main/java/com/dess/dashboard/DESSWebServer.java

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/classes ./target/classes
COPY --from=build /app/target/dependency ./target/dependency
EXPOSE 8080
CMD ["java", "-cp", "target/classes:target/dependency/*", "com.dess.dashboard.DESSWebServer"]
