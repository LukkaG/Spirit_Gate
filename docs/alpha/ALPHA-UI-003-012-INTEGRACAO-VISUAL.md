# ALPHA-UI-003 a 012 — integração visual local

30/11/2026 · branch `beco` · HEAD `31eb1a51`.

A propriedade JVM `-Dspiritgate.ui.preview=true` habilita a variante no cliente multiplayer. O opt-in anterior `spiritgate.ui.questPreview` continua disponível para comparar somente Missões. Os demais fluxos usam o visual padrão.

| Etapa | Incremento entregue | Pendência |
|---|---|---|
| 003 Hotbar | Dez posições quadradas, ações e recargas existentes. Reservas sem glifo nem ação. Técnicas de domínio só ocupam visualmente a barra quando atribuídas. | Emblema e arte de energia do dock. Mudança de teclas ou atribuição configurável requer decisão de controles. |
| 004 Status | Recursos existentes continuam acima da faixa Alpha-UI e preservam os valores recebidos. | Reconciliar deslocamento com o adendo Corujão VIII. Avaliar retrato e fallback com o acervo aprovado. |
| 005 Navegação | Faixa integrada com ícones existentes e botão do minimapa. O botão segue a visibilidade do mapa e exibe o atalho remapeado. | Navegação física e arraste em execução. |
| 006 Inventário | Moldura angular aplicada à janela real de inventário, com a grade, filtros e ações existentes. | Composição específica da referência e indicadores condicionados aos dados expostos. |
| 007 Personagem | Moldura angular aplicada à ficha real. | Composição com retrato e organização da ficha em seções. |
| 008 Habilidades | Moldura angular aplicada à janela real e posições sem domínio vazias na hotbar. | Refinamento do conteúdo. Associação configurável e árvore de progressão dependem de capacidade ou aprovação. |
| 009 Missões | Piloto integrado à variante geral, com a missão existente. | Composição de objetivos/recompensa e avaliação de rastreador. |
| 010 Configurações | Moldura angular no modal real. | Revisão de categorias e apresentação dos controles. Opções persistentes novas exigem decisão própria. |
| 011 Mapa | Moldura angular no minimapa, com seleção pelo botão ou atalho existente. | Mapa principal e navegação entre regiões. Definir alcance usando os dados que o cliente recebe. |
| 012 Integração | Compilação de todo o código principal com alvo Java 17, sessões locais e comparação visual. Brilho amplo retirado do contorno completo e mantido nos dois cantos de destaque. | Medição comparável em runtime, regressão completa e aceite visual. |

Arquivos alterados neste incremento: GameHudStyle, GamePanels, NetworkGameHud, NetworkHotbar, NetworkMinimap, NetworkSkillControls e SpiritWindowStyle. A renderização reaproveita a geometria por tamanho e pinta os lugares vazios no fundo da hotbar. A passagem experimental preserva o roteador de teclado, comandos, formatos e fontes de dados.

## Provas locais

`javac --release 17 -encoding UTF-8` compilou os fontes principais na pasta local `server/target/alpha-ui-003-012/classes`. Após a revisão, NetworkSkillControls foi recompilado com o mesmo alvo em classes isoladas e exercitado com a aplicação 7. Sondas Swing descartáveis executaram com `java -cp`, dados isolados e servidor TCP loopback.

Aplicação 6 em modo padrão e variante e aplicação 7 em variante abriram as janelas de Inventário, Personagem, Habilidades, Configurações e Missões. As sondas conferiram limites dos controles inferiores, uma janela ativa, fechamento programático e largura compacta do diário. O botão do minimapa ocultou e reabriu o mapa na variante. Na aplicação 7, as técnicas sem domínio ficaram ocultas. A execução não abrangeu domínio escolhido, entrada física, aplicação 8, offline/Coop e monitoramento de FPS. As imagens vieram das janelas dos clientes conectados. A dimensão nominal da prova é limitada pela área de trabalho do host.

- [HUD anterior](../../server/target/alpha-ui-003-012/false-hud.png)
- [HUD Alpha-UI com dados do servidor local](../../server/target/alpha-ui-003-012/true-hud.png)
- [Inventário](../../server/target/alpha-ui-003-012/true-hudInventory.png)
- [Personagem](../../server/target/alpha-ui-003-012/true-hudProfile.png)
- [Habilidades e dock da aplicação 7](../../server/target/alpha-ui-003-012/skills-hudSkills.png)
- [Configurações](../../server/target/alpha-ui-003-012/true-hudSettings.png)
- [Missões em janela compacta](../../server/target/alpha-ui-003-012/true-640.png)

As medidas off-screen variaram entre processos, com diferenças de área capturada. Por isso não servem para concluir ganho ou regressão de FPS. A revisão estática identificou um glifo indevido em slots de técnicas sem domínio. O ajuste passou na sonda da aplicação 7.

## Retorno

Reiniciar o cliente sem `spiritgate.ui.preview` ou com o valor `false`. O opt-in usa apenas propriedades do processo e dados de sessão existentes.
