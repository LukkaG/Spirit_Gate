# ALPHA-SCALE-001 — avaliação da expansão para cinco participantes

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
