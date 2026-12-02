# Landing v2 · direções visuais (fase 1)

Página **"Landing v2"** do `docs/design/Ouvira.figcraft`: três direções lado a lado, cada uma com quadro de marca
(paleta com contraste conferido, par de fontes, símbolo "Fala e escuta" recolorido, botões), hero e bento no
computador (1440) e no celular (390). O produto aparece de verdade: tela da reunião, resumo, linha do tempo dos
falantes, tarefas e a pílula da extensão no Meet, recriados das telas do app (pág. 08).

| Direção | Ideia | Fontes (Google Fonts) |
|---|---|---|
| A · Céu e navy | claro, céu suave, navy `#0E1A2B`, acento `#2459E8` | Urbanist + Inter |
| B · Ardósia | editorial, ardósia `#56667D`, pedra `#E7E5E0`, esmeralda `#0B6B4F` | Instrument Serif + Geist |
| C · Tinta e papel | ousado, tinta `#0B0B0C`, papel `#FFFFFF`, cobalto `#1F3FD1` | Bricolage Grotesque + Inter |

Referências do dono: `docs/referencias/landing-v2/`.

## Regerar
```sh
python3 -I docs/design/landing-v2/gerador.py   # SVGs + relatório de contraste no terminal
```
PNGs: abrir cada SVG de `direcoes/` no Chrome headless no tamanho do SVG (as fontes precisam estar instaladas).
No FigCraft: página nova, `file.import` de `quadro.svg`.
