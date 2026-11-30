# ALPHA-UI-002 — Design System e piloto de Missões

30/11/2026 · branch `beco` · base `31eb1a51`.

## Implementação

O diário usa a moldura experimental quando o cliente Java inicia com `-Dspiritgate.ui.questPreview=true`, passada à JVM antes da classe principal. O caminho padrão conserva a moldura anterior. O seletor é local ao processo e lido ao registrar a janela interna. Nenhuma preferência é gravada.

- `SpiritWindowStyle` concentra os sete tons Alpha-UI. Usa fundo de alfa real, recortes de canto, contorno e brilho estático em Java2D. Reaproveita gradiente e caminhos enquanto as dimensões se mantêm. A moldura piloto usa geometria Java2D e dispensa texturas e Nine-Slice.
- `GamePanels` seleciona a moldura apenas no diário, com título SansSerif claro e linha de separação. A janela continua usando o mesmo gerenciador, foco, botão de fechar e arraste.
- `NetworkQuestPanel` aplica a paleta ao texto e à seleção e distingue o foco na linha sem mudar o espaço ocupado. Mantém a lista Swing, a ficha da missão e as ações existentes.
- O escopo de 002 nesta entrega é validar a base reutilizável num painel. Slots, botões, HUD de status, mapa e arte raster entram conforme suas etapas.

## Evidência e medições indicativas

Capturas locais em `server/target/alpha-ui-002` com uma missão real recebida do servidor de loopback:

- [Antes](../../server/target/alpha-ui-002/antes-2-1366.png)
- [Depois](../../server/target/alpha-ui-002/depois-2-1366.png)
- [Depois, janela compacta](../../server/target/alpha-ui-002/depois-2-1366-640.png)

A primeira linha de base foi coletada antes de editar. O cliente abriu Missões e o teste mediu 1,87 ms para abrir e diagramar, com pintura off-screen do frame completo em 91,69 ms p50 e 130,26 ms p95. Essa rodada usou um catálogo mínimo. A comparação posterior incluiu o cenário com terreno e árvores. Houve duas sessões bem-sucedidas em cada modo e tentativas com encerramento do TCP local antes do snapshot. As seguintes medidas são observações de cada processo local, sujeitas a aquecimento, conteúdo e carga do host.

| Modo e rodada | Abrir e diagramar | Pintura p50 | Pintura p95 |
|---|---:|---:|---:|
| Padrão 1 | 6,41 ms | 118,42 ms | 126,83 ms |
| Piloto 1 | 2,65 ms | 131,10 ms | 150,24 ms |
| Padrão 2 | 2,56 ms | 125,54 ms | 184,56 ms |
| Piloto 2 | 2,35 ms | 140,44 ms | 167,81 ms |

A mediana de pintura foi maior no piloto nessas duas rodadas. O p95 variou nos dois sentidos. `printAll` mede composição para uma imagem, sem representar FPS de apresentação, latência de entrada física, CPU ou GC. Preservar a opção local e repetir a medição em runtime antes de expandir o acabamento.

Um cenário Swing isolado com dados de demonstração manteve a mesma composição nas três rodadas de cada modo. Confirmou uma janela ativa, ESC pelo método do gerenciador, seleção da missão, a borda do renderer quando ele recebe foco e os limites geométricos em 640×480. A sessão TCP exercitou a ação registrada para J e a abertura/fechamento programáticos. A janela compacta cobre parte do HUD, comportamento que também ocorre com a moldura anterior. Faltam teste de foco real com TAB, arraste, medição com DPI e aceite visual. A revisão independente não encontrou defeitos no diff.

Validação local usou `javac --release 17 -encoding UTF-8` e duas sondas Swing em `server/target/alpha-ui-002`, executadas por `java -cp` com diretório de dados isolado. A suíte Maven não foi usada porque o cache offline do Surefire 3.5.2 falhou ao resolver a classe SurefireReportParameters.

## Retorno

Iniciar o cliente com a propriedade ausente ou definida como `false`. O retorno usa a moldura padrão e os mesmos dados de sessão. Os arquivos de evidência em `target` são locais ao checkout.
