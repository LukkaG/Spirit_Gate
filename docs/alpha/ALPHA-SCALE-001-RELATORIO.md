# ALPHA-SCALE-001 — avaliação da expansão para cinco participantes

> Meta revista em 29/11/2026: **20–30 participantes simultâneos; estresse separado de 50; cinco é marco intermediário.** O [adendo de capacidade](#adendo-de-capacidade-29112026) abaixo substitui as recomendações de teto cinco/SCALE5, sem reescrever evidências históricas. Default operacional continua dois. Preparação de contrato, sem autorização de implementação C/D ou homologação nova.

24/11/2026, America/Sao_Paulo. Pacote `ALPHA-INFRA-PACK-001`.

**Estado: preparação arquitetural; contrato e implementação pendentes de aprovação. Capacidade permanece em dois participantes. Não homologado para três, quatro ou cinco.**

## Escopo e estado inicial

Inventário estático do checkout `beco`, HEAD `11f4cbe5cc4586e0ea2744f97951c671941f2491`, preservando alterações locais B1/B2/B3/C1. Foram consultados o plano anexado, seção TASK 05, `AGENTS.md`, política de autonomia, skills de servidor/verificação multiplayer e contrato B1.5. Esta preparação independe da ativação remota; a execução física e qualquer abertura de Alpha dependem dos gates anteriores.

Somente este relatório foi criado nesta frente. Não houve patch de servidor, cliente, schema, conteúdo, teste ou configuração. Não foram executados testes nem medições nesta frente; números anteriores da C1 não são resultados de cinco participantes.

## Limites confirmados no código

Caminhos relativos à raiz do repositório. O inventário aponta bloqueios concretos; não certifica ausência de outras dependências transitivas.

| Área | Evidência no código | Consequência para cinco |
| --- | --- | --- |
| Transporte/admissão | `server/src/main/java/com/projetok/multiplayer/LocalSimulationServer.java`: `Semaphore(2)`, aquisição antes do Hello, liberação em `closePeer()` idempotente | A reserva abrange conexões em negociação; definir capacidade de conexões e participantes antes de tornar configurável. A recusa atual por lotação fecha o socket, sem resposta específica. |
| Sessões/perfis | `multiplayer/RpgSessionWorld.java`, construtor: `races.size()!=2`; ambos os caminhos de join recusam `sessions.size()>=2` | Alterar somente o semáforo deixa a admissão do mundo recusando os demais. |
| Assentos/spawn | `RpgSessionWorld.joinCharacter`: assento binário 0/1, duas raças, deslocamento vertical de 110 px para o segundo; busca horizontal finita `{0,40,-40,80,-80}` | Cinco exigem política explícita de assentos/spawns e recusa segura por falta de espaço, preservando colisão e gameplay. |
| Encontro compartilhado | `server/src/main/java/com/projetok/rpg/SharedRpgEncounter.java`, `join`: `players.size()>=2` | Terceiro participante provoca exceção mesmo após ampliar as outras admissões. Mudança deve ser restrita à capacidade autorizada; o encontro também atende outros usos. |
| Owner/comandos | `LocalSimulationServer`: executor proprietário único, período 33.333.333 ns, fila global de comandos 64, iteração sobre peers/sessões | Não há prova de orçamento suficiente para cinco. Preservar período e limite; medir disputa e recusas por participante, sem aumentar a fila automaticamente. |
| Recursos por peer | `LocalSimulationServer.Peer`: controls4, outgoing1, snapshot de skills substituível, reader/writer próprios; prazo de negociação total 2 s | Mais conexões multiplicam threads, buffers de socket, cópias e trabalho de controle. Não confundir limite global64 com capacidade64 por jogador. |
| Identidade | `LocalSimulationServer`: contador de conexão até 1.000.000; `RpgSessionWorld`: sessão e identidade derivadas da instância+ID; apresentação adiciona autoridade/contexto/geração | Esses identificadores não constituem autenticação ou continuidade persistente. Validar reuso, contexto antigo e desconexão concorrente sem trocar seu significado. |
| Atores físicos | `multiplayer/Protocol.java`: `MAX_ACTORS=8`, validado no DTO `State` e no parser | Oito inclui jogadores, inimigos e NPCs, não oito jogadores além do mundo. Cinco deixam no máximo três posições para os demais atores em um snapshot de oito. |
| Conteúdo | `server/src/main/java/com/projetok/studio/WorldContent.java`, `encode`: inimigos+NPCs globais limitados a seis; `RpgSessionWorld.combatSnapshotFor` acrescenta inimigos/NPCs à lista de jogadores | O orçamento histórico seis+dois não demonstra compatibilidade com cinco. A validação é global, enquanto o snapshot inclui atores da região; verificar ambos e o conteúdo exato. Não truncar listas para ocultar excesso. |
| Aparências legadas | `Protocol.SessionState`: no máximo duas aparências, IDs distintos e coerentes com atores físicos | Cinco personagens completos não cabem no contrato atual das aplicações 6/7. A contagem wire em um byte não autoriza ampliar o limite semântico. |
| Frames legados | `Protocol`: body máximo4096, prefixo4 externo; estados aninhados, eventos de combate16, missões8; `SkillProtocol.State`: eventos16, cinco cooldowns privados | Mais participantes podem estourar DTOs, eventos ou body mesmo se a quantidade de atores isoladamente couber. Não elevar MAX_FRAME nem truncar eventos silenciosamente. |
| Owner de apresentação B1 | `multiplayer/PresentationOwner.java`: participantes2, slots18/observador, limiar de terminais16 | A prova de reserva16+2 depende de até dois ativos. Cinco ativos exigem nova prova de reserva e orçamento de degradação. |
| Proof/schema B1 | `multiplayer/PresentationProtocol.java`: aplicação8/schema1; Proof escreve e exige participantes2, slots18, ledger32; G5297/K1201/P839, fragmento3971 | Peer8 atual recusa limites diferentes. Uma configuração5 não é negociada por esse Proof. Não alterar o significado de schema1 em silêncio. |
| Codec/remontagem B1 | `multiplayer/PresentationCutCodec.java`: escrita e leitura limitam roster2/ativos2/terminais18; valida igualdade roster/atores físicos; seções completas antes de aplicar | Fragmentar G/K/P não remove limites de roster, ativos ou bytes lógicos. A capacidade5 é incompatível com as validações atuais. |
| Ledger/ACK B1 | `multiplayer/PresentationChannel.java`: ledger32, inbox4, um inFlight e conclusão correspondente; canal e dívida por observador | Cada observador mantém sua própria retenção. Cinco não autorizam elevar tetos, apagar dívida por idade ou permitir que observador parado bloqueie owner/combate. |
| Consumidor B2 | `multiplayer/PresentationConsumer.java`: recusa roster/ativos acima de dois e recibos acima de18; aplicação restrita à thread apropriada | Ampliar somente servidor causa rejeição no cliente. Preservar restauração visual, frescor, geração e ACK de corte efetivamente aplicado. |
| Projeção B3 | `multiplayer/LightningProjectionRenderer.java`: `view.projections().size()>2` retorna lista vazia | Cinco execuções podem resultar em ausência de projeções. Necessária decisão e teste visual próprios, sem alterar corpo/dano/invulnerabilidade. |
| Colisão/seleção | `RpgSessionWorld`: corpos de outros jogadores na região, respawn, portais e revisão; `LocalClient.selectTarget`: seleção por atores e classes de IDs | Há iterações sobre participantes e verificações por região; a presença de coleções genéricas não comprova custo, ordenação ou UX para cinco. Testar alvos aliados, geração de inimigo, morte e saída do alvo. |

Os caminhos abreviados `multiplayer/` acima ficam sob `server/src/main/java/com/projetok/`. Sessões, autoridade e público observado são dimensões diferentes: admitir cinco globalmente não prova que cinco possam observar a mesma região com o conteúdo máximo.

## ADR proposto — capacidade experimental sem alterar contratos existentes

**Situação: PROPOSTO, não aprovado nem implementado.** O plano exige aprovação arquitetural antes de implementar. A incompatibilidade de aparências6/7 e do Proof/codec/consumidor8 impede tratar o trabalho como alteração de constante.

| Alternativa | Impacto e condição |
| --- | --- |
| A — manter dois | Preserva contratos e permite concluir C1.1–C4. É a configuração operacional recomendada enquanto não houver decisão de arquitetura. Não entrega expansão. |
| B — versão negociada própria para cinco | Recomendação para a futura expansão: manter entradas/limites antigos, default2, e capacidade experimental5 somente mediante opt-in integral de servidor e clientes compatíveis. ADR posterior deve definir aplicação/schema, tetos, roster, aparências, eventos, conteúdo e recusa. Não reservar discriminadores nem presumir compatibilidade wire agora. |
| C — limitar cada região/observação a dois | Pode preservar alguns envelopes existentes, porém altera distribuição do mundo, visibilidade, interação e expectativas de combate. Não satisfaz automaticamente cinco jogadores juntos. Exige aprovação de produto/arquitetura e prova de compatibilidade de cada aplicação. |

A alternativa B deve definir explicitamente os seguintes contratos antes de qualquer patch:

- Capacidade padrão2; experimental5; sexta conexão recusada antes de criar ator e sem consumir reserva permanentemente. Diferenciar negociação pendente, sessão admitida e lotação; escolher formato de recusa compatível, sem inventar mensagem para peers antigos.
- Limite de atores por snapshot considerando jogadores+NPCs+inimigos. Preservar bytes6/7 e decidir se esses peers ficam restritos a servidores/cenas2 ou se uma nova entrada negociada atende o cenário5. Não apresentar rejeição de cliente legado como compatibilidade universal.
- Novo orçamento completo de G/K/P, body, quantidade de fragmentos, montagem e validação pré-alocação. Fixtures de máximos precisam demonstrar tamanhos reais e round-trip; a fragmentação existente não autoriza payload ilimitado.
- Reserva de até cinco ativos: manter slots18 implica rever o limiar de terminais; preservar limiar16 pode requerer ao menos21 slots por observador. São alternativas de orçamento, não valores aprovados. Refazer a prova de transição de ativos para terminais sem alocação adicional e os limites de Proof/codec/consumidor.
- Saturação visual mantém dívida limitada e degrada apresentação sem bloquear comandos, owner ou dano. Preservar ACK da autoridade/contexto/corte/fronteira corretos, inclusive ACK antecipado durante write e substituição de pending.
- Assentos, raça sintética e spawn sem sobreposição, incluindo entrada com mortos, portal bloqueado e reconexão. Não modificar colisão ou regras de skill para acomodar lotação.
- Coexistência B1/B2/B3: servidor, decoder, consumidor e renderer precisam concordar com a versão; aplicação8 atual continua opt-in e não vira padrão por consequência desta expansão.

## Impactos a medir

**Memória:** somente multiplicar o orçamento proposto de retenção256KiB/observador daria512KiB para dois e1.280KiB para cinco. É aritmética de teto, não heap medido; se os slots mudarem, o orçamento precisa ser recalculado. Outgoing/inFlight, buffers de montagem/socket, threads, snapshots e estruturas compartilhadas ficam fora dessa conta. Não contar o objeto compartilhado cinco vezes nem ignorar as referências por observador.

**CPU/owner:** mais sessões e observadores ampliam captura, validação, comandos e aplicação de transições. Pares dirigidos de observação entre jogadores passam de2 para20; isso não implica multiplicação exata por dez no custo total, mas impede assumir crescimento linear2,5. Colisões/seleção de alvos, reconciliação e casts simultâneos devem ser medidos sem paralelizar variantes comparativas.

**Rede:** o teto antigo de lote7853bytes a30Hz corresponde235.590bytes/s por peer; multiplicação ingênua por cinco seria1.177.950bytes/s, mais ACK/controle. Esses números pertencem ao envelope antigo e não dimensionam o novo roster/payload. Recalcular após o schema; medir bytes escritos, substituições e bloqueio real, não apenas enqueue.

**Legado:** preservar os18 golden frames históricos byte a byte é necessário, mas insuficiente: precisam existir regras de admissão documentadas que impeçam enviar roster/cena incompatível ao peer antigo. Atores8 e body4096 continuam invariantes até decisão explícita.

## Plano de verificação após aprovação

1. **Contrato/codec, unitário:** fixtures máximas legais de cinco com conteúdo aprovado, aparências, G/K/P, atores e eventos; round-trip, excesso rejeitado, fragmentos inválidos e parser antigo recusando a nova versão com causa segura. Os limites antigos devem continuar rejeitando cinco onde assim definido. Sem essas provas, não iniciar TCP5.
2. **Admissão/lifecycle, integração e TCP:** casos1→2→3→4→5; sexta reserva recusada; timeout e falha de bootstrap devolvem capacidade; saída durante join e desconexões concorrentes não duplicam IDs/gerações. Cena sintética em memória, barreiras determinísticas e nenhum save real. Verificar ausência de ator da conexão recusada e possibilidade de nova admissão após saída.
3. **Autoridade e observadores, integração e TCP:** cinco movimentos/casts concorrentes, colisão, alvos aliados/inimigos, morte/revive e saídas; Quatro Relâmpagos conserva corpo fixo,32ticks e quatro impactos terminais por execução normal. Repetir observador lento, parado e leitura sem aplicação/ACK, assertando tetos e progresso dos demais. ACK antigo não libera recibo de nova geração.
4. **Carga e teardown, processos isolados:** comparar dois/cinco no mesmo host/JDK/GC/conteúdo/roteiro, com gates quantitativos previamente aprovados. Registrar CPU,RSS,heap/GC,TPS,tick/lag p50/p95/p99,bytes/s,filas,capturas,erros e desconexões. Definir soaks, repetições e100ciclos antes de executar; não reutilizar o harness N/N30 atual como se já cobrisse cinco ou todos os perfis. Heap sem GC comparável é inconclusivo.
5. **Homologação física:** após C1.1/C2/C3 e autorização da rede privada, registrar cinco clientes reais distribuídos, SO/JDK/build/hash, versão de protocolo, revisão e modalidade de túnel. Executar movimento/casts simultâneos, alvos, observadores, desconexão/reconexão, foco/HUD/sprites e encerramento. Identificar separadamente cliente sintético, headless, gráfico e jogador humano. Cinco sockets automatizados não equivalem a cinco pessoas homologadas.

Os testes automatizados devem usar cópias isoladas e destinos novos sob `.task-checkpoints`, Maven offline quando aplicável e ausência de exportação de arte/banco/saves. Nenhum comando executável5 é fornecido porque a API/configuração de capacidade ainda não existe; inventar flags produziria roteiro falso. Regressão2 deve anteceder e suceder a campanha5.

## Gates e critérios de aceite

| Gate | Estado nesta entrega | Evidência necessária |
| --- | --- | --- |
| Contrato arquitetural5 | PENDENTE DE APROVAÇÃO | Decisão de alternativa, versões, tetos, admissão, saturação, spawn, legado e rollback. |
| Implementação experimental5 | NÃO IMPLEMENTADA | Default2, opt-in5 explícito e invariantes satisfeitas em todos os componentes. |
| Cinco sustentados/sexta recusa | NÃO TESTADO | TCP real, progresso autoritativo e liberação de recursos, sem contagem inflada de reexecuções. |
| Desempenho/memória | NÃO MEDIDO | Comparação2/5, workload representativo, soaks e teardown dentro dos gates aprovados. |
| Homologação distribuída | NÃO EXECUTADA | Clientes reais identificados e roteiro físico concluído; rede privada autorizada. |
| Alpha com cinco | BLOQUEADA | Gates anteriores, ausência deP0/P1 impeditivos, legado preservado e aprovação operacional. |

## Revisão, riscos e reversão

Esta avaliação foi produzida por subagente de estratégia de testes, somente a partir de leitura do código e do plano; não substitui a revisão independente do futuro patch. Revisor final deve conferir especialmente Proof2, aparências2, limites de roster/ativos no codec/consumidor, guarda de projeções2 e a prova de reservas de terminal. O relatório do pacote registra a revisão desta preparação.

Riscos residuais: inventário estático não é auditoria exaustiva, sem medição de cinco, sem autenticação nova e sem validação física. Não há capacidade comprovada de três a cinco. A conclusão desta frente é **PREPARADO PARA DECISÃO ARQUITETURAL; EXPANSÃO BLOQUEADA ATÉ APROVAÇÃO**, preservando default2.

Rollback desta preparação: retirar somente este arquivo após conferir dependências posteriores. Nenhum runtime mudou. Rollback futuro da expansão deverá encerrar sessões experimentais de forma controlada, conferir recursos/listener, voltar à configuração/artefato aprovado2 e executar smoke/regressão2; não trocar binário com sockets vivos, apagar saves ou aplicar reset global. Reduzir capacidade não deve expulsar três jogadores silenciosamente.

Próximo passo proposto: após os gates da Alpha inicial, submeter a alternativa B com orçamento/schema e política de admissão concretos à aprovação arquitetural; só então implementar capacidade5 experimental.

## Retomada de 25/11/2026: ADR SCALE-B para decisão

**PROPOSTO, AGUARDANDO APROVAÇÃO DO CONTRATO.** A solicitação atual seleciona B como direção preferencial, sem autorizar implementação. Esta seção detalha a decisão no relatório existente; as seções anteriores conservam o histórico. Não existe capacidade cinco implementada ou medida.

### Negociação, admissão e compatibilidade

Proposta: manter o envelope de transporte VERSION=1 e todas as aplicações existentes com seus bytes/limites. Criar uma aplicação experimental específica, identificada aqui por `SCALE5` simbólico, com schema próprio. O número wire só será escolhido após inventário de discriminadores e aprovação; não reutilizar aplicação 8/schema1 nem reinterpretar Proof antigo. Serviço padrão continua com capacidade dois. Capacidade cinco exige modo experimental explícito no servidor e cliente compatível; serviço experimental recusa 6/7/8 antes de criar personagem. Não há downgrade automático. O modo dois permanece disponível em execução separada; não misturar peers legados no mesmo encontro cinco.

Proof novo deve declarar aplicação/schema, autoridade/contexto, hash, cadência, capacidade, atores, aparências, limites de eventos G/K, slots/limiar terminal, ledger e todos os tetos de bytes/fragmentos abaixo. Divergência em qualquer valor impede admissão. Validar tamanho antes de alocar; Proof tem orçamento proposto de 128 bytes de body. Confirmar o layout exato e fixtures antes do primeiro patch. Nenhum número indefinido pode virar default implícito.

Reserva de transporte: cinco vagas totais incluindo negociação e sessões admitidas, prazo de Hello/Proof de dois segundos preservado. Sexto socket é fechado antes de criar ator. Peer novo que recebeu negociação válida pode receber recusa finita `INCOMPATIBLE`, `FULL`, `CONTENT_BUDGET` ou `NO_SPAWN`; peer antigo continua com a recusa que seu contrato consegue decodificar, sem receber mensagem SCALE5. Toda falha devolve a reserva uma única vez. IDs de conexão continuam efêmeros; isso não implementa conta ou continuidade de personagem.

### Orçamento físico e aparências

Proposta de teto: cinco jogadores e seis atores de conteúdo no total, com até onze atores em uma região/snapshot; no máximo cinco aparências vinculadas a jogadores físicos distintos. Os seis incluem NPCs e inimigos e conservam a restrição global atual de conteúdo. Não ampliar conteúdo ou alterar regras de spawn por consequência. Verificar orçamento ao carregar revisão e antes de admitir; recusar revisão/admissão incompatível, nunca truncar lista de atores. Aparências usam catálogo existente, sem gerar assets novos ou expor ficha privada de outro jogador.

Novo DTO próprio para o modo cinco; `Protocol.State`, `SessionState` e `SkillProtocol.State` antigos mantêm limites oito/dois/dezesseis. Proposta de eventos por corte: combate32 e skills32, monotônicos e sem duplicatas, cooldowns privados cinco por destinatário. A política de retenção de eventos deve demonstrar que uma janela não perde resultados obrigatórios sob cinco casts simultâneos; apenas dobrar o DTO não prova isso. Recibos lifecycle continuam em P. Se os limites não cobrirem a carga máxima legal, o contrato volta para decisão antes de implementar, sem descarte silencioso.

### G/K/P e fragmentação

Limites conservadores propostos, derivados dos layouts planos atuais; são aritmética estática, não serialização executada:

| Seção | Derivação | Teto lógico |
| --- | --- | --- |
| G | 5297 + três atores de279 + três aparências de100 + dezesseis eventos de combate de53 | 7282 bytes |
| K | 1201 + dezesseis eventos de skill de69 | 2305 bytes |
| P | três contagens + cinco roster de16 + cinco ativos de60 +21 terminais de38 | 1181 bytes |
| Montagem | G+K+P, um corte por contexto | 10768 bytes |

Ator279 inclui texto UTF-8 até240 bytes e campos físicos; aparência100 inclui ID e três strings de31; evento K69 usa nome ASCII até31. Essas contas dependem de manter os demais campos e limites atuais. Campos novos exigem recalcular tudo. Fixtures devem provar cada tamanho, inclusive nomes UTF-8 máximos e fichas, e rejeitar excesso antes da montagem.

Preservar body4096 e payload3971, com cabeçalho máximo125 e prefixo4. G ocupa duas partes, K/P uma cada: até quatro frames e11284 bytes no fio por lote. Fragmentos carregam autoridade/contexto/cut/tick/frontier/hash/região consistentes; duplicatas conflitantes, contagens/totais inválidos ou mistura de cortes são recusados. Remontagem incompleta não altera cena nem gera ACK. Prazo de montagem500ms e frescor visual250ms seguem o comportamento aprovado atual, sujeitos a verificação da experiência cinco. Não converter tempo global em tick de mundo por aproximação.

Tetos de lote a10/15/30Hz:112840/169260/338520bytes/s por observador, mais ACK e controles separados; a30Hz cinco observadores chegam a1692600bytes/s de teto aritmético. Não são banda requerida medida nem promessa de desempenho. Mantendo ACK48bytes e30/s, teto adicional1440bytes/s por peer. Janela de60s aceita no máximo um lote de borda, conforme contrato anterior.

### Reservas de terminais, ledger e ACK

Escolha proposta: conservar limiar de dezesseis terminais e ampliar exclusivamente no modo cinco para21slots por observador. Prova obrigatória: com dezesseis dívidas e cinco ativos já anunciados, cada ativo converte no próprio slot reservado e termina em até21 terminais; não depende de alocação adicional, ACK, writer ou expulsão. Ao atingir limiar, impedir novos anúncios e degradar apresentação, preservando casts/dano físicos. Slots por observador, identidades completas e contador de referências continuam limitados. Cinco observadores podem reter105slots; estados compartilhados não são contados cinco vezes no heap.

Ledger permanece32 por observador, inbox ACK4, pending1, inFlight1, conclusão1, controls4 por peer e commands64 global. Owner permanece30Hz. Não aumentar filas para acomodar cinco. Proposta de retenção lifecycle: máximo256KiB por observador, total1280KiB, excluídos montagem/pending/inFlight/socket/thread; medir objetos alcançáveis e compartilhados antes de aprovar a implementação final. Um objeto grande não pode ser justificado por caber no wire.

ACK confirma corte completo efetivamente aplicado, autoridade/contexto/cut/frontier exatos. ACK de slot ou geração antiga nunca libera ocupante novo. Preservar tratamento limitado de ACK que chega antes da conclusão de write; write falho não publica. Saturação degrada apenas apresentação, nunca bloqueia owner ou aplica dano tardio. Não apagar dívida por idade. Retomada deve drenar em até duas capturas elegíveis após ACK processado quando não houver outras reservas ativas. Cliente restaura visibilidade com corte incompleto/velho/degradado; renderer aceita até cinco projeções apenas na nova modalidade.

### Assentos, spawn e rollback

Cinco assentos livres estáveis por sessão, liberados no leave; reconexão obtém nova identidade. Não indexar raça ou aparência por um booleano primeiro/segundo. Usar seleção já validada do personagem. Busca proposta de spawn percorre deterministamente candidatos do conteúdo aprovado, checando limites, obstáculos, NPCs/inimigos e corpos de outros jogadores com as mesmas regras físicas. Se não houver cinco posições legais, recusar `NO_SPAWN` antes do join, sem teletransportar ocupante, tornar corpo intangível ou alterar colisão. Cobrir entrada simultânea, morto/respawn, portal e revisão durante join.

Gates antes de implementação: aprovar este contrato e identificadores wire; demonstrar fixtures máximas/prova de reserva; definir retenção de eventos sob carga e candidatos reais de spawn. Após implementação autorizada: golden18 legados, TCP1→5/sexto recusado, falha/timeout devolvendo vaga, casts e cancelamentos legais, pressão/ACK/ABA, matriz comparável dois/cinco e100teardowns, depois homologação física própria. Gates de desempenho atuais não são relaxados; ausência de evidência é inconclusiva.

Rollback: suspender admissões experimentais, encerrar conector e todas as sessões cinco, conferir ausência de threads/listener, selecionar artefato dois por checksum e repetir regressão/smoke correspondente antes de reabrir. Não reduzir capacidade com cinco sockets vivos nem reinterpretar o estado cinco com parser legado. Progresso é descartável somente se a política C4 for aprovada; rollback não constitui migração de saves. Nenhuma constante, opcode, DTO, conteúdo ou protocolo foi alterado nesta preparação.

## Adendo de capacidade: 29/11/2026

### Situação, evidência e autorização

**PROPOSTO.** Meta Alpha: 20–30 participantes ativos no mesmo encontro, inclusive na mesma região. Marcos: 2, 5, 10, 20 e 30; 50 é estresse, sem compromisso de serviço sustentado. Capacidade configurável não significa capacidade homologada. Padrão dois permanece até homologação e decisão operacional explícita; não há suporte novo implementado ou medido nesta revisão.

Baseline desta leitura: branch `beco`, HEAD `a10335e0fd9b6294a13e278e0b39715176627fc8`, com alterações locais de governança/contexto preservadas. Reutilizado o inventário acima; reconferidos seletivamente admissão/filas em `LocalSimulationServer`, perfis/assentos em `RpgSessionWorld`, `SharedRpgEncounter.join`, constantes de `PresentationOwner`/`PresentationProtocol` e guardas do consumidor/renderer. Permanecem os bloqueios identificados para dois. O POM confirma Java 17 e testes JUnit; o runner existente e `PresentationCalibration` são referências de reaproveitamento, não clientes de carga multiprocesso prontos.

Fontes pertinentes: [estado atual](../context/CURRENT-STATE.md), [política](../agent/SPIRIT-GATE-AUTONOMY-POLICY.md), [B1.5](ALPHA-002-B1-5-EXECUCAO.md), [C1.1, campanha e gates](ALPHA-002-C1-1-RELATORIO.md#campanha-b15-contrato-e-lacunas-verificadas), [compatibilidade B1](ALPHA-002-B1-COMPATIBILIDADE-E-LIMITES.md) e [C2](ALPHA-002-C2-RELATORIO.md). As autorizações posteriores registradas em CURRENT-STATE prevalecem sobre vetos históricos superados; este pedido não amplia essas autorizações. C1.1/C2 podem prosseguir independentemente por seus próprios escopos, sem ativação externa por consequência deste adendo. O status salvo do monitor não lista pendências/falhas, mas seu timestamp antigo não comprova saúde atual; monitor não iniciado nem reconfigurado.

### Contrato arquitetural recomendado

Manter Java 17, sockets TCP do JDK, Swing/Java2D e owner único a 30 Hz, com readers/writers separados. Toda mutação de movimento, colisão, combate, cooldown, progressão e lifecycle continua no owner. Nenhum I/O de socket/disco, espera de writer ou chamada de cliente dentro do tick. Não há gargalo medido que justifique trocar stack, introduzir engine ou dividir simulação entre threads.

Recomenda-se evoluir a alternativa B anterior para uma aplicação experimental **SCALE** simbólica, independente do número de jogadores. Não reservar opcode agora. Um contrato versionado comporta capacidades declaradas até 50; não criar versões SCALE5/SCALE10/SCALE30. O modo legado permanece com limite dois e seus DTOs/bytes originais. O modo SCALE começa também com default dois e exige ativação explícita nos dois lados; parâmetros só são carregados no startup, validados antes do listener. Mudança inválida falha no startup; sem clamp, ajuste automático, hot reload ou expulsão ao reduzir capacidade.

Separar no contrato: `C` sessões configuradas; `H` negociações simultâneas; `A=C+6` atores públicos; `E_G=16+4C` eventos de combate; `E_K=16+2C` eventos de skills; `S=16+C` slots lifecycle por observador; ledger 32. Nomes são conceituais, não flags existentes. Faixa candidata `2≤C≤50`; perfis oficiais de ensaio 2/5/10/20/30, com perfil de estresse 50 explicitamente identificado. Conteúdo mantém no máximo seis NPCs/inimigos globais aprovados; nenhuma expansão de conteúdo/assets. Validar também conteúdo técnico sem bundle; orçamento por região não pode ultrapassar o global. A capacidade anunciada só pode ser admitida onde existam posições legais.

| Componente | Alteração necessária após aprovação | Invariante / prova necessária |
| --- | --- | --- |
| `LocalSimulationServer`, `SessionSimulation` | Injetar contrato de capacidade no caminho SCALE; separar reserva de negociação e sessão; limitar conexões, agendamento e filas por peer | Default/fluxo legado dois intactos; timeout e toda falha liberam reserva exatamente uma vez; socket recusado não cria ator |
| `RpgSessionWorld` | Remover dependência binária apenas no caminho novo: perfis, joins, assentos, aparências, construção de snapshots, revisões e leave | Identidade efêmera + geração/contexto preservados; ficha/cooldowns privados por destinatário; regressão offline/Coop |
| `SharedRpgEncounter`, `RpgWorld`, `RpgSkillEngine` | Parametrizar teto do encontro e auditar custo de colisão/alvos/NPCs/eventos; manter ordem das regras | Sem mudar dano/IA/colisão/energia/cooldown; thunder_5 sólido em `[T,T+32)`, quatro impactos terminais, sem skillReappear |
| Spawn/respawn/portais | Assentos livres estáveis, sem indexar raça por primeiro/segundo; busca determinística finita de candidatos em memória, com teto de tentativas revisado por mapa | Mesmas regras físicas, sem mover ocupante/intangibilidade; sem posição legal: recusa antes de join. Respawn e portal lotados exigem política aprovada, não inventar teleporte |
| Novo DTO/codec/Proof | Roster C, aparências C, atores A, eventos E_G/E_K, layouts e fragmentação próprios | Nunca construir `Protocol.State`/`SessionState` legados com C>2; validar comprimentos antes de alocar; fixtures máximas |
| `PresentationOwner`/`Channel` | Reserva S, nova prova de saturação, contadores por observador, retenção em bytes | Dano/owner independem de ACK; não apagar dívida por idade nem compartilhar dívida entre sockets |
| Consumidor/`LocalClient`/renderer | Aplicação atômica G/K/P, montagem limitada, seleção de alvo/roster/projeções até C, cache limitado por catálogo | Preservar thread de UI, corpo visível em falha/degradação, geração/frescor; headless não comprova EDT, HUD ou FPS |
| Harness/sondas | Separar servidor de geradores, relógios e coleta; reaproveitar codecs e casos funcionais existentes | Instrumentação não determina resultado do jogo; bounded buffers e exportação fora do owner |

### Admissão, justiça e congestionamento

Proposta SCALE: `H=min(C,4)` negociações pendentes e até C sessões, no máximo `C+H` sockets gerenciados. Antes de criar reader, reservar negociação; concluir Hello/seleção/Proof/aceite do contrato em prazo total de dois segundos, sem renovar por byte. Validar versão/tetos e reservar vaga de sessão antes de criar ator; falha do join/Proof/bootstrap ou saída concorrente desfaz ator e reservas idempotentemente. Conteúdo READY/RESUME conserva lifecycle próprio; definir no schema um timeout finito de bootstrap, sem usar ausência de ACK para deixar reservas eternas. A separação permite negociar uma recusa mesmo com sessões cheias, mas não garante proteção contra DoS. Excesso de H fecha socket imediatamente, sem reader extra. Backlog de SO é recurso distinto, a registrar e limitar no ambiente de ensaio.

Recusas SCALE enumeradas e finitas: INCOMPATIBLE, FULL, CONTENT_BUDGET, NO_SPAWN e BUSY. Só enviar mensagem nova depois de identificar aplicação SCALE; sem espaço para negociar ou para peers antigos, fechamento/erro já compatível. Medir recusas, negociação expirada e latência de admissão. Não usar IP/nome como identidade, não criar conta/token de continuidade, retry ou reconexão transparente. Reentrada cria nova sessão/geração e não herda comandos/ACKs antigos.

Fila atual64 não demonstra capacidade para 30: com limite atual120 mensagens/s por peer, 30 permitem3.600/s e50 permitem6.000/s; uma drenagem de64 por tick a30Hz atende no máximo1.920 comandos/s, sem contar custo de simulação. ACK/Ping não são todos comandos, mas o teto bruto já invalida uma suposição de suficiência. Aumentar a fila só mascara backlog.

Proposta para aprovação: no caminho SCALE, caixa de comandos por sessão com oito entradas, máximo quatro comandos aplicados por sessão/tick em round-robin estável. Total de entradas ≤8C, teto de despacho ≤4C/tick, mantendo limite120 mensagens/s por peer e ACK fora da caixa. Não confundir teto de despacho com CPU disponível. Sem descarte de skill/compra/interação já aceita; caixa cheia encerra somente o peer infrator pela política finita de transporte. Não coalescer movimento até provar semântica e ordenação. Caixa global64 fica reservada a admissão/lifecycle/controle, com admissão limitada por H e saídas idempotentes que não dependem de espaço nela. Preservar processamento de saída mesmo sob flood. Essa mudança de escalonamento requer aprovação C e regressão de ordenação; legado mantém política atual.

Por peer: controls4, snapshot pending1 + inFlight1, conclusão de write1, ACK inbox4, ledger32; no máximo4 ACKs consumidos/ciclo/peer. Controlar custo agregado (30 peers:120 ACKs/ciclo;50:200), sem colocar ACK na fila de gameplay. ACK até30/s e teto120 mensagens/s incluem contagem agregada de mensagens daquele socket. Prioridade limitada de controles entre lotes, sem starvation de snapshot. Slow writer não bloqueia owner; substituição só do lote pending inteiro. Medir write/flush e buffers do kernel; ausência de leitura por poucos segundos não prova saturação TCP. Prazo de write/congestionamento e eventual desconexão precisam ser fechados no contrato antes do patch; sem fila ilimitada ou retransmissão de aplicação sobre TCP.

### Orçamento de wire e memória

Números abaixo são **tetos candidatos calculados**, não consumo medido nem SLA. Exigem fixtures de serialização e revisão do layout antes de execução. Mantêm body4096, prefixo4, cabeçalho máximo125 e payload3971 por fragmento. Contagens até216 no perfil50 cabem em uint8; comprimentos abaixo de65536 não dispensam caps explícitos. Proof candidato body≤256 anuncia C/A/E_G/E_K/S, limites de bytes/fragmentos, ledger/filas, cadência, tempos e revisão de contrato; decoder valida oferta dentro do schema suportado e cliente confirma o contrato exato antes de criar ator. Não usar igualdade cega com C compilado no cliente; não negociar campos opcionais implicitamente.

Derivação reaproveita o layout plano auditado: G antigo5297 + `(C−2)×279` atores + `(C−2)×100` aparências + `4C×53` eventos = **4539+591C**. K antigo1201 + `2C×69` eventos = **1201+138C**. P =3 contagens + `16C` roster + `60C` ativos + `38(16+C)` recibos = **611+114C**. Total lógico **6351+843C**. Eventos são janelas limitadas; seus tetos são candidatos a testar com a taxa máxima legal, não garantia de entrega nem limite de ações autoritativas. Se houver overflow legal, retornar para decisão de retenção/stream/recovery, sem perder resultados, desacelerar skill ou elevar bytes silenciosamente. Dano resulta no estado autoritativo mesmo quando apresentação degrada.

| C | Atores / aparências | Eventos G/K | Slots / refs de ledger máximas | G / K / P (bytes) | Montagem lógica / frames máximos | Lote no fio, teto |
| ---: | --- | --- | --- | --- | --- | ---: |
| 2 SCALE | 8 / 2 | 24 / 20 | 18 / 576 | 5721 / 1477 / 839 | 8037 / 4 | 8553 B |
| 5 | 11 / 5 | 36 / 26 | 21 / 672 | 7494 / 1891 / 1181 | 10566 / 4 | 11082 B |
| 10 | 16 / 10 | 56 / 36 | 26 / 832 | 10449 / 2581 / 1751 | 14781 / 5 | 15426 B |
| 20 | 26 / 20 | 96 / 56 | 36 / 1152 | 16359 / 3961 / 2891 | 23211 / 7 | 24114 B |
| 30 | 36 / 30 | 136 / 76 | 46 / 1472 | 22269 / 5341 / 4031 | 31641 / 10 | 32931 B |
| 50 estresse | 56 / 50 | 216 / 116 | 66 / 2112 | 34089 / 8101 / 6311 | 48501 / 14 | 50307 B |

Frames = soma de ceil(seção/3971); lote inclui129B por frame. C2 SCALE tem orçamento próprio e não altera C2 legado. Antes do patch, verificar nomes UTF-8 máximos, modified-UTF da ficha, consistência de hash/tick/região, enums e finitude numérica. Se novos campos elevarem cabeçalho ou ACK, recalcular; não aprovar aritmética como golden bytes.

Cap absoluto SCALE: montagem lógica≤64KiB, até18 fragmentos totais (G≤12/K≤3/P≤3), uma montagem por conexão e seção nos tetos declarados por C. Contrato exato de C usa a linha calculada, não concede os64KiB para qualquer campo. Rejeitar excesso, soma inconsistente, duplicata divergente, mistura de epoch/context/cut/frontier/hash ou bytes extras antes de reservar memória. Montagem incompleta não aplica nem confirma; timeout candidato500ms e frescor250ms são tempos de apresentação, nunca relógio de combate. Fragmentação amplia o lote, não o frame ou o estado legados.

| Perfil | Teto/peer a10 /15 /30Hz | Total observadores a10 /15 /30Hz |
| --- | --- | --- |
| 30 | 329310 /493965 /987930 B/s | 9,88 /14,82 /29,64 MB/s |
| 50 estresse | 503070 /754605 /1509210 B/s | 25,15 /37,73 /75,46 MB/s |

MB decimal; mais conteúdo, comandos, ACKs, controles e overhead TCP/IP. ACK48B×30/s adiciona até1440B/s por peer se layout preservado. São limites extremos, não banda mínima contratada; mesmo assim mostram por que10/15/30Hz de snapshots devem ser comparados com owner30Hz fixo. Não reduzir cadência automaticamente nem selecionar perfil final sem medição/aceite de frescor.

Reserva lifecycle: S=16+C, limiar16 para impedir novos anúncios FULL. Cada ativo anunciado já ocupa slot que converte em terminal sem alocação adicional: até16 dívidas +C ativos =S, mesmo que todos terminem no mesmo tick. Ledger32 referencia slots por identidade completa, nunca índice reutilizado; limite32S referências/observador. ACK libera somente dívida do socket/autoridade/contexto/corte/fronteira exatos, após aplicação integral e write concluído; preservar tratamento limitado de ACK antecipado e falha de write. Não liberar recibo novo por ACK antigo. Ao saturar, degrada apresentação e preserva ACKs elegíveis anteriores, corpo visível e combate; sem apagar dívida por idade. Retomada exige drenagem válida, não reset silencioso.

Orçamentos candidatos de heap alcançável por observador: lifecycle/ledger≤512KiB; cada DTO de corte decodificado≤256KiB (dois no servidor: pending/inFlight); montagem bruta≤64KiB e um corte decodificado≤256KiB no cliente. Acrescentar16KiB dos buffers Java de I/O atuais. Soma conservadora servidor+cliente **1360KiB por peer**, cerca39,84MiB para30 e66,41MiB para50, excluindo mundo/fichas, comandos, objetos de bootstrap, stacks, JVM nativa, buffers do SO, GUI e assets. É orçamento a comprovar com objetos alcançáveis, não previsão de RSS nem tamanho inferido do wire. Contar objetos compartilhados uma vez, referências por destinatário separadamente. Se fixtures violarem teto, revisar antes de implementar; não alegar que o cap de bytes serializados limita sozinho heap Java.

Reader/writer atuais dão até2(C+H) threads de peer:68 para30 e108 para50, mais accept/owner/diagnósticos. Medir stacks/limite de threads/descritores reais; não reduzir stack nem trocar para pool/NIO sem evidência. Custo de observação dirigida C(C−1):870 para30 e2450 para50, mais conteúdo. Memória por peer não elimina crescimento de captura/colisão e serialização por observador. Medir alocação/ciclo e custo agregado, mantendo limites finitos de comandos, históricos e métricas.

### Compatibilidade e otimizações condicionais

| Servidor / cliente | 6/7 legado | 8/schema1 | SCALE compatível | SCALE incompatível |
| --- | --- | --- | --- | --- |
| Padrão/default2 | Bytes/limites atuais | Só se opt-in B já permitido | Recusa antes de ator se SCALE desligada | Recusa compatível/fechamento |
| SCALE experimental, C declarado | Recusa pré-ator; não entra no encontro ampliado | Recusa pré-ator, Proof2 não é capacidade ampliada | Contrato aceito, conteúdo sincronizado, corte completo | Sem downgrade, nenhuma sessão/ator |
| Binário antigo | Fluxos antigos | Conforme suporte antigo | Erro compatível ou fechamento, sem inferir motivo por timeout | Sem retry automático |

Preservar VERSION=1 do envelope se o layout aprovado permitir, Hello/Welcome existentes onde reutilizáveis e golden18 históricos6/7, além de fixtures8/schema1. Novos tipos/discriminadores exigem inventário e aprovação; não modificar8/schema1 nem reinterpretar campos legados. Negociação SCALE nova deve definir ordem exata de oferta/aceite/Welcome/Proof e timeout antes do patch; a intenção aqui é validar capacidade antes de criar ator, em vez de fazer downgrade após Welcome. Aplicação/contract revision distingue evoluções semânticas; C não é versão. Legado pode ser oferecido por execução separada, sem compartilhar o encontro ampliado. Não prometer continuidade entre execuções ou segurança/autenticação nova.

Inicialmente snapshots completos, visão da região inteira e nenhuma dependência de AOI. Cliente recebe somente ficha/cooldowns próprios; recibos de participante que saiu continuam identificáveis para observadores com dívida. AOI só se perfil comprovar custo de atores/visibilidade: precisa halo para colisão/alvos/projéteis, entrada/saída versionadas e preservar autoridade/recibos. Snapshot diferencial só se bytes/codec forem gargalo: requer baseline confirmado por destinatário, reset/full para reconexão/perda de baseline e teto de retenção; não reutilizar ACK de terminal como ACK de baseline. Compressão/cadência menor/captura compartilhada também dependem de dados e orçamento de CPU/frescor; nenhuma otimização aceita perda de resultados. Stack só volta à decisão se gargalo persistir após correções mensuradas.

### Clientes simulados e matriz de homologação

Projetar um executável Java17 headless de teste, separado de `LocalClient` e Swing, com socket e sessão independentes por participante; usar codecs reais e intents pelo TCP, sem chamar mutadores internos do mundo. Servidor em JVM própria. Geradores em uma ou mais JVMs/processos separados, de preferência host distinto na comparação de infraestrutura; medir CPU/RSS dos geradores separadamente. Manifesto de ensaio: seed, roteiro, C, versão/hash de contrato/binário/conteúdo, JDK/GC/flags, SO/kernel, limites efetivos, cadência, offsets e perfis por cliente. Reprodutibilidade de roteiro não significa ordem TCP determinística; testes de interleaving usam barreiras próprias antes da carga.

Perfis reaproveitam N (leitura/aplicação/ACK imediato), L (2Hz), P (sem leitura após bootstrap), R (lê, sem aplicação/ACK). Confirmar recebimento/aplicação/ACK enviado/aceito/dívida drenada como métricas distintas. Movimento percorre rota legal e combate inclui alvos válidos, casts simultâneos e escalonados, cooldown/energia, morte/respawn, NPC/interação, mudança de região e alvo saindo. Não produzir comandos só para evitar timeout: contadores devem provar deslocamento validado, casts aceitos e terminais/dano autoritativos. Teste do owner observa invariantes em sonda read-only, com snapshots/IDs/gerações e checks de HP/posição/seq; oráculo da skill confere quatro impactos e terminal único, sem reimplementar motor de combate no cliente.

Por execução coletar amostras finitas e exportar após a medição: TPS efetivo, duração e lag de tick p50/p95/p99/max e sequências de atraso; captura por peer e soma/ciclo; codec separado de write/flush; CPU de processo/host, throttling, RSS, heap pré/pós-GC, pausas/taxa/alocação de GC; RTT de Ping correlacionado por monotonic clock local, jitter definido como variação absoluta entre RTTs consecutivos, bytes efetivamente escritos/lidos, cortes substituídos/incompletos; ocupação/pico/recusas de cada fila/ledger/slots, idade de comandos e progresso por peer. Não subtrair timestamps de máquinas sem sincronização validada. Perda de amostra/sonda inconsistente invalida a métrica; ausência de GC comparável torna heap inconclusivo. Limitar logs e nunca amostrar em estrutura crescente no owner.

| Marco | Carga mínima de cada rodada | Falhas/limites e condição de avanço |
| --- | --- | --- |
| 2 | Regressão6/7/8 e SCALE2 com workload ativo equivalente | Golden bytes, autoridade, comparação antes/depois; campanha B1.5/C1.1 preservada |
| 5 | Todos se movem/atacam; pelo menos um cast simultâneo por participante em janela legal | Sexta sessão recusada; sair/entrar sem ator residual; validar spawn/conteúdo |
| 10 | Todos ativos, mesma região e rodada distribuída entre regiões | Mistos N/L/P/R, flood de um peer e progresso dos outros; limite11 recusado |
| 20 | Todos ativos, NPCs/inimigos no orçamento máximo; casts sincronizados e escalonados | Pico de eventos, justiça de comandos, desconexão/reentrada em rajada; limite21 recusado |
| 30 | Mesmo roteiro com30, incluindo concentração e distribuição | Limite31 recusado; saturar writer/kernel/ledger comprovadamente, nenhum bloqueio do owner ou corrupção |
| 50 estresse | Rodada separada, nunca inferida de30; rampa30→50 com workload ativo, depois50 estáveis | Limite51 recusado; identificar primeiro gargalo e degradação controlada; voltar a30 em nova execução e repetir prova de recuperação |

Em **cada C**, executar todas N; N com um L/P/R; metade lenta e metade N; todas L; todas P; churn de10% arredondado para cima. Rodadas distintas para congestionamento de leitura, atraso só de aplicação/ACK, flood de admissão/Hello lento, comandos acima do teto, ACK antigo/duplicado/antecipado e encerramento SIGTERM com writers bloqueados. P/P sem observação de casts não prova combate: sonda do owner ou cliente observador em rodada separada é indispensável. Injecção de atraso/jitter/rede somente em laboratório autorizado, com parâmetros registrados. Não usar terceiro observador para violar C2.

Proposta de duração para SCALE: em cada célula de perfil/cadência10/15/30Hz, três execuções independentes sequenciais,10s de aquecimento +60s de coleta; mesma seed/conteúdo/ambiente e ordem alternada para referência/candidato. Em20/30, soaks críticos N/P e P/P a30Hz com60s de aquecimento +10min medidos; estender a30min em30 antes de recomendar operação sustentada. Em50,10s+60s por perfil e soak crítico de10min, interrompendo se ultrapassar limites duros. Fazer100 ciclos sequenciais de admissão/cast/saída em cada marco antes de promover (comparar dez primeiros/últimos após estabilização); shutdown completo, listener/threads/FDs/slots/contextos limpos. Custos/durações novos dependem de aprovação, não foram executados.

Gates vigentes de B1.5/C1.1 permanecem: variantes B1.3/app7, candidato/app7 e candidato/app8; 10/15/30Hz, perfis N/N,N/L,N/P,L/L,P/P,N/R, três repetições, soaks e100teardowns. Tick candidato≤referência+max(10%,0,5ms) e p99<33,33ms; lag p99≤3,33ms e nenhuma sequência de três ciclos>33,33ms; captura/peer p95≤0,5ms e p99≤1ms, soma p99 dos dois≤2ms; codec p99≤2ms/lote/peer; crescimento pós-GC≤1MiB e inclinação≤64KiB/min; teardown sem contextos/slots/descritores, threads≤5s e heap retido≤1MiB com GC comparável. Nenhum desses números é relaxado ou multiplicado por C para fechar B1.5. A sonda de codec inválida anotada na C1.1 precisa correção/conferência própria; não reutilizar seus resultados como aceite.

Para SCALE>2, propor gates adicionais separados: tick/lag absolutos iguais; captura agregada p99≤10ms/ciclo (não C×1ms); comandos, mundo e captura juntos dentro do tick; captura/peer e codec mantêm tetos individuais como alvos; filas/bytes nunca excedem contrato; zero corrupção/P0, zero starvation de peer conforme SLA a fechar, recursos do peer liberados≤5s; estabilidade pós-GC e teardown pelos mesmos critérios de crescimento. CPU≤70% da quota e RSS≤70% do limite no soak são margens candidatas para20/30; definir SLA de RTT/jitter/frescor e GC antes de aprovar campanha, com orçamento de pausas que não viole os gates de tick/agenda. Não inventar um RTT universal de WAN. Medir baseline/candidato SCALE2 e incremento entre marcos; referência B1.3 não suporta30 e não pode ser comparada como se suportasse. Em50, eventual violação de desempenho reprova capacidade sustentada50 e registra o limite; violação de memória/autoridade/isolamento interrompe a expansão e exige investigação, nunca passa como estresse bem-sucedido.

Clientes simulados comprovam protocolo/carga do roteiro. Clientes gráficos identificados comprovam renderização; jogadores humanos e máquinas físicas são outra evidência. Planejar no mesmo marco: um cliente gráfico observando os demais simulados (registrar composição), e posteriormente sessões de jogadores físicos no número alegado, sob rede privada autorizada. Registrar EDT/frame-time/FPS/GC, alvo, nomes, projeções, HUD, foco/resize, desconexão/reentrada e offline/Coop. Não rotular30 humanos homologados por29 bots+uma GUI, por30 conexões ociosas ou por JUnit loopback. Físico/Radmin, C2/C3, launcher e abertura Alpha mantêm gates próprios.

### Infraestrutura, sequência e decisões

| Linux futuro | Orçamento inicial candidato por ensaio | Comparação exigida |
| --- | --- | --- |
| 2vCPU /2GB | Heap servidor512MiB; RSS servidor≤1GiB; reservar restante para SO/nativo/operação | Mesmos roteiros até30 e estresse50 se seguro; CPU/GC/RSS/throttling/swap reais |
| 2vCPU /4GB | Primeiro repetir exatamente heap512MiB; depois1024MiB somente se pressão de heap comprovada | Isolar ganho de RAM de alteração de GC/heap; CPU permanece hipótese independente |
| 4vCPU /8GB | Primeiro mesma heap512MiB; depois até2GiB se dados justificarem | Owner continua único; mais cores não dividem tick automaticamente; separar ganho de writers/GC |

São pontos iniciais de medição, não flags de produção ou recomendação de compra. Validar limites efetivos de CPU/RAM/cgroup, JDK17/GC/conteúdo idênticos, JDK flags registradas, geradores fora da quota do servidor, reserva de SO e custos de conector **se futuramente autorizado**. WSL2/local com quotas comprovadas fornece ensaio de laboratório, não homologação de VPS Linux distinta. Registrar process RSS separado do total do ambiente; não inferir RAM limitada por `-Xmx`/CPUs percebidas. Sem disponibilidade, matriz fica NÃO TESTADA; não contratar, instalar ou expor porta para completá-la.

Sequência incremental proposta, cada etapa com revisão independente delimitada:

1. Fechar decisões abaixo e layout/fixtures/prova de reserva por C em laboratório isolado autorizado. Concluir instrumentos/gates C1.1 pelo fluxo já autorizado, independentemente deste contrato. Nenhum patch SCALE decorre só da preparação deste documento.
2. Após autorização C: injetar capacidade/default2 em componentes internos, ainda sem admitir>2; regressão de autoridade, isolamento, offline/Coop e limpeza. Sem caminhos novos que alterem DTO legado.
3. Implementar negociação/codec SCALE e harness headless, primeiro C2: fixtures de pior caso e excessos, golden18+8, ordem de admissão/timeout, ACK/write/ABA e budgets de heap reais. Só avançar com limites comprovados.
4. Habilitar experimental5, depois10,20,30, por configuração de startup e novo aceite de cada marco; executar matriz, soaks/teardown e cliente gráfico próprio. Falha bloqueia promoção, sem ampliar fila/limite para passar.
5. Rodar50 separadamente após30 estáveis; otimizações somente por perfis medidos e nova decisão quando afetarem contrato. Comparar ambientes disponíveis; retornar a30/2 com novas execuções de recuperação.
6. Homologação física e decisão de capacidade operacional depois dos gates B1.5/C1.1/C2/C3/C4 aplicáveis; manter default2 até essa decisão. Implementado, testado localmente e homologado distribuído serão estados separados.

| Decisão que exige aprovação | Recomendação preparada / risco |
| --- | --- |
| C: arquitetura/versão | Aplicação SCALE própria, schema/tipos a fechar, sem peers6/7/8 no encontro ampliado; confirmar layout de negociação e identificação wire antes do patch |
| C: capacidades e memória | Faixa2–50, meta20–30, padrão2, H até4, conteúdo6, fórmulas/bytes/slots acima; substituir proposta SCALE5 anterior; risco de custo quadrático e buffers/stacks fora do heap |
| C: justiça/congestionamento/eventos | Mailboxes8/peer e4 comandos/ciclo; política de recusa/timeout de bootstrap/write, SLA de comando, overflow/retenção de eventos e ACKs; fechar lacunas antes de implementar |
| C: spawn e apresentação | Aprovar candidatos/teto de busca e comportamento com portal/respawn lotado; renderer/consumidor SCALE sem nova regra de combate; sem alterar mapa/assets |
| C: campanha e operação | Aprovar gates SCALE, RTT/jitter/GC/frescor, durações/destinos isolados e depois escolha operacional; sucesso sintético não libera aumento do default |
| D, se necessário no futuro | Instalação/infra contratada, acesso/exposição, credenciais, commit/push/publicação/distribuição exigem pedido específico; nenhum executado aqui |

Riscos principais: mapa sem30 spawns legais; rate de eventos maior que janela; owner e captura por observador saturados; buffers TCP esconderem cliente lento; gerador competir por CPU; retenção de recibos/DTO crescer além do orçamento; UI não acompanhar30 projeções. Cada risco tem recusa segura, ensaio ou gate acima; nenhum autoriza reduzir autoridade, truncar roster/eventos ou mover gargalo para fila infinita.

Rollback documental: retirar apenas este adendo e a nota inicial, preservando histórico e alterações alheias. Rollback futuro: parar admissões SCALE, drenar/encerrar sessões de ensaio de forma controlada, confirmar liberação de sockets/threads/FDs/owner, retornar artefato/configuração dois por checksum e executar regressão/smoke2 antes de reabrir. Não trocar binários com sockets vivos, reduzir C expulsando jogadores, fazer downgrade em sessão ou migrar/apagar saves. Continuidade/progresso continuam fora deste escopo.

Academy, opcional e independente do Alpha: (1) eco TCP com framing/tamanho/prazo e dois clientes; (2) bot headless com seed, Ping/RTT e relatório finito; (3) owner single-thread com mailbox limitada, teste de flood e justiça; (4) ciclo join/leave idempotente e cem reconexões sem threads vazando; (5) sampler JDK de heap/GC/CPU com histogramas limitados. Cada exercício cabe em laboratório Java separado e conteúdo sintético; conclusão dos estudos não é gate do projeto, e nenhum laboratório foi criado nesta entrega.

### Validação desta revisão

Somente este relatório foi alterado nesta solicitação. **VERIFICADO:** `python -B -` com script de conferência local validou as seis linhas de G/K/P, fragmentos, wire, slots/referências e soma de heap, referências locais e preservação integral do texto histórico (exceto a nota inicial acrescentada); `git diff --check` passou. Revisão de texto com `copy-review`, sem achados relevantes. Revisão independente read-only por `sg_reviewer` sobre o adendo, contratos e invariantes delimitados: **sem achados P0/P1/P2**; confirmou coerência dos cálculos e preservação dos gates. Isso não substitui fixtures ou testes de concorrência.

**NÃO TESTADO:** suíte Java/TCP, carga, GUI, medição Linux e homologação física. Não houve alteração de persistência, ORG-03, assets, saves, contratos legados ou distribuição, instalação, serviço externo ou operação Git de escrita. Resultados antigos não foram somados como evidência nova. Próximo passo recomendado: decidir o contrato SCALE e seus parâmetros ainda abertos antes de autorizar implementação C.
