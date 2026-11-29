#!/usr/bin/env bash
# Matriz de testes. Requer: ./baixar-modelos.sh, javac -d out src/*.java
cd "$(dirname "$0")"
CP="libs/sherpa-onnx-jvm-2.0.3.jar:libs/sherpa-onnx-native-lib-osx-aarch64-2.0.3.jar"
W=${1:-audio/reuniao.wav}; G=${2:-audio/gabarito.tsv}
for emb in 3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced 3dspeaker_speech_eres2net_sv_en_voxceleb_16k wespeaker_en_voxceleb_resnet34_LM nemo_en_titanet_small; do
 for cfg in "3 0.5" "-1 0.5" "-1 0.7" "-1 0.3"; do
  for th in 1 2; do
   set -- $cfg
   /usr/bin/time -l java -cp out:$CP Diarizar $W $G models/$emb.onnx $th $1 $2 2>/tmp/dz_err | grep '^emb=' | tr '\n' ' '
   grep "maximum resident" /tmp/dz_err | awk '{printf "rssMax=%dMB\n",$1/1048576}'
  done
 done
done
