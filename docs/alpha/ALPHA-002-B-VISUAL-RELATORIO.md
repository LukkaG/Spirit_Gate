# ALPHA-002-B-VISUAL — diagnóstico e pendências

Data: 19/11/2026. **Implementação suspensa no gate de integração exigido pelo pedido.**

## Baseline e escopo executado

Repositório: `C:/Users/lucas/Documents/GitHub/Projeto-K`. A pasta inicial da sessão era `aseprite`; nenhuma alteração foi feita nela.

- Branch: `beco`.
- HEAD: `11f4cbe5cc4586e0ea2744f97951c671941f2491`.
- `git status --short` inicial: saída vazia; `git diff --stat`: saída vazia.
- Contrato e implementação ALPHA-002-A presentes e rastreados neste checkout.
- Alterações desta frente: somente os três documentos ALPHA-002-B. Nenhuma mudança em fontes, testes, protocolo, arte, Plano Organizacional ou saves; sem commit, push ou publicação.

Consultados AGENTS.md, Plano Diretor em `.task-checkpoints/CORUJAO-IX/TASK-223/user-directive.txt`, relatórios Corujão VIII/IX, TASK-224, TASK-225 e R3, contrato visual e relatório/pendências ALPHA-002-A. Os relatórios antigos descrevem estados históricos; o contrato A prevalece para esta skill. `logs/monitor/status.json` registra lista vazia de pendentes, com referência antiga; isso não comprova ausência de erros atuais e não autoriza atendimento fora do escopo.

## Motivo da parada

O pedido determina parar na análise se eventos/snapshots não permitirem reconhecer começo e término com segurança. O [contrato A](ALPHA-002-A-CONTRATO-VISUAL.md), seção “Cancelamento e limites reais”, declara expressamente ausência de cancelamento explícito e de geração do personagem no wire. A leitura do código confirmou:

1. `RpgSkillEngine.LightningField` emite início distinto do centro e terminal normal no centro, mas `cancel()` apenas chama `world.skillEndLightning(this)`; não emite terminal.
2. `RpgSkillEngine.remove(int)` cancela pendências e remove eventos do jogador. O snapshot não expõe a execução ativa. O caminho de incompatibilidade de domínio em `tick(...)` também pode remover a sessão do engine sem depender de morte ou saída do ator.
3. `SkillProtocol.Event` não contém geração do lançador, identidade explícita da execução, fase ou cancelamento. `Protocol.Actor` também não contém geração do lançador nem execução ativa.
4. A ausência de início no próximo buffer não comprova cancelamento: `SkillProtocol.State.events` é limitado a 16 eventos. Eventos de uma execução ainda válida também podem sair desse histórico.

Exemplo de ambiguidade: após um início no tick T, o servidor cancela antes de T+32 e o ator continua vivo, na mesma região e revisão. Um cliente que guarda o início pode continuar ocultando o corpo até o deadline. Um cliente que trata desaparecimento do evento como cancelamento pode restaurar prematuramente o corpo quando o buffer apenas transbordou. Limitar a duração corrige o fusível de cinco segundos, mas não resolve essa distinção.

Uma chave `(hash, região, player, sequência inicial)` ajuda a deduplicar execuções observadas; não prova a geração do personagem. Não foi inventado identificador nem inferido cancelamento a partir de cooldown, movimento, proximidade ou silêncio.

## Arquitetura concreta encontrada

| Componente | Responsabilidade atual e ponto relevante |
| --- | --- |
| `server/src/main/java/com/projetok/multiplayer/NetworkSkillPresentation.java` | Clips em cache, eventos deduplicados por sequência, `lightningFields` por jogador, `hidden(player)`, limpeza contextual e fusível de 5.000 ms. `drawLightningFields` desenha referência central; `drawFinalCuts` desenha quatro cortes terminais. |
| `NetworkCombatPresentation.java`, no mesmo pacote | Apresentação de combate baseada em snapshots e eventos reais; deve continuar sendo fonte do feedback de dano. |
| `RpgNetworkClientLauncher.java`, no mesmo pacote | Cria apresentação de skills apenas na aplicação habilitada; omite desenho normal via `hidden`, fornece `EchoRenderer` com corpo/cosméticos existentes, aplica redução de efeitos e alimenta apresentação com conexão/região/snapshots. |
| `RemoteTimeline.java`, no mesmo pacote | Amostra snapshots para apresentação; recebe o predicado de ocultação. Não é confirmação de cancelamento nem geração. |
| `NetworkSkillPresentation.load` e `ReaSkillAssets.java` | Carregam manifesto base, overlays refined-v2 a v8 e pacote opcional REA, validando recortes e armazenando imagens fora da pintura. |
| `SkillProtocol.java` e `Protocol.java`, no mesmo pacote | Definem os campos realmente recebidos; não foram alterados. |

O renderer já possui amostragem nearest-neighbor, cópias visuais e primitivas Java2D como elipses, linhas e strokes. A ocultação atual ocorre antes de desenhar corpo/nome no callback do viewport; o ator não é removido do modelo por esse callback. Isso é observação estática, não teste de regressão.

## Recursos existentes e direções

Inventário por código, manifestos e presença dos arquivos, sem gerar/editar/decodificar imagens nesta frente:

- `assets/skills/rea-v1/thunder_5/`: `vanish_sparks`, `intangible_disturbance`, `reappear_sparks`, `area_flash_1` a `area_flash_4`, `final_sparks`. Manifesto: seis frames por fase, uma linha; não são oito orientações de dash.
- `assets/skills/rea-v1/thunder_2/travel.png` e `impact.png`: manifesto com oito linhas direcionais; `ReaSkillAssets.Animation.draw` seleciona linha por ângulo. Essa capacidade não significa que `thunder_5` tenha oito direções ou que seu caminho atual use todas essas fases.
- Fallback refined-v8: `thunder_2.png` e `thunder_5.png`, nove frames cada, empacotados em quatro colunas. Colunas de frames não equivalem a direções.
- O `EchoRenderer` atual usa pose do personagem e cosméticos carregados. Um dash futuro precisaria escolher somente direções disponíveis no corpo efetivamente carregado; não foi validada uma matriz de oito direções para cada raça.
- O renderer atual tem círculo Java2D e cortes com transformações em memória. Não foi introduzida nova escala ou alteração de arquivo.

Nenhum recurso foi integrado ou reutilizado em implementação nova nesta entrega. O inventário identifica candidatos, sem homologar aparência, pivôs ou timing.

## Pendências e futura arte

Resolver o contrato de ciclo de vida conforme [proposta de integração](ALPHA-002-B-INTEGRACAO.md) antes de implementar. A paralisia de área não é publicada por vítima; nenhum indicador local deve ser deduzido geometricamente.

Especificações opcionais para futura frente de arte, sem geração nesta tarefa: projeção elétrica curta de dash nas direções efetivamente suportadas pelo corpo; quatro cortes distinguíveis com pivô central e ordem explícita; flashes estáticos equivalentes para movimento reduzido; dissolução curta para término/cancelamento. Preservar pixel art, transparência, escala e pivôs compatíveis com os assets aprovados. A confirmação do contrato antecede qualquer encomenda ou integração de arte.

Aceite visual ainda não atendido. Homologação humana de timing/estética, dois PCs/Radmin e launcher nativo continuam pendentes.
