#!/usr/bin/env bash
# Matriz de desempenho (5/30/60 min x 1/2/4 threads), pelo spike (Diarizar) e pelo api/ (BenchApi).
# Requer: ./baixar-modelos.sh; javac -cp libs/sherpa-onnx-jvm-2.0.3.jar -d out src/*.java;
#         (cd ../../api && ./mvnw -q -DskipTests compile); javac -cp ../../api/target/classes:out -d out-api src-api/BenchApi.java
#         java -cp out GerarLongo 61 longo/60min; java -cp out Cortar longo/60min 5 longo/5min; java -cp out Cortar longo/60min 30 longo/30min
# Uso: ./rodar-carga.sh [xmx] [duracoes] [threads]   ex.: ./rodar-carga.sh 1g "5min 30min 60min" "1 2 4"
cd "$(dirname "$0")"
XMX=${1:-1g}; DURS=${2:-"5min 30min 60min"}; THS=${3:-"1 2 4"}
NAT=$( [ "$(uname)" = Darwin ] && echo osx-aarch64 || echo linux-aarch64 )
CP="libs/sherpa-onnx-jvm-2.0.3.jar:libs/sherpa-onnx-native-lib-$NAT-2.0.3.jar"
EMB=models/3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx
TIME="/usr/bin/time -l"; [ "$(uname)" = Darwin ] || TIME="/usr/bin/time -v"
mede() { # imprime rss e cpu% a partir do arquivo do time
  if [ "$(uname)" = Darwin ]; then
    awk '/real/{r=$1;u=$3;s=$5} /maximum resident/{m=$1} END{printf " | real=%.1fs cpu=%.0f%% rssMax=%dMB\n", r, 100*(u+s)/r, m/1048576}' "$1"
  else
    awk -F': ' '/Elapsed/{n=split($2,t,":"); r=(n==3)?t[1]*3600+t[2]*60+t[3]:t[1]*60+t[2]} /User time/{u=$2} /System time/{s=$2} /Maximum resident/{m=$2} END{printf " | real=%.1fs cpu=%.0f%% rssMax=%dMB\n", r, 100*(u+s)/r, m/1024}' "$1"
  fi
}
E=$(mktemp)
for d in $DURS; do for th in $THS; do
  printf "spike %s xmx=%s " "$d" "$XMX"
  $TIME java -Xmx$XMX -cp out:$CP Diarizar longo/$d/reuniao.wav longo/$d/gabarito.tsv $EMB $th -1 0.5 2>"$E" | grep '^emb=' | tr -d '\n'; mede "$E"
  printf "%s xmx=%s " "$d" "$XMX"
  $TIME java -Xmx$XMX -cp out-api:out:../../api/target/classes BenchApi longo/$d/reuniao.wav longo/$d/gabarito.tsv models libs $th 2>"$E" | grep '^api' | tr -d '\n'; mede "$E"
  grep -m1 -i "OutOfMemory" "$E"
done; done
rm -f "$E"
