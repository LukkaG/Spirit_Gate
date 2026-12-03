# Estado verificado em 03/12/2026

Branch `beco`, HEAD `2f2c59a87e6d8719f72590c61ad6b563c14ad957`. Revalidar no início da tarefa. Java 17, Maven, Swing/Java2D, TCP JDK. Envelope 1, aplicações legadas 6/7 e apresentação experimental 8/schema 1 opt-in, desligada nos construtores comuns. SCALE usa aplicação 9/schema 1/revisão 2.

**SCALE-006 bloqueada. TCP 2.** SCALE-005.4 está integrada para diagnóstico. Custo inconclusivo, N/P reprovado. Instrumento definitivo, repetibilidade, cobertura, campanhas e soaks dependem dos gates vigentes. Alpha de 30 jogadores e estresse de 50 são metas distintas.

Em 03/12/2026, foi aprovada a direção arquitetural do Alpha. A aplicação 7 é candidata ao piloto privado de dois jogadores e o cliente gráfico atual com adaptador opt-in para a aplicação 9 é candidato ao Alpha de 30. A aprovação é documental e arquitetural, com execução sujeita às autorizações específicas e aos gates vigentes. [Decisão de transporte do Alpha](../../ALPHA-TRANSPORT-DECISION.md).

**B1.5/C1.1 — BLOQUEADA POR AMBIENTE E EVIDÊNCIAS.** O host atual não dispõe de Linux/WSL2 operacional nem de Java 17 identificado. Faltam o inventário B1.4, a referência B1.3 completa e os artefatos brutos das rodadas. Os resultados históricos 7/8 valem para suas condições originais. A reprovação histórica da referência em captura N/N a 10 Hz permanece registrada, sem regressão demonstrada no HEAD atual. [Checkpoint operacional local](../../.task-checkpoints/ALPHA-RESUME-PACK-001/B1.5-C1.1.md) · [Evidência histórica](../../ALPHA-RESUME-PACK-001-RELATORIO.md).

B2/B3 foram verificados localmente. C2 remoto depende de C1.1 e segurança/infraestrutura reais, C3 depende de gates e dois PCs, C4 depende de C3, jornada e distribuição homologados.

Ordens específicas de 22–23/11 superaram a avaliação exclusiva de B1.1 e autorizaram a sequência no escopo aprovado. Consulte [reconciliação e origem](../archive/agent-opt-002/CURRENT-STATE.md#reconciliação-das-autorizações) e [execução B1.1](../alpha/ALPHA-002-B1-1-EXECUCAO.md). Preserve fail-closed da observabilidade sem interromper gameplay.
