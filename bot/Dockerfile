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
# tini: init do contêiner (recolhe os filhos do Chromium e repassa o SIGTERM ao Java; ver #353).
# x11vnc: só no comando login-google, para entrar uma vez na conta Google do robô (#405).
RUN apt-get update \
 && apt-get install -y --no-install-recommends openjdk-21-jre-headless pulseaudio pulseaudio-utils ffmpeg xvfb xauth tini x11vnc \
 && rm -rf /var/lib/apt/lists/* \
 && mkdir -p /app /data/bot/work /data/bot/debug /data/bot/google \
 && chown -R pwuser:pwuser /app /data
WORKDIR /app
COPY --from=build /app/bot.jar bot.jar
COPY entrypoint.sh /app/entrypoint.sh
RUN chmod +x /app/entrypoint.sh
USER pwuser
ENV PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1 \
    JAVA_OPTS="-Xmx384m -XX:+ExitOnOutOfMemoryError" \
    BOT_WORK_DIR=/data/bot/work \
    BOT_DEBUG_DIR=/data/bot/debug \
    BOT_HEARTBEAT_FILE=/tmp/bot-heartbeat
VOLUME ["/data/bot/debug", "/data/bot/google"]
# Saudável enquanto o laço do robô grava o sinal de vida (a API respondeu ou as vagas estão cheias) nos últimos 3 min.
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
  CMD test -n "$(find /tmp/bot-heartbeat -mmin -3 2>/dev/null)" || exit 1
ENTRYPOINT ["/usr/bin/tini", "--", "/app/entrypoint.sh"]
