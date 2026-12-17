#!/bin/sh
# Sobe o PulseAudio (os sinks virtuais de cada sessão nascem dentro dele), uma tela virtual (Xvfb) e o robô.
# O init do contêiner é o tini (ver Dockerfile): ele recolhe os processos filhos e repassa os sinais.
# Não usamos o xvfb-run: ele espera um sinal do Xvfb que se perdia no contêiner e o Java nunca subia (#353).
set -e

export XDG_RUNTIME_DIR="${XDG_RUNTIME_DIR:-/tmp/runtime-bot}"
mkdir -p "$XDG_RUNTIME_DIR"
chmod 700 "$XDG_RUNTIME_DIR"

# Num "docker restart" o /tmp do contêiner continua lá, com o pid e o socket do PulseAudio de antes. O pid velho
# pode ser o de outro processo vivo, e aí o "pulseaudio --start" acha que já está rodando e não sobe (sessão 9 de 17/12).
# Nada do PulseAudio roda antes deste script, então só apagar basta (matar pelo pid velho poderia derrubar outro processo).
rm -rf "$XDG_RUNTIME_DIR/pulse" "${HOME:-/tmp}"/.config/pulse/*-runtime 2>/dev/null || true
pulseaudio --start --exit-idle-time=-1 --log-target=stderr --disallow-exit
# espera o daemon responder antes de aceitar sessões
for i in 1 2 3 4 5 6 7 8 9 10; do
  pactl info >/dev/null 2>&1 && break
  sleep 1
done
if ! pactl info >/dev/null 2>&1; then
  echo "PulseAudio não respondeu em 10 s; o robô não grava sem ele" >&2
  exit 1
fi

# Tela virtual. Num reinício o /tmp do contêiner continua lá: apaga a trava e o socket que sobraram.
DISPLAY_NUM="${BOT_DISPLAY_NUM:-99}"
rm -f "/tmp/.X${DISPLAY_NUM}-lock" "/tmp/.X11-unix/X${DISPLAY_NUM}"
# A saída do Xvfb (avisos do teclado virtual) vai para um arquivo, para não esconder os logs do robô.
Xvfb ":${DISPLAY_NUM}" -screen 0 1280x720x24 -nolisten tcp >/tmp/xvfb.log 2>&1 &
for i in $(seq 1 50); do
  [ -S "/tmp/.X11-unix/X${DISPLAY_NUM}" ] && break
  sleep 0.2
done
if [ ! -S "/tmp/.X11-unix/X${DISPLAY_NUM}" ]; then
  echo "Xvfb não subiu em 10 s na tela :${DISPLAY_NUM}" >&2
  cat /tmp/xvfb.log >&2 || true
  exit 1
fi
export DISPLAY=":${DISPLAY_NUM}"

# Login da conta Google do robô (#405): mostra a tela virtual por VNC, com senha de uso único, e abre o navegador.
# Rode com a porta presa ao 127.0.0.1 da VPS e abra por túnel SSH (passo a passo em docs/deploy.md).
if [ "${1:-}" = "login-google" ]; then
  VNC_PASS="$(tr -dc 'A-Za-z0-9' </dev/urandom | head -c 8)"
  x11vnc -display "$DISPLAY" -rfbport 5900 -passwd "$VNC_PASS" -forever -shared -quiet >/tmp/x11vnc.log 2>&1 &
  echo "Tela do robô no VNC, porta 5900. Senha desta vez: ${VNC_PASS}" >&2
  # shellcheck disable=SC2086
  exec java $JAVA_OPTS -jar /app/bot.jar login-google
fi

echo "Tela virtual pronta em ${DISPLAY}; iniciando o robô" >&2

# shellcheck disable=SC2086
exec java $JAVA_OPTS -jar /app/bot.jar
