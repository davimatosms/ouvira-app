# Componentes de UI da Ouvira

Biblioteca em Python (sem dependências) que devolve trechos de SVG. Quadro de referência: `componentes.svg` (gerado por `gerador.py`).

## Como importar
```python
import sys
sys.path.insert(0, "docs/design/componentes")
import ui

svg = ui.botao(100, 80, "Enviar áudio", "primario", "md", "upload")
# no SVG final: <defs>{ui.defs()}</defs> uma única vez, depois os trechos.
```
Importar não escreve nada em disco. Rode os geradores com `python3 -I`.

## Convenções
- `x, y` = canto superior esquerdo (em `txt`, `y` é a linha de base). Tudo em px, tela de 1440 de largura.
- Ids de camada legíveis em PT-BR; sem `id=` o módulo numera sozinho (`botao-7`). Passe `id="..."` para nomes fixos.
- Gradientes e filtros compartilhados (ids `gBotao`, `gBotaoHover`, `gBotaoPerigo`, `gProgresso`, `gHalo`, `fSombraP`, `fSombra`, `fSombraG`, `fBrilho`) vêm de `ui.defs()`. Não reutilize esses ids em camadas.
- Cores e medidas só via tokens: `ui.COR`, `ui.FALANTES`, `ui.FALANTES_BG`, `ui.RAIO`, `ui.FONTE_TAM`, `ui.ESPACO`, `ui.SOMBRAS`, `ui.ALTURA`.
- A marca é desenhada em vetor, sem imagem: `ui.simbolo` (fala navy + escuta azul), `ui.icone_app` (squircle navy), `ui.marca_icone` (16 px solto, de 32 px em diante squircle) e `ui.ilustracao` (símbolo sobre halo, nos estados vazios).
- Funções com altura variável têm um auxiliar: `turno_h`, `decisao_h`, `bolha_chat_h`; larguras: `botao_larg`, `chip_larg`, `status_larg`, `falante_larg`, `tabs_larg`, `larg_texto`.

## Funções
- Base: `defs`, `txt`, `retangulo`, `circulo`, `caminho`, `grupo`, `sombra`, `divisor`, `scrim`, `quebrar`, `larg_texto`, `simbolo`, `icone_app`, `marca_icone`, `ilustracao`, `icone`, `reiniciar_ids`
- Botões: `botao(x,y,texto,variante,tamanho,icone,estado,w)`, `botao_icone`
- Campos: `campo(x,y,w,rotulo,placeholder,estado,valor,icone,mensagem)`, `busca`
- Seleção: `checkbox`, `radio`, `toggle`, `dropdown`, `tabs`
- Containers: `card`, `modal`, `toast`, `toast_app(x,y,tom,texto,sub,acao)` (toast branco do app: tom `sucesso`, `aviso` ou `erro`), `tooltip`
- Dados: `avatar`, `falante`, `chip`, `status`
- Listas: `item_reuniao`, `item_tarefa`, `item_decisao`, `turno_transcricao`, `bolha_chat`
- Navegação: `menu_lateral`, `barra_topo`
- Progresso e upload: `barra_progresso`, `etapas`, `upload_area`
- Vazios: `estado_vazio(x,y,w,h,titulo,texto,acao,variante)` com `vazio`, `ouvindo` ou `erro`

Ícones (`ui.ICONES`): upload, check, mais, x, busca, compartilhar, lapis, lixeira, microfone, play, chevron, chevron_baixo, menu, sair, engrenagem, cadeado, alerta, info, balao, lista, tarefas, link, relogio, flag, usuario.

## Regras de uso
- Botão primário: no máximo um por área; ação destrutiva usa `perigo` e confirmação em `modal(perigo=True)`.
- Cor de falante: `cor_idx` 0 a 5 na ordem da paleta; do 7º falante em diante a cor repete e ganha anel/ponto interno (já automático).
- Texto pequeno colorido use `primaria_escura`, não `primaria` (contraste).
- Fundo de página `fundo` (#FAF7F2); superfícies brancas com borda `borda` e sombra `p` (cards) ou `g` (modal).
- A ilustração com o símbolo só aparece em estados vazios, processamento, erro e rodapé do link compartilhado; não use como decoração.
- Texto com quebras manuais: use `quebrar` e `\n`; nunca `foreignObject`. Sem links externos: imagens só em base64.
- Para ver o resultado, o `gerador.py` mostra cada componente em uso (um quadro por seção).
