# ALPHA-UI-REFINEMENT-001 — Refinamento da HUD

30/11/2026 · `beco` · base `31eb1a51` mais a variante Alpha-UI local já presente no checkout.

## Diagnóstico

A variante já oferecia molduras angulares, navegação por ícones e dez posições na hotbar. Os recursos ainda ficavam em uma faixa acima do dock, a ficha concentrava equipamento e atributos em uma única rolagem, e o inventário desenhava apenas as células ocupadas. Missões empilhava lista e detalhe. Configurações concentrava as categorias em um formulário longo. Em dimensões compactas, as janelas podiam ocupar a faixa da HUD.

As imagens conceituais orientaram paleta, composição e densidade. Retrato, valores e estados vêm dos componentes e dados de sessão existentes.

## Mudanças por interface

| Interface | Comportamento | Arquivos do cliente |
|---|---|---|
| HUD | Dock com retrato, nome, nível, HP, energia e indicador de XP. Hotbar central e navegação inferior. Moldura e linhas ciano estáticas. | `NetworkGameHud`, `NetworkCombatHud`, `NetworkPortrait`, `RpgNetworkClientLauncher` |
| Inventário | Busca, categorias no topo, células quadradas e detalhes à direita. As células ilustram o espaço visível. Quantidades e ações vêm do modelo de itens. | `NetworkInventoryPanel` |
| Personagem | Visão geral com sprite frontal ampliado, equipamento e recursos. Seções de atributos e equipamentos reutilizam as ações existentes e o estado de sincronização. | `NetworkCharacterPanel`, `NetworkPortrait` |
| Habilidades | Quatro cards de seleção e detalhe com tipo, descrição, atalho, disponibilidade e recarga. Domínio tem controles próprios e usa os requisitos vigentes. | `NetworkHotbar` |
| Missões | Lista com estado e contagem à esquerda. À direita, detalhe, objetivo, NPC, recompensa e ações existentes. | `NetworkQuestPanel` |
| Configurações | Áudio, Vídeo, Controles e Acessibilidade em seções laterais. Aplicar, cancelar e restaurar continuam acessíveis. | `NetworkSettingsPanel` |
| Minimapa | Nome da região com mais destaque e marcadores maiores para aliados e inimigos. | `NetworkMinimap` |
| Composição | Abas com o estilo compartilhado e reserva de altura para a HUD. | `GameHudStyle`, `SpiritWindowStyle`, `GamePanels` |

Os arquivos Java ficam em `server/src/main/java/com/projetok/multiplayer`, no cliente Swing/Java2D. A montagem mantém os comandos e as fontes de dados já utilizados pela aplicação.

## Comparativo visual

As imagens são capturas Swing de clientes em loopback. A coluna anterior veio da evidência da integração Alpha-UI 003–012. A coluna atual usa a aplicação 7 refinada em área útil de 1366 × 768.

| Interface | Antes | Depois | Compacta |
|---|---|---|---|
| HUD e minimapa | [HUD anterior](../../server/target/alpha-ui-003-012/skills-hud.png) | [HUD](../../server/target/alpha-ui-refinement/1366-HUD.png) · [Minimapa](../../server/target/alpha-ui-refinement/1366-Minimapa.png) | [640 × 480](../../server/target/alpha-ui-refinement/640-HUD.png) |
| Inventário | [Antes](../../server/target/alpha-ui-003-012/skills-hudInventory.png) | [Depois](../../server/target/alpha-ui-refinement/1366-hudInventory.png) | [640 × 480](../../server/target/alpha-ui-refinement/640-hudInventory.png) |
| Personagem | [Antes](../../server/target/alpha-ui-003-012/skills-hudProfile.png) | [Depois](../../server/target/alpha-ui-refinement/1366-hudProfile.png) | [640 × 480](../../server/target/alpha-ui-refinement/640-hudProfile.png) |
| Habilidades | [Antes](../../server/target/alpha-ui-003-012/skills-hudSkills.png) | [Depois](../../server/target/alpha-ui-refinement/1366-hudSkills.png) | [640 × 480](../../server/target/alpha-ui-refinement/640-hudSkills.png) |
| Missões | [Antes](../../server/target/alpha-ui-003-012/skills.png) | [Depois](../../server/target/alpha-ui-refinement/1366-hudJournal.png) | [640 × 480](../../server/target/alpha-ui-refinement/640-hudJournal.png) |
| Configurações | [Antes](../../server/target/alpha-ui-003-012/skills-hudSettings.png) | [Depois](../../server/target/alpha-ui-refinement/1366-hudSettings.png) | [640 × 480](../../server/target/alpha-ui-refinement/640-hudSettings.png) |

## Validação

- Compilação dos fontes com `javac --release 17 -encoding UTF-8` em diretório isolado.
- Sonda Swing com servidor TCP loopback e aparência local nas aplicações 6, 7 e 8. A sonda percorreu **640 × 480, 1280 × 720, 1366 × 768 e 1920 × 1080**, conferiu a abertura e o fechamento de cinco janelas, os limites da navegação, a área reservada da HUD e o botão do minimapa. O caso da aplicação 7 também verificou o slot de técnica sem domínio. [1280 × 720](../../server/target/alpha-ui-refinement/1280-HUD.png) · [1920 × 1080](../../server/target/alpha-ui-refinement/1920-HUD.png).
- `mvn -o -f server/pom.xml test-compile` concluiu. A fase `test` do Maven ficou bloqueada pelo cache incompleto do Surefire 3.5.2.
- A execução direta com o JUnit Platform 1.11.4 em cache teve **10 testes aprovados**, abrangendo HUD, combate, inventário, jornada da missão e aplicação 8 no cliente TCP/EDT. [Resultado](../../server/target/alpha-ui-refinement/regressao-headless.txt).
- A sonda da aplicação 8 usou uma sessão com o opt-in de apresentação no servidor de teste. As quatro dimensões passaram em execução serial. Tentativas concorrentes com a suíte gráfica atingiram o limite de espera da sessão.
- A rodada com janela somou **10 aprovações e 3 falhas**. `Task213HudSwingTest` e `CompactHudCharacterGuiTest` esgotaram a espera pelo estado TCP. `GamePanelsIntegrationTest` parou na aquisição de foco AWT antes de percorrer todas as interações. Esses casos permanecem pendentes de confirmação.
- A sonda usou `java -Dspiritgate.ui.preview=true -cp <classes> com.projetok.multiplayer.CapturaRefinamento <destino> <aplicação>` com preferências isoladas. O fonte da sonda e o lançador JUnit ficam no diretório local de evidências.

## Pendências e limites

- O inventário exibe contagem de tipos filtrados. A ficha recebida não fornece capacidade máxima.
- O mapa disponível nesta montagem é o minimapa. Um mapa principal independente exigiria definir o escopo de regiões e dados de navegação.
- A sonda Swing valida geometria e interações programáticas locais. A homologação física, incluindo dois PCs, permanece pendente.
- Desempenho em jogo permanece sem comparação controlada. As capturas off-screen não medem FPS nem latência de interação.

## Retorno

Reiniciar o cliente com `-Dspiritgate.ui.preview=false` ou retirar a propriedade volta ao visual padrão. O retorno exato à variante Alpha anterior exige reverter apenas os trechos desta entrega, com atenção aos arquivos que já tinham mudanças locais. As evidências de execução ficam em `server/target/alpha-ui-refinement`.
