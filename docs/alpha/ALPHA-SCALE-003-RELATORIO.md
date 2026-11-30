# ALPHA-SCALE-003 — mundo, sessões e admissão escalável

29/11/2026. Perfil SERVER, modo CRÍTICO. Branch `beco`, HEAD `a10335e0fd9b6294a13e278e0b39715176627fc8`, com SCALE-002 aprovado ainda sem commit. O delta desta etapa usa as cópias anteriores em `.task-checkpoints/ALPHA-SCALE-003/before/`, preservando SCALE-002 e as alterações locais de governança.

**Implementado e testado internamente:** perfis 2/5/10/20/30/50, reservas H/C, assentos e busca de spawn, mailbox e encontros sintéticos. **Transporte operacional:** continua limitado a dois. **Homologação SCALE:** não realizada. **Promoção bloqueada:** o workload legal de leque de flechas excede o orçamento candidato K já em C=5.

## Alterações

Caminhos de produção relativos a `server/src/main/java/com/projetok/`:

| Arquivo | Resultado |
| --- | --- |
| `multiplayer/RpgSessionWorld.java` | Fábrica explícita `scaleLaboratory`, C perfis/assentos, admissão interna com ID crescente, geração diagnóstica local e observação independente dos DTOs legados. Preserva construtores operacionais em dois e recusa snapshot legado no laboratório. Shutdown interno remove sessões/skills. |
| `rpg/SharedRpgEncounter.java` | Fábrica explícita de laboratório com limite C; `fork` preserva esse modo. Construtores anteriores mantêm dois. Contador de eventos emitidos, sem alterar dano ou retenção. |
| `multiplayer/ScaleSpawnSearch.java` | Busca inicial de admissão: prefixo horizontal `{0,40,-40,80,-80}`, depois perímetros quadrados em ordem horária, partindo do canto superior esquerdo de cada anel; passo40, sem duplicatas, no máximo256 candidatos. Usa a colisão e os ocupantes existentes. |
| `multiplayer/ScaleReservations.java` | Orçamentos separados C sessões, H=min(C,4) negociações e C+H reservas de socket. Prazo absoluto de2s, transição atômica de negociação para sessão, expiração, recusa, shutdown e liberação idempotente. Tokens de outro pool são recusados. Não abre sockets. |
| `multiplayer/ScaleCommandMailbox.java` | Mailbox8, FIFO e até4 comandos/sessão/ciclo; primeiro participante alternado em round-robin. Ofertas podem vir de reader; aplicação/registro/remoção pertencem ao owner. Token contém origem da instância, participante e geração. FULL é recusa explícita, sem descartar comandos aceitos. |
| `multiplayer/ScaleSessionLaboratory.java` | Integra reservas, join, mailbox, step e leave em memória. Falha de admissão desfaz recursos da tentativa; lease fechada externamente é reconciliada no próximo step, antes dos comandos. Não implementa `SessionSimulation` nem transporte. |
| `multiplayer/ScaleLaboratoryLimits.java` | Centraliza os parâmetros aprovados. H/C, negociação, mailbox e spawn têm execução nesta etapa. Bootstrap10s, montagem500ms, frescor250ms, write5s, ledger32 e slots16+C ficam preparados para a integração do protocolo, sem simular timers de I/O ou recibos inexistentes. |
| `multiplayer/SessionSimulation.java` | Guarda explícita de permissão para transporte operacional; default preservado. |
| `multiplayer/LocalSimulationServer.java` | Recusa mundo de laboratório antes de pedir snapshot. No shutdown, fecha sockets e agenda a remoção final dos atores no mesmo owner, antes de encerrar o executor; não cancela essa limpeza com `shutdownNow`. O loop em execução não avança mundo após observar encerramento. |
| `rpg/RpgSkillEngine.java` | Apenas getter cumulativo de eventos emitidos para medir o workload real. Catálogo, execução, dano, cooldowns e retenção permanecem intactos. |

`SessionCapacity`, Coop, codecs6/7/8, consumidor, renderer e pipeline de apresentação não foram alterados nesta etapa. O transporte continua com as duas reservas combinadas de SCALE-002, fila64 e escalonamento legado. A mailbox experimental nunca é ligada a esse loop. IDs/gerações de laboratório não são autenticação, continuidade persistente ou novo wire.

## Validação e limites da evidência

**PASSOU:** rodada final dirigida com **44 testes** — 32 novos e 12 de SCALE-002 — sem falhas, erros ou skips. **PASSOU:** regressão isolada com **395 testes**, também sem falhas, erros ou skips. Não somar essas contagens: elas têm sobreposição.

A regressão foi copiada antes da correção final de isolamento do token. Depois dela, somente `ScaleCommandMailbox.java` e seu teste de lifecycle mudaram; a rodada final recompilou todos os fontes/testes e executou todas as classes novas e SCALE-002 sobre o patch final. O trecho operacional da regressão permaneceu idêntico. Não repetimos a campanha legada inteira após essa correção restrita ao laboratório.

Evidências em `.task-checkpoints/ALPHA-SCALE-003/{regression,final-directed}/`: `summary.json`, XMLs JUnit, logs e cópias isoladas. Java17/Temurin17.0.20.1, Maven offline, JVM headless, homes/logs na cópia e TEMP/TMP/`java.io.tmpdir` dentro do checkpoint.

Comandos executados na raiz, com TEMP/TMP/`JAVA_TOOL_OPTIONS` direcionados ao `tmp` do checkpoint:

```powershell
python -B tools/server_quality/run_quality.py --mode test --offline --tests ScaleReservationsLabTest,ScaleMailboxLabTest,ScaleWorldLabTest,ScaleLeasePublicationTest,ScaleEncounterLabTest,ScaleSessionLifecycleLabTest,ScaleCapacityTest,ScaleAdmissionTcpTest,ScaleCandidateFixturesTest,ServerHandshakeDeadlineTest,ProtocolPropertiesTest,NettyFrameCompatibilityTest,ProtocolFuzzTest,ProtocolTest,ProtocolBoundaryTest,SkillProtocolTest,LocalServerTest,NetworkRobustnessTest,FinalNetworkIsolationTest,Task225ProjectileTcpTest,RpgReconnectIsolationTest,PresentationProtocolTest,PresentationChannelTest,PresentationTransportTest,PresentationConsumerTest,Alpha002LightningTest,Alpha002LightningSessionTest,Alpha002B1ExecutionStateTest,PlayerBlockSessionTest,SharedRpgCombatTest,Task187BackpressureTest,RpgSessionServerTest,RpgAuthoritativeMovementTest,SessionCharacterSelectionTest,Task201CharacterSessionTest --output .task-checkpoints/ALPHA-SCALE-003/regression

python -B tools/server_quality/run_quality.py --mode test --offline --tests ScaleReservationsLabTest,ScaleMailboxLabTest,ScaleWorldLabTest,ScaleLeasePublicationTest,ScaleEncounterLabTest,ScaleSessionLifecycleLabTest,ScaleCapacityTest,ScaleAdmissionTcpTest,ScaleCandidateFixturesTest --output .task-checkpoints/ALPHA-SCALE-003/final-directed

git diff --check -- server
```

| Teste novo | Evidência |
| --- | --- |
| `ScaleReservationsLabTest` | Capacidades2–50; C admitidas mais H pendentes, limite C+H; prazo absoluto com relógio injetado; fechamento concorrente, isolamento e recursos zerados. São reservas de socket, não C+H sockets TCP reais. |
| `ScaleMailboxLabTest` | FIFO, rotação da primeira sessão, limite8/4, recusa do nono, progresso de todos, token removido e reader sem poder aplicar comandos. Em C50:400 entradas máximas e200 aplicações/ciclo. Idades simuladas de33/66ms não comprovam o SLA real de100ms. |
| `ScaleWorldLabTest` | Admissão e spawn determinísticos para2/5/10/20/30/50 no mapa sintético960×640 existente, perfil DEFAULT/raio12 e mob compartilhado. Movimento sem sobreposição; saída/reentrada, assentos, identidade, comandos antigos e isolamento. Alvo aliado não vira vítima; saída limpa seleção. Busca recusa mapa completamente bloqueado sem mover ocupantes. |
| `ScaleLeasePublicationTest` | Barreira em `presentationProofFor`, chamado depois de `lease.admit()` e antes de Welcome/publicação: shutdown devolve conexão e remove ator no mesmo owner, sem publicar peer posteriormente. TCP loopback com apenas uma conexão. |
| `ScaleSessionLifecycleLabTest` | Integração reserva/mundo/mailbox, lease estrangeira/repetida/expirada,100 ciclos de join/comando/leave com recursos zerados, fechamento externo antes do step, shutdown e rejeição de token de outra instância com mesmo id/geração. |
| `rpg/ScaleEncounterLabTest` | Encontros reais com2/5/10/20/30/50 mundos sintéticos: Quatro Relâmpagos conserva corpo fixo, proteção até antes de32 e quatro impactos terminais; dano volta a valer depois, morte impede cast, saída preserva os demais e `fork` mantém capacidade. Morte é provocada por `RpgWorld.receiveDamage`, não por cliente TCP. A geração corrente do alvo é conferida; não alegamos teste novo de rejeição de geração antiga nesse caso. |

A primeira rodada teve seis falhas da mesma expectativa de fixture: no tick32, a IA já pode atacar após o término da proteção `[T,T+32)`. A asserção corrigida toma o HP após o terminal e exige que um dano adicional de1 reduza exatamente1. Nenhuma regra produtiva foi modificada para fazer o teste passar. `directed/` conserva a evidência; `directed-2/` passou30 testes antes dos dois casos finais adicionais.

**PMD7.29:** regras existentes, dez fontes produtivos do delta;152 alertas atuais contra119 do baseline SCALE-002, exit4 em ambos, zero erros de análise/configuração. Os33 adicionais incluem padrões de locks/confinamento/identidade de owner e dois `CloseResource` nos laços que chamam `Lease.release`. Estes devolvem os semáforos, marcam CLOSED e removem a lease sob o monitor; não houve vazamento confirmado. Não declaramos lint limpo nem alteramos estruturas concorrentes para satisfazer regras J2EE inadequadas ao servidor Java simples. XMLs, argumentos e comparação em `lint/`.

**Revisão independente delimitada:** `sg_reviewer`, somente leitura. Encontrou um P2 de isolamento: tokens de duas mailboxes podiam coincidir em id/geração. Corrigido com origem UUID da instância e teste específico; conferência estática e teste final passaram. Veredito final: **sem achados P0/P1/P2 pendentes**, sem excesso de escopo identificado. Conferiu resultados, liberação dos dois alertas `CloseResource`, limites e aritmética do layout proposto; não repetiu testes. Revisão de texto/documentação com `copy-review` e `docs-sync`, sem mudança em documentos históricos ou scripts de distribuição.

Não executamos exportadores de imagem, persistência, campanha de carga, GUI física, dois PCs/Radmin ou infraestrutura externa. `ProtocolFuzzTest` foi regressão, não campanha de fuzzing. B1.5/C1.1 mantêm todos os gates; esta regressão não encerra medições/soaks/homologação. C1.1 e C2 não foram retomadas por consequência.

## Bloqueio comprovado: orçamento de eventos

O teste usa admissão interna real, personagens aetheri nível20, escolha de `bow_long` e cast aceito de slot5 no mesmo tick, sem alterar catálogo. Cada leque emite sete eventos reais do motor:

| C | Casts aceitos / eventos K emitidos | Candidato K=16+2C | Cabe neste workload? |
| --- | --- | --- | --- |
| 2 | 2 /14 | 20 | Sim, somente neste caso |
| 5 | 5 /35 | 26 | Não |
| 10 | 10 /70 | 36 | Não |
| 20 | 20 /140 | 56 | Não |
| 30 | 30 /210 | 76 | Não |
| 50 | 50 /350 | 116 | Não |

As contagens vêm de `emittedEvents()`, não do tamanho da janela legada16. Os buffers legados permaneceram intactos e não constituem feed SCALE; nenhuma lista parcial foi transmitida como estado SCALE completo. A observação de laboratório apresenta contagens cumulativas e tamanhos das janelas, não promete entrega do histórico. Não aumentamos limites, não truncamos eventos de um protocolo SCALE e não alteramos dano/skills.

**Promoção dos perfis5/10/20/30/50 bloqueada.** Mesmo a suficiência geral de C2 exige outros workloads. Recomendação para decisão: fechar stream de eventos versionado com páginas/cursor próprios, retenção finita e recuperação explícita, separado do ACK de terminal; antes de implementar, demonstrar o pico legal completo, byte/heap/fragmentos e saturação por observador. Outra opção é representar um lançamento com seus sete raios num evento estruturado; exige nova revisão do layout e de todos os máximos. Nenhuma opção está implementada ou aprovada por esta entrega.

## Layout preparado para fechamento do protocolo

**Proposta concreta para a próxima aprovação; não é wire implementado, nem schema congelado.** A insuficiência de K impede fechar honestamente os máximos das seções. Nenhum discriminador/opcode foi atribuído ou reservado. Aplicações6/7/8 continuam em execução separada do futuro encontro SCALE, sem downgrade.

Ordem proposta: reservar negociação H → Hello identificando aplicação SCALE própria + seleção → `CONTRACT_OFFER` → `CONTRACT_ACCEPT` exato → reservar sessão C/validar spawn/criar ator no owner → Welcome → bootstrap completo → RESUME. O prazo de2s cobre Hello até aceite/admissão;10s começa no Welcome e termina no RESUME. Toda falha desfaz ator e reservas; estouro de H fecha antes de criar reader. FULL/NO_SPAWN não criam ator; conteúdo continua com seu gate de pronto.

Envelope proposto: prefixo de comprimento `u32` big-endian; body≤4096, começando por VERSION1 e opcode simbólico ainda sem número. Hello/seleção/Welcome podem conservar seus layouts atuais, exclusivamente no fluxo aprovado da aplicação nova. Oferta com **172 bytes de body**, sob o teto256:

| Offset no body / bytes | Campos em ordem |
| --- | --- |
| 0 /2 | envelopeVersion:u8, opcode:u8 |
| 2 /4 | schema:u16, contractRevision:u16 |
| 6 /16 | autoridade UUID em dois u64 |
| 22 /8 | contexto:u64 |
| 30 /32 | digest SHA-256 do contrato |
| 62 /5 | C:u8, H:u8, atores:u16, aparências:u8 |
| 67 /5 | ownerHz:u8, snapshotHz:u8, mailbox:u8, dispatch:u8, ACKsPorCiclo:u8 |
| 72 /24 | seis u32 em ms: negociação, bootstrap, montagem, frescor, write, alvoComando |
| 96 /12 | body:u16, payloadFragmento:u16, montagem:u32, fragmentosTotal/G/K/P:quatro u8 |
| 108 /12 | bytes máximos G/K/P:três u32 |
| 120 /4 | eventos máximos G/K:dois u16 — valores bloqueados para fechamento |
| 124 /6 | slots:u16, limiarTerminal:u16, ledger:u16 |
| 130 /4 | controls/pending/inFlight/ACKinbox:quatro u8 |
| 134 /4 | passoSpawn:u16, candidatosSpawn:u16 |
| 138 /32 | hash binário SHA-256 do conteúdo |
| 170 /2 | máscara de cadências suportadas:u8; flags reservadas:u8 |

Digest proposto: SHA-256 da concatenação dos bytes2..29 e62..171; não inclui o próprio digest nem opcode. Cliente valida cada campo contra seu suporte e confirma o digest exato; conhecer somente C não basta. `CONTRACT_ACCEPT`:38 bytes de body (cabeçalho2, schema/revisão4, digest32). Recusa SCALE:37 bytes (cabeçalho2, schema2, motivo1, digest32; digest zero antes de oferta). Motivos simbólicos: INCOMPATIBLE, FULL, BUSY, INVALID_CHARACTER, CONTENT_BUDGET, NO_SPAWN. A enumeração numérica depende da aprovação do conjunto wire.

Snapshots propostos: G/K/P completos e aplicação atômica; cabeçalho próprio com autoridade16, contexto/corte/tick/fronteira (4×u64), hash32, região (u8+UTF-8≤7), flags/motivo (2×u8), seção/índice/contagem (3×u8), total:u32 e comprimento:u16. Com envelope2, cabeçalho máximo101 bytes; conservar payload≤3971 é conservador frente ao candidato125. Validar todas as identidades/tamanhos antes de reservar montagem; duplicata divergente, mistura de corte/contexto/hash e bytes extras invalidam o lote. Uma montagem/conexão, prazo500ms e frescor250ms; nenhum desses relógios altera combate.

G conserva os campos físicos/aparências/ficha do formato plano auditado; K mantém recursos privados do destinatário; P conserva roster/ativos/recibos por autoridade, participante, geração, execução e fronteira. Usar DTOs SCALE próprios: nunca construir DTO legado com roster ampliado nem filtrar atores para caber. Contagens de eventos precisam de u16 já que o ensaio50 produz350; isso e a decisão de stream/grupo alteram os cálculos anteriores. Os tetos64KiB,18 fragmentos e G12/K3/P3 **não ficam aprovados para esse workload**: exigem novas fixtures e decisão antes do codec. Slots16+C/ledger32 continuam a exigir implementação e prova do lifecycle SCALE; não ampliamos PresentationOwner/app8 nesta etapa.

Pendências para aprovar o layout: estratégia de eventos e overflow/recuperação; máximos reais G/K/P e heap; campos finais de ACK de eventos versus terminal; IDs numéricos de aplicação/opcodes/recusas/schema/revisão; mapeamento canônico de flags/cadências; bootstrap de conteúdo e política de write5s comprovada. Mailbox100ms e frescor/RTT/GC exigem carga contratada e medição, não somente a simulação desta entrega.

## Mapa insuficiente e preservação de gameplay

Os perfis listados encontraram posições legais no mapa sintético testado. Isso não certifica todos os mapas, conteúdo máximo, raio18 ou todos os estados de ocupação. Se os256 candidatos se esgotarem, a busca retorna ausência de posição; a admissão recusa antes do ator e a integração desfaz a reserva da tentativa. Não move ocupantes, não ignora colisão, não escolhe outra região e não promete entrada posterior automática. NO_SPAWN permanece motivo interno/proposto, sem mensagem nova para peers legados.

Respawn e portal lotado continuam com suas regras existentes de recusa/espera. Recomenda-se manter a recusa e oferecer nova tentativa explícita futura, somente depois da decisão de produto; não realocar mortos/ocupantes ou alterar chegada por consequência da capacidade.

## Academy opcional

Mantida a atividade de reservas/semáforos definida em SCALE-002: construir no Spirit Gate Lab um servidor loopback de capacidade2–8, validar startup, distinguir negociação/sessão, devolver recursos em todas as falhas e provar100 ciclos e fechamento concorrente. Objetivo, conceitos, requisitos e aceite continuam disponíveis no relatório anterior. **Nenhum exercício do usuário foi implementado no Lab.** O laboratório interno desta tarefa é validação do servidor.

Leituras úteis do código implementado: `ScaleReservations.acquire`, `Lease.admit/release/close`, `expireNegotiations` para orçamentos e transições; `ScaleCommandMailbox.register/offer/drainTick/remove` para gerações e owner; `ScaleSessionLaboratory.admit/step/leave/close` para rollback e limpeza; `LocalSimulationServer.Peer.publish/closePeer` e `drainDepartures` para a corrida de publicação; `RpgSessionWorld.availableSeat/joinLaboratory` e `ScaleSpawnSearch.find` para assentos/ocupação. Estudar esses pontos é opcional e não exige copiar a solução para o exercício.

## Riscos e rollback

Riscos remanescentes: retenção/eventos insuficientes, custo de simulação/captura ainda não medido, protocolo e lifecycle SCALE sem implementação, capacidade de mapas reais não comprovada e shutdown operacional assíncrono cuja limpeza depende do progresso do owner. Testes locais não substituem B1.5/C1.1, carga30/50, GUI, humanos ou rede física.

Rollback localizado: encerrar o ensaio e aguardar limpeza; comparar com `before/` e devolver somente os hunks desta etapa nos cinco fontes modificados, preservando integralmente SCALE-002. Retirar os cinco novos fontes de produção, os seis novos testes e este relatório se não houver dependentes posteriores. Preservar evidências e mudanças alheias; não usar HEAD/reset/clean para restaurar o checkout e não trocar binário com sockets vivos. Executar regressão2 antes de reabrir ensaio. Não houve commit, push, persistência, ORG-03, assets, saves, distribuição ou infraestrutura externa. Monitor somente consultado; seu status gravado não lista pendências/falhas, sem iniciar/configurar processo.

Próximo passo recomendado: decidir a retenção/representação de eventos e fechar o layout SCALE com novas fixtures de máximos antes de autorizar seu codec e transporte.
