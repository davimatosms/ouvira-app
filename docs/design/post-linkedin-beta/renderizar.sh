#!/bin/sh
# Renderiza o SVG em PNG com o Chrome: SVG inline numa página com a Bricolage ExtraBold estática do repositório.
set -e
D="$(cd "$(dirname "$0")" && pwd)"
F="$D/../landing-v2/fontes/BricolageGrotesque-ExtraBoldStatic.ttf"
T="${TMPDIR:-/tmp}/ouvira-post.html"
{ printf '<style>@font-face{font-family:"Bricolage Grotesque ExtraBold";src:url("file://%s")}html,body{margin:0}svg{display:block}</style>' "$F"; cat "$D/post-4x5-1080x1350.svg"; } > "$T"
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --disable-gpu --hide-scrollbars \
  --virtual-time-budget=3000 --window-size=1080,1350 --screenshot="$D/post-4x5-1080x1350.png" "file://$T" >/dev/null 2>&1
echo "$D/post-4x5-1080x1350.png"

T2="${TMPDIR:-/tmp}/ouvira-post-x.html"
{ printf '<style>@font-face{font-family:"Bricolage Grotesque ExtraBold";src:url("file://%s")}html,body{margin:0}svg{display:block}</style>' "$F"; cat "$D/post-16x9-1600x900.svg"; } > "$T2"
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --disable-gpu --hide-scrollbars \
  --virtual-time-budget=3000 --window-size=1600,900 --screenshot="$D/post-16x9-1600x900.png" "file://$T2" >/dev/null 2>&1
echo "$D/post-16x9-1600x900.png"
