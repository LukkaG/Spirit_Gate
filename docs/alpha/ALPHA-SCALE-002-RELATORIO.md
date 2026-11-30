# ALPHA-SCALE-002 — fundação da capacidade configurável

29/11/2026. Perfil SERVER, modo CRÍTICO, ambiente AGENT-OPT-002. Base: branch `beco`, HEAD `a10335e0fd9b6294a13e278e0b39715176627fc8`.

Implementação C autorizada pelo pedido desta etapa, limitada à fundação interna. **Admissão máxima continua dois**, inclusive com `--capacity 50`. A meta Alpha de 20–30 e o estresse separado de 50 continuam objetivos futuros. Não há homologação acima de dois.

## Implementação

| Arquivo, sob `server/src/main/java/com/projetok/` | Comportamento |
| --- | --- |
| `domain/network/SessionCapacity.java` | Record imutável, valida planejamento de 2 a 50; default 2; teto admitido e reservas efetivas fixados em 2 nesta etapa. Não depende de wire. |
| `multiplayer/SessionSimulation.java` | Expõe a capacidade de startup; backends existentes herdam o default. |
| `multiplayer/ConnectionReservations.java` | Reserva por conexão com estados NEGOTIATING, ADMITTED e CLOSED; liberação idempotente, sem semáforo global entre servidores. |
| `multiplayer/LocalSimulationServer.java` | Obtém reservas do contrato do backend, aceita `--capacity 2..50`, informa capacidade planejada e teto admitido no console. Fecha terceiro socket como antes. Lineariza admissão/fechamento da reserva e publicação/fechamento do peer. |
| `multiplayer/RpgSessionWorld.java` | Injeta o contrato nas duas entradas de admissão e nos encontros; escolhe o menor assento livre, conserva raça e posição do sobrevivente. |
| `rpg/SharedRpgEncounter.java` | Recebe o contrato, conserva a guarda em dois e transmite a configuração ao `fork`. |
| `multiplayer/CoopWorld.java` | Construtor histórico preservado; usa o mesmo teto de execução, inclusive ao receber planejamento maior. |

O transporte continua com duas reservas **combinadas** para negociação e sessões, preservando o comportamento legado. Os estados da reserva preparam a separação; não foram habilitados H adicional, até C+H sockets ou negociação SCALE. Sessão admitida no owner, peer publicado no transporte e bootstrap de conteúdo continuam etapas distintas. `players()` mede peers publicados, não comprova conteúdo pronto.

Permanecem os dois perfis e spawns atuais; a seleção de assento deixou de depender da expressão binária 0/1. Não generalizamos posições de spawn sem contrato. Não houve alteração de autoridade, identidade, geração, colisão, combate, cooldowns ou habilidades. Owner único a 30 Hz, fila global 64 e seu escalonamento continuam iguais. Aplicações 6/7/8 e seus codecs/Proof/consumidor/renderer não foram editados.

## Testes e evidências

Três arquivos novos em `server/src/test/java/com/projetok/multiplayer/`:

- `ScaleCapacityTest`: intervalo/default, CLI inválida, planejamento 2–50 sem expansão efetiva, lease encerrada antes da admissão, liberação repetida, isolamento de reservas, reutilização dos dois assentos e guarda do encontro/fork.
- `ScaleAdmissionTcpTest`: clientes headless com sockets/codecs reais e backend propositalmente sem guarda própria; recusa do terceiro socket, saída/reentrada com nova identidade, join recusado, Hello inválido e shutdown durante join com barreiras e rollback no owner.
- `ScaleCandidateFixturesTest`: perfis candidatos 2/5/10/20/30/50 com blocos estruturais G/K/P, tetos de seções/fragmentos e modelo de reserva `16+C`, incluindo término simultâneo de C ativos e referências de ledger32.

As fixtures candidatas materializam contagens e orçamentos do SCALE-001. **Não são schema, codec, golden bytes novos, prova de heap nem teste de execução com C jogadores.** Layout de campos, UTF máximo, round-trip e validação pré-alocação dependem do fechamento do wire SCALE. O modelo de slots não substitui testes do owner/ACK reais, cobertos somente no contrato legado pela regressão.

**TESTADO:** dirigida final com **12 testes**, regressão com **352 testes**; ambas sem falhas, erros ou skips. Evidências novas em `.task-checkpoints/ALPHA-SCALE-002/`, sem somar rodadas repetidas como casos distintos. JDK local: Temurin 17.0.20.1. Maven offline pelo wrapper isolado existente, JVM headless, homes/logs na cópia. Na regressão, TEMP/TMP e `java.io.tmpdir` também foram direcionados para `.task-checkpoints/ALPHA-SCALE-002/tmp`.

Comandos executados na raiz:

```powershell
python -B tools/server_quality/run_quality.py --mode test --offline --tests ScaleCapacityTest,ScaleAdmissionTcpTest,ScaleCandidateFixturesTest --output .task-checkpoints/ALPHA-SCALE-002/directed-3

python -B tools/server_quality/run_quality.py --mode test --offline --tests ServerHandshakeDeadlineTest,ProtocolPropertiesTest,NettyFrameCompatibilityTest,ProtocolFuzzTest,ProtocolTest,ProtocolBoundaryTest,SkillProtocolTest,LocalServerTest,NetworkRobustnessTest,FinalNetworkIsolationTest,Task225ProjectileTcpTest,RpgReconnectIsolationTest,PresentationProtocolTest,PresentationChannelTest,PresentationTransportTest,PresentationConsumerTest,Alpha002LightningTest,Alpha002LightningSessionTest,Alpha002B1ExecutionStateTest,PlayerBlockSessionTest,SharedRpgCombatTest,Task187BackpressureTest,RpgSessionServerTest,RpgAuthoritativeMovementTest,SessionCharacterSelectionTest,Task201CharacterSessionTest --output .task-checkpoints/ALPHA-SCALE-002/regression

git diff --check -- server
```

Os dois `summary.json` e XMLs JUnit registram contagens e resultados; compilação de produção/testes incluída nas execuções. A regressão cobre negociação/timeout, isolamento, movimento, colisão, combate, revisão, habilidades e bytes/round-trip de 6/7/8. Não executamos `NetworkSkillPresentationTest`, exportadores de arte, persistência ou campanha de carga. `ProtocolFuzzTest` rodou em modo regressão, não em campanha de fuzzing.

**VERIFICADO:** PMD7.29 instalado, regras existentes `tools/server_quality/pmd-ruleset.xml`, limitado aos sete fontes produtivos e comparado ao HEAD dos cinco fontes existentes. Exit4 de alertas em ambos: **98 atuais versus91 anteriores**, zero erros de análise/configuração. Delta de sete alertas de estilo: quatro sobre `synchronized` em método, dois sobre campo/getter `capacity` com mesmo nome e um sobre `++i` no parser CLI. Revisados sem defeito de correção confirmado; não houve refatoração de código legado para limpar alertas. XMLs, logs e comparação em `lint/`; argumentos da análise de referência em `lint/baseline-command.json`. `git diff --check -- server` passou.

**REVISÃO INDEPENDENTE:** `sg_reviewer`, somente leitura, sobre o diff delimitado, invariantes, fixtures, relatório e resultados: **sem achados P0/P1/P2** e sem excesso de escopo identificado. Não repetiu testes. Registrou ausência de teste determinístico específico do intervalo após `lease.admit()` e antes de `publish()`; a proteção desse intervalo foi inspecionada estaticamente, sem regressão confirmada. O teste com barreiras cobre fechamento durante `world.join()`; não alegamos cobertura de todos os interleavings. Revisão textual com `copy-review`, sem achados relevantes no relatório.

Conferência `docs-sync` delimitada à nova CLI e construtores: flag documentada neste relatório, construtores anteriores preservados e uso CLI atualizado. Sem divergência identificada nas referências consultadas; scripts de launcher/distribuição não foram modificados para encaminhar a nova opção.

Duas falhas iniciais foram de preparação das fixtures: nome `Um` abaixo do mínimo do protocolo e mundo padrão usado onde o encontro exige mundo sintético com cenas. Os dados foram corrigidos sem enfraquecer asserções nem alterar regras de produção; logs originais preservados em `directed/` e `directed-2/`.

## Contratos pendentes — recomendações para aprovação

Nenhuma proposta abaixo foi ativada. Alterar os valores de planejamento atuais não as habilita.

| Tema | Recomendação concreta | Decisão/evidência necessária |
| --- | --- | --- |
| Negociação | Aplicação SCALE independente com revisão explícita; Hello → oferta de contrato → aceite exato do cliente → reserva de sessão/join → Welcome → bootstrap. Validar capacidade, bytes e versão antes de criar ator. Sem downgrade. H=min(C,4) pendentes e até C+H sockets apenas no futuro serviço SCALE; legado conserva execução separada. | Aprovar discriminadores e sequência/layout, recusas INCOMPATIBLE/FULL/CONTENT_BUDGET/NO_SPAWN/BUSY e ponto de confirmação de contrato. Nenhum número wire reservado aqui. |
| Timeouts | Manter 2 s absolutos para negociação; propor 10 s absolutos até RESUME no bootstrap SCALE, 500 ms para montagem e alvo de frescor 250 ms. Sem renovar prazo por fragmento. | Aprovar relógios, pontos inicial/final e causas de encerramento; validar bootstrap no conteúdo máximo. Prazo de montagem/frescor não altera combate. |
| Retenção de eventos | Manter candidatos G=16+4C e K=16+2C; slots=16+C e ledger32. Não liberar dívida por idade. Se workload legal exceder janela, bloquear promoção e fechar contrato de recuperação/stream antes de habilitar capacidade maior. | Aprovar semântica de overflow e recuperação; demonstrar pico legal e terminais/ACK por identidade completa. Os candidatos não garantem entrega de todos os eventos. |
| Justiça | Somente em SCALE: mailbox8 por sessão, até4 comandos/sessão/tick em round-robin estável; global64 para controle/lifecycle, saída independente de espaço. Sem coalescer movimento. Propor alvo de aplicação em até100 ms sob carga contratada. | Aprovar ordenação, SLA e encerramento do peer que excede a mailbox. Medir CPU e progresso por peer; não aumentar fila para passar. |
| Spawn | Preservar os cinco offsets horizontais atuais de busca como primeiros candidatos, distintos dos dois spawns/assentos; propor busca determinística adicional em anéis de passo40 px, no máximo256 posições, sempre usando a colisão existente. Falta de posição produz NO_SPAWN antes de admissão. | Aprovar ordem exata dos anéis, limites e interação com portal/respawn lotado; não teleportar terceiros nem mudar mapa ou colisão. |
| Congestionamento | Conservar pending1/inFlight1, controls4, ACK inbox4 e ledger32; propor encerramento do socket SCALE se um lote não concluir write em5 s. Pressão visual degrada apresentação sem bloquear owner/dano, mantendo dívida elegível. | Aprovar watchdog de write e política de recuperação; distinguir congestionamento de transporte de ausência de ACK. Não expulsar por idade de recibo nem criar retry/filas ilimitadas. |

O SLA de RTT/jitter, orçamento de GC/CPU/RSS e durações de campanha continuam pendentes de aprovação antes da carga SCALE. C1.1 e C2 mantêm suas autorizações e critérios próprios; esta entrega não executou nem encerrou essas frentes.

## Academy opcional — Spirit Gate Lab

Atividade reservada para o usuário implementar, sem arquivos de solução criados no Lab.

**Objetivo:** construir um pequeno servidor TCP headless de laboratório que limita conexões e devolve todas as reservas após sucesso, erro ou encerramento.

**Conceitos:** capacidade versus número de sockets; aquisição de semáforo; negociação versus sessão admitida; propriedade de recursos; `try/finally`/`AutoCloseable`; liberação idempotente e interleaving concorrente.

**Requisitos:** Java17 e loopback; capacidade de laboratório configurável de2 a8, validada antes de abrir listener; orçamento finito de negociações; prazo absoluto; recusa sem criar participante; reserva devolvida em Hello inválido, timeout, saída e shutdown; duas instâncias independentes. Conteúdo sintético, sem integração com saves ou protocolo do jogo. Escolher e explicar se negociações compartilham vagas ou possuem orçamento separado.

**Critérios de aceite:** preencher o limite e recusar a próxima conexão; fechar uma e admitir outra; repetir100 ciclos sem crescimento de vagas, sockets ou threads; provar liberação única com duas tentativas concorrentes de fechamento; provar que encerramento antes do fim da negociação impede admissão; usar barreiras/latches para ordenar ao menos uma corrida; relatar resultados e limites. Nenhuma solução completa ou sequência de código foi fornecida.

## Riscos, preservação e rollback

Capacidade planejada é preparação, não capacidade operacional. Permanecem bloqueios de wire, spawn, apresentação, retenção e orçamento do owner para C>2. Não houve medição de desempenho, campanha SCALE, GUI física, dois PCs/Radmin ou homologação distribuída. Não foi implementado executável de carga SCALE: os clientes headless desta etapa são fixtures JUnit de TCP2.

Preservadas as alterações locais anteriores de governança e SCALE-001. Sem persistência, ORG-03, assets, saves, distribuição, instalação, infraestrutura externa, publicação ou operação Git de escrita. O status gravado do monitor consultado não tinha pendências/falhas; o monitor não foi iniciado/configurado nem teve sua fila alterada.

Rollback: encerrar a execução de ensaio; retirar somente os hunks dos cinco fontes existentes listados e os dois novos fontes de produção, os três testes e este relatório. Conferir mudanças posteriores antes de remover qualquer trecho. Retirar `--capacity` dos comandos de ensaio, voltar ao artefato/configuração anterior e executar regressão2. Não usar reset/clean nem trocar binário com sockets vivos. Evidências de teste podem ser preservadas.

Suporte à reversão em `.task-checkpoints/ALPHA-SCALE-002/rollback/`: cinco fontes anteriores, patch dos arquivos rastreados e manifesto dos dez fontes/testes com hashes e indicação de arquivo novo. As cópias anteriores usam HEAD porque esses fontes estavam sem alterações locais ao iniciar; não aplicar sobre edições posteriores sem comparação. Não foi criado script de restauração automática.

Próximo passo sugerido: aprovar o contrato SCALE de negociação, orçamentos e políticas pendentes acima antes da próxima implementação de wire/admissão ampliada.
