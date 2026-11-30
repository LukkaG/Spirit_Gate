# ALPHA-UI-001 — Auditoria da interface atual

30/11/2026 · branch `beco` · HEAD `31eb1a51` · diagnóstico estático e proposta para aprovação.

## Diagnóstico

O cliente multiplayer já tem a infraestrutura necessária para reproduzir a linguagem visual da referência em Swing/Java2D. A fidelidade depende de três frentes: acabamento angular e luminosidade, reorganização responsiva da HUD e arte original para molduras, emblema e retratos. A hierarquia visual da prancha é viável. A exibição simultânea de todas as janelas, os dez atalhos numéricos e os controles ilustrados dependem de decisões distintas.

O checkout já continha trabalho local em ALPHA-SCALE-005. O monitor não tinha `status.json`, a pasta de erros não apresentou relatórios e havia uma análise SCALE-005 preexistente com pendências de transporte e respawn. A auditoria não executou o monitor. O contexto atual distingue aplicações legadas 6/7 e apresentação 8 opt-in. A implementação visual proposta reutiliza o estado já exposto pelo cliente em cada modo negociado.

### Inventário e matriz de integração

Os nomes Network*, Game* e LocalClient abaixo estão em `server/src/main/java/com/projetok/multiplayer/`. O módulo é `server/pom.xml`, Java 17, JUnit Jupiter e Surefire.

| Área | Componente e comportamento verificado | Integração a preservar |
|---|---|---|
| Entrada | RpgNetworkClientLauncher monta a partida em Swing, usa SwingWorker para conexão/recursos e temporizador Swing de 16 ms. O ramo supportsGameplay usa a HUD em camadas. | LocalClient, preparação de revisão do mundo, callbacks de snapshot, encerramento e reconexão. |
| Mundo e interfaces sobrepostas | DebugPanel pinta mundo, atores e efeitos Java2D. StudioMapRenderer usa revisão preparada. NetworkGameHud é JLayeredPane com mundo, minimapa, localização, alvo, feedback de técnicas, diagnóstico e dock. NetworkDebugOverlay e NetworkDiagnostics pertencem à apresentação/diagnóstico. | Preservar câmera, projeções, seleção de alvo, sincronização, hit testing e cliques livres sobre o mundo. |
| Janelas | GamePanels registra inventário, personagem, missões, menu, habilidades e configurações. Mantém uma janela ativa. Configurações usa escudo modal. Existe arraste limitado, foco restaurado e fechamento contextual do detalhe do item. | Manter ciclo de vida, ordem de camadas, restauração de foco e prioridade ESC do detalhe. |
| Entrada e eventos | InputMap/ActionMap mais GameInputRouter como KeyEventDispatcher. WASD/setas movem, TAB contextual seleciona alvo ou navega, ENTER confirma mira/ativa botão, ESC cancela/fecha/menu. I inventário, J missões, M minimapa, F2 diagnóstico, P portal, R respawn, F/E/C interação e missões. | Respeitar remapeamento, campos de texto, modal, disponibilidade, pressão/soltura e reset de teclas ao mudar contexto ou perder foco. |
| Barra e habilidades | NetworkHotbar e NetworkSkillControls. Quatro ações base e quatro reservas visuais no ramo sem técnicas de domínio. Com técnicas são nove ações visíveis. Padrões SPACE, SHIFT, Q, 1 e F5–F9 para as técnicas. | Ficha e recursos confirmados, recarga, bloqueios, escolha de domínio, mira e submissão existentes. Não foi identificado arrastar para atribuir slots ou equipar ações arbitrárias. |
| Status e perfil | NetworkCombatHud mostra HP e energia lado a lado, com suavização visual existente. NetworkCharacterPanel e NetworkProgressLabel exibem identidade, raça, nível, XP, estatísticas, atributos treináveis e equipamento. NetworkPlayerVisuals e RpgPlayerSprites resolvem aparência dos atores. | Snapshot, seleção, ficha, atributos e energia confirmados. Preservar energia pendente, desconexão e recursos reais. Retrato HUD exige solução visual e fallback por aparência disponível. |
| Inventário | NetworkInventoryPanel usa JList com wrap, células 56×56, busca, filtros, organização visual, quantidades, detalhe contextual e comandos de equipar, consumir e recolher. Personagem concentra desequipar. | Reusar modelo, seleção por teclado e ficha privada. Capacidade, moedas e categorias adicionais da referência exigem fonte verificada. |
| Missões | NetworkQuestPanel mantém lista, estado, progresso e ações de conversar/aceitar/concluir. | Progresso vem do cliente conectado. Preservar operações reais e verificar catálogo antes de apresentar recompensas ou novas categorias. |
| Configurações | NetworkSettingsPanel organiza volume geral, mute, resolução da janela, redução de animação/iluminação e remapeamento da sessão. Usa RpgPreferences e callbacks existentes. | Manter semântica de salvar/aplicar, fechamento modal e preferências. V-Sync, FPS, fullscreen e canais independentes da prancha carecem de confirmação funcional. |
| Mapa | NetworkMinimap apresenta região atual, geometria, área visível e atores do snapshot. M alterna visibilidade. | Usar apenas conteúdo recebido/autorizado. Janela de mapa maior pode reutilizar dados da região. Navegação global, marcadores novos e descoberta dependem de contrato existente ou aprovação. |
| Outros modos | NetworkClientLauncher e prototype/rpg/RpgLauncher, RpgHud e diálogos locais atendem Coop/offline. World Studio, launcher e distribuição têm entradas próprias. | Preservar esses fluxos e o fallback multiplayer sem a sobreposição. Evitar alteração de UIManager ou tema global que se propague a eles. |

**Escala atual.** O frame multiplayer aceita mínimo de 640×480. O dock usa layout manual com 104 px de altura e até 320 px centrais. A HUD ajusta margens e minimapa na largura 760 e reposiciona o alvo na largura 1000. GamePanels limita as janelas ao espaço disponível. A configuração oferece 640×480, 1000×700 e 1366×768 além da dimensão atual. Esses valores descrevem o código, com DPI físico e tela cheia ainda por verificar.

### Tema, fontes e acervo

| Papel | Paleta aprovada na referência | Comparação com o código |
|---|---|---|
| Fundo | #060F1D · #0B1D32 · #12334F | SpiritTheme.BACKGROUND #06101D. Entrada #050C18, cartão #081A2C → #030C19 com alfa. GameHudStyle #0D2539 → #040F1D com alfa. |
| Borda e destaque | #247DAD · #00BFFF · #6CDEFF | Borda do cartão #419DB9. SpiritTheme.ACCENT #70E1F4. Emblema da entrada #6EE6F5; chama de fallback #48D4F8. |
| Texto principal | #EAF6FF | GameHudStyle #E3F8FF. Título da entrada #E1F8FF. |
| Estados funcionais | Tokens próprios de HP, alertas, raridade, indisponibilidade e foco | HP da sobreposição já usa rosa/vermelho. Preservar semântica e leitura com texto/ícone além da cor. |

Comparação feita pelos valores do código. A arte raster da entrada não foi amostrada. Fontes lógicas Java Serif, SansSerif e Monospaced. A busca no checkout corrente não encontrou TTF/OTF. O login usa `server/src/main/resources/rpg/login/` com três versões do fundo de entrada, arte de cadastro, chama azul e botão de entrada estático. SpiritGateEntry desenha um emblema próprio. GameHudStyle já desenha glifos de navegação, itens e combate. Sprites de personagem, cosméticos, mobs e efeitos são candidatos a reutilização segundo seu pipeline, com recorte de retrato avaliado separadamente. A marca da prancha deve ser conferida contra o arquivo mestre aprovado antes de produzir uma variante independente.

### Inventário proposto de arte

Dimensões abaixo são pontos de partida na resolução lógica de referência. Arquivos raster PNG RGBA candidatos a versões 1×/2×. Bordas, linhas finas e glifos simples podem ser pintados em Java2D; as dimensões da tabela orientam os assets quando necessários.

| Arquivo candidato | Dimensão | Posição, estados e destino | Prioridade |
|---|---:|---|---|
| frames/window-frame.png | 256×192 | Cantos recortados e brilho controlado no contorno de GamePanels. Normal e modal, com miolo transparente. | Alta |
| frames/hotbar-frame.png | 640×112 | Moldura simétrica do centro inferior. Normal e reduzido, recortes nas extremidades. | Alta |
| effects/spirit-edge.png | 160×64 | Energia nas duas extremidades do dock e cantos principais, estática ou suprimida no modo reduzido. | Alta |
| logo/spirit-emblem.png | 64×64 | Emblema original acima do centro da hotbar; variante reduzida. | Alta |
| portraits/portrait-frame.png | 128×128 | Contorno do retrato inferior esquerdo e ficha; normal e recurso crítico. | Alta |
| portraits/portrait-fallback.png | 96×96 | Silhueta original quando a aparência confirmada não renderiza retrato; avaliar sprite existente antes de encomendar arte. | Média |
| icons/{id}.png | 32×32 por ícone | Navegação, categorias e marcadores do mapa real. Reusar glifos atuais primeiro; normal, hover, selecionado e desabilitado por pintura. | Média |
| logo/spirit-gate-wordmark.png | 384×96 | Marca azul de entrada ou cabeçalho somente após confirmação do mestre; variante sobre fundo escuro. | Média |

Proposta de organização: recursos estáticos de apresentação em `server/src/main/resources/rpg/ui/` por família (`frames`, `effects`, `icons`, `portraits`, `logo`). Arte desacoplada de conteúdo de mapa e de sprites de combate. Sem textos, atalhos, números ou ícones de inventário fictícios incorporados nas molduras.

## Proposta para ALPHA-UI-002

1. Centralizar tokens e variantes numa camada de apresentação do cliente multiplayer. Avaliar extensão do SpiritTheme existente com paleta explícita por instância ou composição local. SpiritTheme também atende fluxos compartilhados, portanto evitar trocar suas constantes globalmente. GameHudStyle concentra os pintores e adaptadores existentes.
2. Reusar JButton, JList, JScrollPane, JProgressBar, JComboBox, JCheckBox, tooltip e suas semânticas. Aplicar acabamento via modelos Swing e pintores pequenos. Bloqueio é um motivo exposto pela ação, foco é independente de hover, e seleção, pressionado e desabilitado permanecem distinguíveis.
3. Construir contorno angular com caminho Java2D reaproveitado por geometria. Testar Nine-Slice apenas para moldura artística que precise preservar cantos ao redimensionar. Compor brilho estático e alfa; decodificar recursos uma vez e limitar cache por variante, tamanho e escala. Renderizar texto dinâmico pelo cliente.
4. Integrar primeiro um painel existente, por exemplo a moldura de Missões, com seletor local de inicialização e HUD atual como padrão de retorno. Preservar nomes de componentes, modelos, callbacks e política de foco. Nenhum controle novo requerido nesse piloto. Validar em sessão local antes de migrar o dock.

**Arquivos candidatos a alteração futura:** GameHudStyle, GamePanels, NetworkGameHud, NetworkHotbar, NetworkCombatHud, painéis Network* e a composição de RpgNetworkClientLauncher apenas onde for preciso conectar a variante. **Preservar como contratos:** GameInputRouter, LocalClient e as interfaces de comandos e dados consumidas, codecs, simulação, saves, launchers, World Studio e entradas offline/Coop. **Candidatos a criação:** tokens locais se houver isolamento necessário, pintor de contorno e cache apenas quando existirem consumidores reais. Evitar uma hierarquia paralela de janelas e uma classe por nome conceitual.

## Migração e complexidade

Estimativas qualitativas consideram dependências do cliente e esforço de teste. A ordem sugerida coloca o mapa maior por último e mede o baseline antes de alterar a renderização.

| Ordem | Tarefa | Complexidade | Dependência ou foco |
|---:|---|---|---|
| 1 | 001 Auditoria | Média | Inventário, contratos e decisões pendentes. |
| 2 | Baseline da 012 | Média | Medir a HUD atual antes da 002. |
| 3 | 002 Design System | Média | Tokens, moldura piloto, estados e isolamento. |
| 4 | 003 Barra | Alta | Slots reais, mira, recargas e atalhos. |
| 5 | 004 Status | Média | Layout aprovado, retrato e dados pendentes. |
| 6 | 005 Navegação | Média | Mesmos destinos e foco; nenhum botão sem ação real. |
| 7 | 006 Inventário | Alta | Grade responsiva, popover, filtros, equipar e consumir. |
| 8 | 007 Personagem | Alta | Ficha, equipamentos e atributos respondem ao servidor. |
| 9 | 008 Habilidades | Alta | Aplicações negociadas, painel, mira e confirmação. |
| 10 | 009 Missões | Média | Lista e detalhes baseados nos dados reais. |
| 11 | 010 Configurações | Alta | Modal, remapeamento, aplicação e persistência existente. |
| 12 | 011 Mapa/minimapa | Alta | Conteúdo preparado, escala e escopo de navegação. |
| 13 | 012 Integração e otimização | Alta | Comparação instrumentada, regressão e aceite visual. |

## Riscos, medição e critérios de aceite

- **EDT e repaint.** Tick de 16 ms atualiza várias superfícies mesmo ocultas, busca atores, formata textos e repinta mundo/overlay. Minimap percorre os atores e a geometria durante a pintura. São candidatos a medição. Evitar filtros de brilho por quadro, cache de tamanhos sem limite e trabalho de IO na EDT.
- **Baseline a coletar.** F2 já expõe estimativa de FPS e duração de pintura; não atribuir essa métrica à HUD isolada. Medir intervalos de quadro p50/p95/p99, duração de pintura do mundo e do overlay, CPU, heap/GC, abertura e paint de janela. Fixar JDK, hardware, DPI, aplicação negociada, cena, contagem de atores, resolução e sequência. Rodar aquecimento e ao menos três repetições com HUD livre, janela pesada, alternância rápida e redução de efeitos. Comparar na mesma máquina com o modo atual e a variante. O cenário com várias janelas simultâneas depende de autorização. Nenhum valor medido nesta auditoria.
- **Layout e legibilidade.** Verificar 640×480 e 1000×700 do cliente, mais 1280×720, 1366×768, 1600×900, 1920×1080 e 2560×1440 do plano, em janela e escalas DPI disponíveis. Validar transparência real, ancoragem, ausência de corte/colisão, textos longos em português e foco visível. Tela cheia precisa de confirmação no runtime.
- **Interação e dados.** Validar captura de teclas, TAB, ENTER, ESC, soltura de movimento ao trocar foco, arraste de janela, popover, cooldown, bloqueios, inventário, atributos, missões e preferências. Conferir transições de revisão, espera de dados, desconexão e reconexão nas aplicações 6/7 e apresentação 8 onde já habilitada. Fazer regressão de offline/Coop e smoke do launcher quando houver entrega integrada.
- **Provas.** Task213HudTest, Task213HudSwingTest, CompactHudCharacterGuiTest e testes do roteador/painéis são candidatos. Os dois testes GUI inspecionados abortam em headless e escrevem capturas usando `spiritgate.test.evidenceRoot` ou checkpoints locais. Isolar evidências antes de executá-los. Testes locais e capturas não comprovam teclado físico, dois PCs/Radmin, launcher nativo ou aceite artístico. Nenhum teste, benchmark, captura nova ou build executado para o diagnóstico estático.
- **Rollback proposto.** Retirar a seleção local da variante e reiniciar o cliente com a HUD atual. Manter o caminho padrão até homologação. Dados e comandos continuam pelos mesmos modelos. Nesta entrega o rollback corresponde a retirar apenas os novos documentos ALPHA-UI.

## Decisões para aprovação

1. Aprovar a abertura da 002 com piloto local e baseline anterior ao código visual.
2. Reconciliar o adendo do Corujão VIII, que mantém HP/energia alinhados à hotbar central, com o status inferior esquerdo da referência. Recomendação: aprovar o deslocamento para a variante e preservar a regra vigente no modo atual.
3. Confirmar política de slots. Recomendação: manter atalhos atuais e avaliar dez posições gráficas com lugares vazios e inertes onde houver espaço. Remapeamento para 1–0 ou slots configuráveis constitui decisão de controles.
4. Confirmar a prancha como composição demonstrativa para as janelas. Recomendação: manter uma janela ativa e modal existente. Abertura simultânea mudaria foco, sobreposição, ESC e custo de pintura.
5. Identificar o mestre da marca e aprovar produção de arte original antes de alterar recursos aprovados. Recursos novos de produto, como mapa global, destinos social/loja, ajustes gráficos e dados adicionais na ficha, dependem de capacidade existente comprovada ou autorização própria.

### Referências locais

[Plano da frente](ALPHA-UI-PLANO-DIRETOR.md) · [Estado atual](../context/CURRENT-STATE.md) · [Arquitetura](../context/ARCHITECTURE.md) · [Guia de domínio](../context/DOMAIN-GUIDE.md) · [Adendo HUD](../CORUJAO-VIII-ADENDO-HUD.md) · [HUD compacta](../HUD-COMPACTA-RELATORIO.md) · [TASK-213](../TASK-213-RELATORIO-FINAL.md) · [TASK-222](../TASK-222-RELATORIO-FINAL.md)

Plano, matriz, inventário, critérios, método de baseline e rollback estão reunidos aqui para a revisão da 001. Especificação implementada do Design System, medições e evidências visuais pertencem às etapas subsequentes.
