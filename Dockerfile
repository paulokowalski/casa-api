FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp clean package -DskipTests

FROM eclipse-temurin:25-jre-noble
RUN useradd --system --uid 10001 --no-create-home --shell /usr/sbin/nologin casa \
    && install -d -o casa -g casa /var/log/casa-api
WORKDIR /app

ARG JAR_FILE=/build/target/*.jar
ARG SPRING_PROFILE=prod

ENV SPRING_PROFILES_ACTIVE=${SPRING_PROFILE}
ENV TZ=America/Sao_Paulo

COPY --from=build ${JAR_FILE} app.jar

USER 10001

EXPOSE 8080

ENTRYPOINT ["java", \
    "-XX:+UseG1GC", \
    "-XX:MaxGCPauseMillis=100", \
    "-XX:+UseStringDeduplication", \
    "-Xmx512m", \
    "-Xms256m", \
    "-jar", \
    "app.jar" \
]

LABEL maintainer="Paulo Kowalski" \
      description="Casa API - Gerenciamento de despesas domésticas"
