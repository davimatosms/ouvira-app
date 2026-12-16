# syntax=mirror.gcr.io/docker/dockerfile:1
# Imagem do Ouvira Notetaker (Java 21 + Playwright + Chromium + PulseAudio + ffmpeg + Xvfb).
# Multi-arch: linux/arm64 (VM Oracle Ampere A1) e linux/amd64.
#   docker buildx build --platform linux/arm64,linux/amd64 -t ouvira-bot bot/
#
# O jar é independente de arquitetura, então o Maven roda na plataforma de quem builda ($BUILDPLATFORM).
# A imagem final é a oficial do Playwright para Java, que já traz o Chromium da arquitetura de destino
# (a versão da tag PRECISA ser igual à de playwright.version no pom.xml).

FROM --platform=$BUILDPLATFORM mirror.gcr.io/library/eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 ./mvnw -q -B dependency:go-offline
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -q -B package -DskipTests \
 && cp target/bot.jar /app/bot.jar

FROM mcr.microsoft.com/playwright/java:v1.65.2-noble
# openjdk-21: garante o Java 21 mesmo que a imagem base mude de JDK. pulseaudio: sink virtual por sessão.
# xvfb: tela virtual (o Chromium fora do modo headless é menos detectado). ffmpeg: grava o sink em Opus.
RUN apt-get update \
 && apt-get install -y --no-install-recommends openjdk-21-jre-headless pulseaudio pulseaudio-utils ffmpeg xvfb xauth \
 && rm -rf /var/lib/apt/lists/* \
 && mkdir -p /app /data/bot/work /data/bot/debug \
 && chown -R pwuser:pwuser /app /data
WORKDIR /app
COPY --from=build /app/bot.jar bot.jar
COPY entrypoint.sh /app/entrypoint.sh
RUN chmod +x /app/entrypoint.sh
USER pwuser
ENV PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1 \
    JAVA_OPTS="-Xmx384m -XX:+ExitOnOutOfMemoryError" \
    BOT_WORK_DIR=/data/bot/work \
    BOT_DEBUG_DIR=/data/bot/debug
VOLUME ["/data/bot/debug"]
ENTRYPOINT ["/app/entrypoint.sh"]
