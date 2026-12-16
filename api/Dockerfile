# syntax=mirror.gcr.io/docker/dockerfile:1
# Imagem da API (Java 21). Multi-arch: linux/arm64 (VM Oracle Ampere A1) e linux/amd64.
#   docker buildx build --platform linux/arm64,linux/amd64 -t ouvira-api api/
#
# O jar é independente de arquitetura, então o Maven roda na plataforma de quem builda
# ($BUILDPLATFORM): no GitHub Actions (x86) só o estágio final passa pelo QEMU.

FROM --platform=$BUILDPLATFORM mirror.gcr.io/library/eclipse-temurin:21-jdk AS build
WORKDIR /app
# Sem unzip o mvnw ignora o zip do distributionUrl e baixa o .tar.gz.
RUN apt-get update && apt-get install -y --no-install-recommends unzip \
 && rm -rf /var/lib/apt/lists/*
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 ./mvnw -q -B dependency:go-offline
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -q -B package -DskipTests \
 && cp target/api-*.jar /app/app.jar

# Jars e modelos do sherpa-onnx (v2.0.3, ver spikes/diarizacao/RESULTADO.md). Só baixa arquivos,
# então também roda em $BUILDPLATFORM; o jar nativo é escolhido pela arquitetura de destino.
FROM --platform=$BUILDPLATFORM mirror.gcr.io/library/ubuntu:24.04 AS sherpa
ARG SHERPA_VERSION=2.0.3
ARG TARGETARCH
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates bzip2 \
 && rm -rf /var/lib/apt/lists/*
WORKDIR /opt/sherpa
ENV R=https://github.com/k2-fsa/sherpa-onnx/releases/download
RUN case "$TARGETARCH" in \
      arm64) NATIVE=linux-aarch64 ;; \
      amd64) NATIVE=linux-x64 ;; \
      *) echo "arquitetura sem suporte: $TARGETARCH" >&2; exit 1 ;; \
    esac \
 && mkdir libs models \
 && curl -fsSL -o libs/sherpa-onnx-jvm-${SHERPA_VERSION}.jar $R/v${SHERPA_VERSION}/sherpa-onnx-jvm-${SHERPA_VERSION}.jar \
 && curl -fsSL -o libs/sherpa-onnx-native-lib-${NATIVE}-${SHERPA_VERSION}.jar \
      $R/v${SHERPA_VERSION}/sherpa-onnx-native-lib-${NATIVE}-${SHERPA_VERSION}.jar \
 && curl -fsSL $R/speaker-segmentation-models/sherpa-onnx-pyannote-segmentation-3-0.tar.bz2 | tar xjf - -C models \
 && curl -fsSL -o models/3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx \
      $R/speaker-recongition-models/3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx

# Modelo de embeddings do Perguntar (RAG): paraphrase-multilingual-MiniLM-L12-v2 em ONNX, 384 dimensões.
# Revisão fixa no Hugging Face e sha256 conferido. Só liga com OUVIRA_EMBEDDING_ENABLED=true.
FROM --platform=$BUILDPLATFORM mirror.gcr.io/library/ubuntu:24.04 AS embeddings
ARG EMBEDDING_REPO=sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2
ARG EMBEDDING_REVISION=e8f8c211226b894fcb81acc59f3b34ba3efd5f42
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates \
 && rm -rf /var/lib/apt/lists/*
WORKDIR /opt/embeddings
RUN H=https://huggingface.co/${EMBEDDING_REPO}/resolve/${EMBEDDING_REVISION} \
 && curl -fsSL --retry 3 -o model.onnx $H/onnx/model.onnx \
 && curl -fsSL --retry 3 -o tokenizer.json $H/tokenizer.json \
 && printf '%s  %s\n' \
      10f7a088420252b26caf819236ca2c9d2987afd0fc06fec7553b542a5655a05a model.onnx \
      2c3387be76557bd40970cec13153b3bbf80407865484b209e655e5e4729076b8 tokenizer.json \
    | sha256sum -c -

# eclipse-temurin:21-jre é Ubuntu (glibc); o sherpa-onnx não roda em Alpine (musl).
# ffmpeg/ffprobe: etapa PREPARE. curl: healthcheck do docker-compose.
FROM mirror.gcr.io/library/eclipse-temurin:21-jre
WORKDIR /app
RUN apt-get update \
 && apt-get install -y --no-install-recommends ffmpeg curl \
 && rm -rf /var/lib/apt/lists/* \
 && useradd --system --uid 10001 --home-dir /app ouvira \
 && mkdir -p /data/audio && chown -R ouvira:ouvira /data
COPY --from=sherpa /opt/sherpa /opt/sherpa
COPY --from=embeddings /opt/embeddings /opt/embeddings
COPY --from=build /app/app.jar app.jar
USER ouvira
EXPOSE 8080
VOLUME ["/data/audio"]
ENV JAVA_OPTS="-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError" \
    AUDIO_DIR=/data/audio \
    OUVIRA_AUDIO_FFMPEG_ENABLED=true \
    OUVIRA_DIARIZATION_ENABLED=true \
    OUVIRA_DIARIZATION_MODELS_DIR=/opt/sherpa/models \
    OUVIRA_DIARIZATION_LIBS_DIR=/opt/sherpa/libs \
    OUVIRA_EMBEDDING_MODELS_DIR=/opt/embeddings
HEALTHCHECK --interval=30s --timeout=5s --start-period=120s --retries=3 \
  CMD curl -fsS http://localhost:8080/actuator/health/readiness || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
