# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -q dependency:go-offline
COPY src src
RUN ./mvnw -q package -DskipTests

# Jars e modelos do sherpa-onnx (v2.0.3, ver spikes/diarizacao/RESULTADO.md). Só o nativo linux-aarch64
# entra na imagem; para buildar em x86 troque por sherpa-onnx-native-lib-linux-x64.
FROM ubuntu:24.04 AS sherpa
ARG SHERPA_VERSION=2.0.3
ARG NATIVE=linux-aarch64
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates bzip2 && rm -rf /var/lib/apt/lists/*
WORKDIR /opt/sherpa
ENV R=https://github.com/k2-fsa/sherpa-onnx/releases/download
RUN mkdir libs models \
 && curl -fL -o libs/sherpa-onnx-jvm-${SHERPA_VERSION}.jar $R/v${SHERPA_VERSION}/sherpa-onnx-jvm-${SHERPA_VERSION}.jar \
 && curl -fL -o libs/sherpa-onnx-native-lib-${NATIVE}-${SHERPA_VERSION}.jar $R/v${SHERPA_VERSION}/sherpa-onnx-native-lib-${NATIVE}-${SHERPA_VERSION}.jar \
 && curl -fL $R/speaker-segmentation-models/sherpa-onnx-pyannote-segmentation-3-0.tar.bz2 | tar xjf - -C models \
 && curl -fL -o models/3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx \
      $R/speaker-recongition-models/3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx

# eclipse-temurin:21-jre é Ubuntu (glibc); o sherpa-onnx não roda em Alpine.
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends ffmpeg && rm -rf /var/lib/apt/lists/* \
 && useradd --system --uid 10001 ouvira
COPY --from=sherpa /opt/sherpa /opt/sherpa
COPY --from=build /app/target/api-*.jar app.jar
USER ouvira
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=60" \
    OUVIRA_AUDIO_FFMPEG_ENABLED=true \
    OUVIRA_DIARIZATION_ENABLED=true \
    OUVIRA_DIARIZATION_MODELS_DIR=/opt/sherpa/models \
    OUVIRA_DIARIZATION_LIBS_DIR=/opt/sherpa/libs
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
