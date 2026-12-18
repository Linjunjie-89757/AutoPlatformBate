ARG MAVEN_IMAGE=maven:3.9.9-eclipse-temurin-21
ARG JRE_IMAGE=eclipse-temurin:21-jre-jammy
FROM ${MAVEN_IMAGE} AS build

WORKDIR /workspace/server
COPY server/pom.xml ./pom.xml
COPY server/src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests package \
    && mkdir /opt/playwright \
    && cd /opt/playwright \
    && jar xf /workspace/server/target/auto-platform-0.0.1-SNAPSHOT.jar BOOT-INF/lib

FROM ${JRE_IMAGE}

ENV PLAYWRIGHT_BROWSERS_PATH=/ms-playwright
RUN --mount=type=bind,from=build,source=/opt/playwright/BOOT-INF/lib,target=/opt/playwright \
    java -cp '/opt/playwright/*' com.microsoft.playwright.CLI install --with-deps chromium \
    && chmod -R a+rX /ms-playwright \
    && rm -rf /var/lib/apt/lists/*

ENV PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 10001 app \
    && useradd --system --uid 10001 --gid app --home-dir /app --shell /usr/sbin/nologin app \
    && mkdir -p /app/data /app/release/local-runner \
    && chown -R app:app /app

WORKDIR /app
COPY --from=build --chown=app:app /workspace/server/target/auto-platform-0.0.1-SNAPSHOT.jar /app/app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
