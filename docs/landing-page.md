# Landing page da Ouvira: plano

Status: design v1 pronto (28/11/2026). No FigCraft (`design/Ouvira.figcraft`): "01 · Landing page" (desktop, 1440 px) e "02 · Landing mobile" (390 px). Fontes: `design/landing/gerador.py` e `gerador_mobile.py`. Código: ainda não começou.

## Objetivo
Uma página que explique a Ouvira em 5 segundos e leve a pessoa a **entrar no beta grátis**. A capacidade é limitada (~8 h de áudio por dia somando todos, pela cota da Groq), então o CTA é de **beta com vagas**, não "assine já".

- **Público:** quem passa o dia em reunião e precisa lembrar o que foi decidido (líderes de time, PMs, consultores, recrutadores, professores), em português.
- **Tom:** humano, leve, brasileiro. Frases curtas. Nada de "revolucionário" ou "IA de última geração".
- **Idioma:** PT-BR.

## Referências
- `referencias/landing-referencia-1-quso.png`: hero claro com grade de pontinhos, título grande centralizado com uma parte colorida, cards de interface flutuando em volta, ícones das plataformas e prova social perto do CTA.
- `referencias/landing-referencia-2-linkedin.png`: menu em pílula flutuante, gradiente suave no fundo, CTA com brilho, seção **antes → depois** com cards e números.

O que pegar: o ar limpo e claro, cards flutuantes mostrando o produto de verdade e o antes/depois. O que trocar: o azul e o roxo pela paleta terracota sobre off-white (seção 7 de `ouvira.md`). Sem personagem: a marca é o símbolo abstrato "Fala e escuta".

## Identidade aplicada
- **Fundo:** `#FAF7F2` com grade de pontinhos `#E7E1D8`. Cards brancos com borda `#E7E1D8` e sombra macia.
- **Primária:** `#C2410C` (botões e a palavra de destaque do título). Use `#9A3412` para texto pequeno colorido.
- **Texto:** `#1C1917` e secundário `#57534E`. Sucesso: `#15803D`.
- **Cores dos falantes** nas transcrições de exemplo: `#C2410C`, `#0F766E`, `#7C3AED`, `#B45309`, `#2563EB`, `#BE185D`.
- **Logo:** `icone/marca/ouvira-logo-terracota.svg` (símbolo "Fala e escuta" + nome "Ouvira").
- **Fonte:** Inter, ou outra sans geométrica gratuita (Plus Jakarta Sans, Manrope). Título em peso 700-800 com letter-spacing levemente negativo.
- **Marca:** sem mascote (descartado em 01/12/2026). O símbolo "Fala e escuta" aparece no cabeçalho, no rodapé e no CTA final.

## Estrutura (de cima para baixo)

1. **Menu em pílula flutuante:** logo + "Ouvira" | Como funciona · Recursos · Privacidade · Dúvidas | botão "Entrar na lista" (rola até o formulário).
2. **Hero**
   - Selo pequeno: "Beta gratuito · vagas limitadas"
   - Título (2 linhas): **"A reunião acabou. / O resumo já está pronto."**, com "resumo" ou a segunda linha em terracota.
   - Subtítulo: "Transcrição em português com quem falou o quê, resumo, decisões e tarefas. Sem bot entrando na sua call."
   - CTA: campo de e-mail + botão "Entrar na lista" (terracota, com brilho suave) e, abaixo, "Sem cartão de crédito. Avisamos quando sua vaga abrir."
   - Cards flutuando em volta, mostrando o produto:
     - trecho de transcrição com falantes coloridos ("Ana · 00:12:04 · Fechamos o lançamento pra dia 15?");
     - card "Decisões" (2 itens com ✓);
     - card "Tarefas" ("Marcos · revisar contrato · sex");
     - card de upload ("reuniao-planejamento.m4a · processando…" com barra de progresso);
     - chips das plataformas: Google Meet, Teams, Zoom, arquivo de áudio.
   - Fundo: grade de pontinhos com linhas pontilhadas saindo do centro, como na referência 1.
3. **Antes → depois** (como na referência 2)
   - Antes: "1 h de reunião", com uma onda de áudio longa e caótica e anotações soltas ("quem ia fazer isso mesmo?").
   - Depois: "2 min de leitura", um card de resumo limpo com Resumo, Decisões e Tarefas.
   - Uma seta curva entre os dois.
4. **Como funciona** (3 passos)
   1. Grave ou envie: extensão do Chrome no Meet/Teams, ou upload do arquivo.
   2. A Ouvira escuta: transcreve em PT-BR e separa quem falou.
   3. Receba o resumo: decisões e tarefas prontas, com aviso por e-mail.
5. **Recursos** (grade de cards)
   - Quem falou o quê (diarização) · Resumo, decisões e tarefas · Pergunte às suas reuniões ("o que decidimos sobre o prazo?", com citação do trecho) · Link pra compartilhar o resumo com quem não tem conta · Modelos por tipo de reunião (daily, 1:1, entrevista, aula, cliente).
6. **Feita para o português:** sotaques, gírias, termos de trabalho. Bloco curto, com exemplo de transcrição bem-feita.
7. **Privacidade:** o áudio fica guardado na sua conta por 1 ano (`AUDIO_RETENTION_DAYS`), você ouve de novo e apaga quando quiser · seus dados ficam só no seu perfil · nada treina IA sem o aceite opcional, desligado por padrão · LGPD. Ícone de cadeado e tom tranquilo.
8. **Dúvidas (FAQ):** É de graça? · Precisa de bot na reunião? · Funciona com Zoom? · Quanto tempo leva? · Meus dados estão seguros? · Preciso avisar os participantes? (sim, e a Ouvira oferece uma mensagem pronta).
9. **CTA final:** o símbolo da marca + "Sua próxima reunião merece um resumo." + campo de e-mail e botão "Entrar na lista".
10. **Rodapé:** logo, "Feito no Brasil", links (Privacidade, Termos, Contato) e "© 2026 Ouvira".

## Entregáveis de design
- Desktop (1440 px de largura), página inteira.
- Depois: versão mobile (390 px).

## Implementação (quando for pro código)

Stack: Next.js (export estático, Cloudflare Pages) + Tailwind (tokens da marca) + Motion (antigo Framer Motion) + Lenis (rolagem macia).

### Sensação premium
- **Entrada do hero em cascata:** linha 1 do título, linha 2 em terracota, subtítulo, formulário e, por último, os cards.
- **Cards do hero** flutuando devagar, com leve parallax que segue o mouse.
- **Seções** aparecem na rolagem com fade + deslocamento pequeno (16-24 px), com easing suave (ex.: `cubic-bezier(0.22, 1, 0.36, 1)`), 500-700 ms.
- **Antes → depois:** a transformação acontece conforme a rolagem.
- **Botão do CTA:** brilho que acompanha o cursor e confirmação animada ao enviar o e-mail.
- **Rolagem macia** com Lenis.
- **`prefers-reduced-motion`:** sem animações para quem pediu menos movimento.
- **Desempenho:** meta de Lighthouse ≥ 95, Inter auto-hospedada, imagens otimizadas.

### Barra de rolagem personalizada (pedido em 28/11/2026)
Barra de rolagem lateral nas cores da marca, em vez da cinza padrão do sistema:
- **Trilho:** `#FAF7F2` (o fundo da página), quase invisível.
- **Polegar:** terracota `#C2410C`, arredondado, fino (~8-10 px) e com uma borda de 2 px da cor do trilho para "flutuar". No hover, `#9A3412`.
- **CSS:** `scrollbar-color: #C2410C #FAF7F2` e `scrollbar-width: thin` (Firefox e Chrome/Edge recentes), mais `::-webkit-scrollbar`, `::-webkit-scrollbar-thumb` e `::-webkit-scrollbar-track` para o Safari.
- Usar o mesmo estilo nas áreas com rolagem interna (FAQ, cards de transcrição) e, depois, no app.
- **Seleção de texto** combinando: `::selection` com fundo `#FED7AA` e texto `#1C1917`.

## Decisões
- **Título do hero (28/11/2026):** "A reunião acabou. / O resumo já está pronto."
- **CTA (28/11/2026):** lista de espera só com e-mail. Na landing, o CTA é um campo de e-mail com o botão "Entrar na lista" e o texto "Sem cartão de crédito. Avisamos quando sua vaga abrir." O login com Google fica pro app.

## Em aberto
- Domínio: ouvira.app ou subdomínio gratuito no início (seção 2 de `ouvira.md`).
- Onde guardar os e-mails da lista: tabela `waitlist` no Postgres da própria VM (free tier), com confirmação por e-mail via Oracle Email Delivery.
