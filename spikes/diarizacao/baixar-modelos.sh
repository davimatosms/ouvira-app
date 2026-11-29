#!/usr/bin/env bash
# Baixa modelos oficiais do k2-fsa/sherpa-onnx (releases) e as libs Java/JNI.
set -euo pipefail
cd "$(dirname "$0")"
V=2.0.3
R=https://github.com/k2-fsa/sherpa-onnx/releases/download
mkdir -p models libs
[ -f libs/sherpa-onnx-jvm-$V.jar ] || for f in sherpa-onnx-jvm-$V.jar sherpa-onnx-native-lib-osx-aarch64-$V.jar sherpa-onnx-native-lib-linux-aarch64-$V.jar; do curl -fL -o libs/$f $R/v$V/$f; done
if [ ! -d models/sherpa-onnx-pyannote-segmentation-3-0 ]; then
  curl -fL $R/speaker-segmentation-models/sherpa-onnx-pyannote-segmentation-3-0.tar.bz2 | tar xjf - -C models
fi
for m in 3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx 3dspeaker_speech_eres2net_sv_en_voxceleb_16k.onnx wespeaker_en_voxceleb_resnet34_LM.onnx nemo_en_titanet_small.onnx; do
  [ -f models/$m ] || curl -fL -o models/$m $R/speaker-recongition-models/$m
done
ls -la models
