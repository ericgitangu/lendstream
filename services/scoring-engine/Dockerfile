FROM clojure:temurin-21-lein AS build
WORKDIR /app
COPY project.clj .
RUN lein deps
COPY src ./src
COPY resources ./resources
RUN lein uberjar

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/uberjar/scoring-engine-0.1.0-standalone.jar app.jar
EXPOSE 3000
ENV PORT=3000
ENV DATABASE_URL=jdbc:postgresql://postgres:5432/scoring_db
ENV DATABASE_USER=nanolend
ENV DATABASE_PASSWORD=nanolend
ENTRYPOINT ["java", "-jar", "app.jar"]
