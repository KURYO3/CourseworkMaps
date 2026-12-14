FROM gradle:8.9-jdk17 AS build
WORKDIR /app

COPY build.gradle.kts settings.gradle.kts gradle.properties ./
RUN gradle dependencies --no-daemon
COPY src ./src

RUN gradle installDist --no-daemon

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=build /app/build/install/mapapp-server/lib /app/lib
USER appuser

EXPOSE 8080
ENTRYPOINT ["java", "-Xmx512m", "-cp", "/app/lib/*", "ua.kpi.mapapp.server.ApplicationKt"]