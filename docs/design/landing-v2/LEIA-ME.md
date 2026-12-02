# Landing v2 · direções visuais (fase 1)

Página **"Landing v2"** do `docs/design/Ouvira.figcraft`: quatro direções lado a lado, cada uma com quadro de marca
(paleta com contraste conferido, par de fontes, símbolo "Fala e escuta" recolorido, botões), hero e bento no
computador (1440) e no celular (390). O produto aparece de verdade: tela da reunião, resumo, linha do tempo dos
falantes, tarefas e a pílula da extensão no Meet, recriados das telas do app (pág. 08).

| Direção | Ideia | Fontes (Google Fonts) |
|---|---|---|
| A · Céu e navy | claro, céu suave, navy `#0E1A2B`, acento `#2459E8` | Urbanist + Inter |
| B · Ardósia | editorial, ardósia `#56667D`, pedra `#E7E5E0`, esmeralda `#0B6B4F` | Instrument Serif + Geist |
| C · Tinta e papel | ousado, tinta `#0B0B0C`, papel `#FFFFFF`, cobalto `#1F3FD1` | Bricolage Grotesque + Inter |
| D · A + C | céu com nuvens e navy `#0E1A2B` da A; título pesado, cards inclinados flutuando, menu em pílula e card de cor cheia da C; acento `#2459E8` | Bricolage Grotesque 800 + Inter |

## Direção D · A + C
- **Acento:** o quadro de marca compara `#2459E8` e `#1F3FD1` no símbolo e no botão (os dois passam AA com branco: 5,7:1 e 7,8:1).
  O layout usa **`#2459E8`**: o navy é a cor de texto e de ação, e o `#2459E8` fica a 3,0:1 do navy, contra 2,2:1 do `#1F3FD1`.
  Com isso as duas metades do símbolo "Fala e escuta" e o card azul não se confundem com o navy.
- **Só o MVP (v0.1):** sem Perguntar, Compartilhar nem extensão; o menu do app mostra só Reuniões e Conta.
- **Provas, só fatos:** português, até 2 h por reunião (`MeetingPipeline.MAX_DURATION_SEC`), áudio apagado no fim do
  processamento (validado no CI) e envio de qualquer gravação (Meet, Teams, Zoom, celular). Sem números de usuários ou avaliações.
- **Peso pesado no FigCraft:** a fonte variável chegou leve antes. Os títulos usam a família estática
  "Bricolage Grotesque ExtraBold" (`fontes/BricolageGrotesque-ExtraBoldStatic.ttf`, gerada por `fontes/instanciar.py`),
  com a variável como reserva. Instale o TTF antes de renderizar ou importar.

Referências do dono: `docs/referencias/landing-v2/`.

## Regerar
```sh
python3 -I docs/design/landing-v2/gerador.py   # SVGs + relatório de contraste no terminal
```
PNGs: abrir cada SVG de `direcoes/` no Chrome headless no tamanho do SVG (as fontes precisam estar instaladas).
No FigCraft: página nova, `file.import` de `quadro.svg` (a D foi importada sozinha, ao lado do quadro A–C, como "Direção D · A + C").

## Fase 2 · Landing D completa (aprovada)
Quadro **"Landing D · completa (1440, 390, estados, animações, og.png)"** na página "Landing v2", à direita da direção D.
Gerado por `landing_d.py` (reaproveita as peças de `gerador.py`), saída em `landing-d/`:

| Arquivo | O quê |
|---|---|
| `desktop.svg` / `.png` | landing inteira em 1440: topo, fatos, como funciona, recursos, português, privacidade, dúvidas, CTA final e rodapé |
| `mobile.svg` / `.png` | a mesma landing em 390 |
| `estados.svg` / `.png` | botões (navy, azul, contorno), links, menu em pílula (topo × rolado), item do FAQ e formulário da lista de espera (normal, foco, preenchido, carregando, sucesso, erro; sobre o azul e no celular), menu do celular aberto |
| `animacoes.svg` / `.png` | quadro-nota das animações: o quê, como, duração, easing e gatilho |
| `og.svg` / `.png` | prévia de link (`web/public/og.png`, gerada por `docs/design/compartilhamento/gerador.py --og`) |
| `quadro.svg` | os cinco juntos, importado no FigCraft |

Só o MVP (v0.1): sem Perguntar nem Compartilhar; a extensão aparece só como "próxima versão" no FAQ. A faixa de fatos é a da direção D (português, até 2 h, áudio apagado, qualquer gravação).
Código: `web/components/landing/` (tokens únicos do produto em `web/app/globals.css`, animações em `landing.css`). Cores de falante iguais às do app (spk-1..4, sem azul; PR #16); o quadro de exploração "Direção D · A + C" mantém as da época.

```sh
python3 -I docs/design/landing-v2/landing_d.py   # SVGs da fase 2
```
