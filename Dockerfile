FROM maven:3.9.9-eclipse-temurin-21 AS build

WORKDIR /src

COPY pom.xml ./
COPY Common ./Common
COPY Controllers ./Controllers
COPY DNS ./DNS
COPY DTOs ./DTOs
COPY Middleware ./Middleware
COPY Requests ./Requests
COPY Responses ./Responses
COPY Server ./Server
COPY Services ./Services

RUN mvn -B package dependency:copy-dependencies \
    -DincludeScope=runtime \
    -DoutputDirectory=target/dependency \
    && mkdir -p target/dependency

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /src/target/classes ./classes
COPY --from=build /src/target/dependency ./lib
COPY server.env.example ./server.env.example

EXPOSE 8083 9101 9102 9103

ENTRYPOINT ["java", "-cp", "/app/classes:/app/lib/*"]
CMD ["Middleware.MiddlewareServer"]
