# Stage 1: build the jar with the full JDK.
FROM eclipse-temurin:21-jdk-noble AS build
WORKDIR /src
# Dependencies first: this layer is reused until pom.xml changes, so most builds skip the downloads.
COPY mvnw pom.xml ./
COPY .mvn .mvn
# The Maven download sometimes fails on shared build servers, so try more than once.
RUN for wait in 5 15 30 60; do ./mvnw -v && exit 0; sleep $wait; done; ./mvnw -v
RUN ./mvnw -B -q dependency:go-offline
COPY src src
# CI has already run the tests.
RUN ./mvnw -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/echo-api-*.jar extract --destination app \
    && mv app/echo-api-*.jar app/echo.jar

# Stage 2: only the Java runtime and the app. No source code or build tools end up online.
FROM eclipse-temurin:21-jre-noble
WORKDIR /app
RUN useradd --system echo
COPY --from=build /src/app ./
USER echo
# Fits in 512 MB: a small heap, small thread stacks, and the garbage collector with the least overhead.
ENV JAVA_TOOL_OPTIONS="-XX:+UseSerialGC -Xmx200m -Xss512k -XX:TieredStopAtLevel=1"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "echo.jar"]
