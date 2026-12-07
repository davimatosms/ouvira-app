#!/bin/sh
# Sobe o PulseAudio (os sinks virtuais de cada sessão nascem dentro dele) e roda o robô numa tela virtual.
set -e

export XDG_RUNTIME_DIR="${XDG_RUNTIME_DIR:-/tmp/runtime-bot}"
mkdir -p "$XDG_RUNTIME_DIR"
chmod 700 "$XDG_RUNTIME_DIR"

pulseaudio --start --exit-idle-time=-1 --log-target=stderr --disallow-exit
# espera o daemon responder antes de aceitar sessões
for i in 1 2 3 4 5 6 7 8 9 10; do
  pactl info >/dev/null 2>&1 && break
  sleep 1
done

# shellcheck disable=SC2086
exec xvfb-run -a -s "-screen 0 1280x720x24" java $JAVA_OPTS -jar /app/bot.jar
