# ALPHA-002-B — contrato observado e proposta pendente

Data: 19/11/2026. **Diagnóstico; proposta não implementada.** Nenhuma alteração de wire ou das aplicações 6/7 foi feita.

## Dados confirmados no checkout

| Informação | Fonte atual | Limite |
| --- | --- | --- |
| Revisão | `SkillProtocol.State.hash` | Não identifica geração do personagem. |
| Relógio | `State.tick`, `Event.tick` | Permite medir idade; não confirma cancelamento antecipado. |
| Lançador | `Event.player`, `Protocol.Actor.id` | Sem geração explícita do lançador. |
| Início | `Event.skill == thunder_5`, origem diferente do destino | Destino de uma unidade é marcador; não é posição física. |
| Duração | `RpgSkillCatalog.get("thunder_5").mechanics().durationTicks()` | 32 ticks, 30 ticks/s no contrato compatível; configuração, não campo wire. |
| Centro | `Event.fromX/fromY`; posição física em `Protocol.Actor` | Animação não escreve no ator. |
| Fim normal | Evento posterior do mesmo jogador/skill com origem igual ao destino | Sem token explícito para correlacionar execução/geração. |
| Quatro golpes | `LightningField.advance()` aplica os quatro no tick terminal | Não há quatro marcadores individuais; animação intermediária seria inferência decorativa. |
| Dano | Eventos autoritativos de combate | Geração do inimigo não é geração do lançador; número de HITs depende das vítimas sobreviventes. |
| Cancelamento | `LightningField.cancel`, `RpgSkillEngine.remove/clear` | Não existe notificação explícita de cancelamento no wire atual. |
| Paralisia | Controle privado do servidor | Snapshot/evento não publica lista de vítimas controladas pela área. |
| Região/conexão | Contexto recebido pelo cliente | Permite invalidar contexto conhecido; não resolve cancelamento silencioso no mesmo contexto. |

## Compatibilidade e limite de apresentação

A implementação da frente A está presente: corpo fixo, janela `[T,T+32)` e quatro danos concentrados no terminal. A apresentação antiga ainda usa fusível de 5.000 ms. Este documento não altera nem declara corrigido esse comportamento.

Somente a aplicação 7 recebe o canal de skills. A aplicação 6 conserva mundo/combate, mas não tem dados equivalentes para a sequência visual. Igualar observadores 6/7 exigiria decisão de compatibilidade fora do escopo autorizado.

É possível propor expiração local por duração e deduplicação com `(hash, região, player, sequência inicial)`. Isso reduz efeitos persistentes, mas não certifica cancelamento antecipado nem geração. Não atende sozinho ao gate estrito do pedido, portanto não foi implementado como solução parcial.

## Proposta para decisão sobre contrato

Necessidades sem nomes de campos ou formato wire definidos:

1. Tornar observáveis a identidade da participação/geração do lançador e a identidade da execução; relacionar início, término e cancelamento à mesma execução.
2. Disponibilizar estado autoritativo da execução ativa e seu prazo, ou outro mecanismo recuperável equivalente. Evento descartável isolado não basta para observadores que perderam o buffer de 16 entradas.
3. Tornar cancelamento antecipado verificável mesmo com ator vivo no mesmo contexto. Definir comportamento quando o terminal foi perdido e quando uma execução substitui outra.
4. Definir negociação/versionamento e degradação de clientes antigos; decidir explicitamente o alcance da aplicação 6. Não reinterpretar campos legados de posição, flags, cooldown ou geração de vítima.

Essa é uma proposta sem implementação, que exige aprovação específica por envolver contrato servidor/protocolo, conforme o próprio pedido. Não autoriza modificar engine, aplicações ou wire nesta frente. Se a decisão for manter o protocolo, será necessário aprovar um aceite visual mais limitado que reconheça a impossibilidade de cancelamento imediato/geração inequívoca; o requisito atual não foi relaxado por esta análise.

## Estratégia visual depois da decisão

Reaproveitar `NetworkSkillPresentation`, `EchoRenderer`, clips carregados e primitivas existentes. Manter posição lógica em snapshots e posição de projeção apenas em estado de desenho. Dashes intermediários não anunciam acerto: os quatro impactos continuam autoritativos e concentrados no terminal. Definir o compromisso entre preparação visual ao longo da janela e cortes próximos ao terminal sem alegar quatro instantes distintos de dano.

Limitar número/vida de projeções; movimento reduzido usa flashes. Não compensar perda de frames disparando cortes expirados nem recalcular dano. Ausência de arte dedicada admite projeção vetorial; o inventário de recursos está no [relatório](ALPHA-002-B-VISUAL-RELATORIO.md).

Limpeza exigida: terminal/cancelamento confirmado da execução correta, deadline, ausência/morte em snapshot não anterior ao início, troca de região/revisão/sessão, desconexão e descarte da janela. Manter proteção contra replay no contexto correspondente; nunca ocultar nova geração com início antigo. Visibilidade e restauração do corpo devem respeitar o contexto do ator ainda presente. Estes são requisitos futuros, não funcionalidades entregues.

## Reversão e estado necessário

Nenhum rollback de produção é necessário: foram adicionados somente os três documentos ALPHA-002-B. Para desfazer esta análise, revisar alterações posteriores e remover apenas esses documentos se desejado; preservar integralmente os arquivos ALPHA-002-A e demais trabalho. Não usar reset/clean global.

A frente visual depende de decisão do contrato acima e posterior validação dirigida. Não foram iniciadas outras TASKs, geração de arte, publicação, persistência ou recuperação de personagem.
