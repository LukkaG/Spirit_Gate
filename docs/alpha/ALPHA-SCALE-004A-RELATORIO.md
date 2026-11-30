# ALPHA-SCALE-004A: stream de eventos e proposta final do wire

29/11/2026. SERVER, CRÍTICO, AGENT-OPT-002. Branch `beco`, HEAD `a10335e0fd9b6294a13e278e0b39715176627fc8`. SCALE-003 aprovada pelo responsável; alterações locais anteriores preservadas. Base do delta em `.task-checkpoints/ALPHA-SCALE-004A/before/`, não em HEAD.

**Implementado no laboratório:** captura anterior às janelas legadas, stream schema1, páginas, cursores, retenção finita, diagnóstico de lacunas e ledger terminal independente. **Promoção bloqueada em todos os perfis:** não existe garantia de recuperação de todos os eventos obrigatórios diante de atraso ilimitado; C50 também excede ledger32. **Wire abaixo: proposta para aprovação, sem codec TCP definitivo nem transporte SCALE ativado.** Capacidade operacional continua dois; aplicações6/7/8, owner30Hz, Java17/TCP e regras de gameplay preservados. B1.5/C1.1 e autorizações independentes de C2 permanecem abertos.

## Implementação e semântica

| Arquivo, relativo a `server/src/main/java/com/projetok/` | Mudança desta etapa |
|---|---|
| `rpg/ScaleEventStream.java`, novo | Identidade UUID de autoridade/contexto/geração de stream; sequência positiva crescente por instância; até C consumidores com nonce e geração; páginas imutáveis, uma em voo por consumidor; limites24 eventos/4096B, orçamento de cabeçalho80B e registro160B; retenção `R=max(512,256C)` eventos e `160R` bytes lógicos. Diagnóstico finito por causa, sem I/O, locks ou espera por consumidores. |
| `rpg/RpgSkillEngine.java` | Fábrica SCALE com captura de cada evento visual antes de remover itens da janela16; utiliza o lifecycle existente, com C vínculos somente nessa fábrica. Construtores anteriores continuam sem stream e com limite de observação2. Não muda cast, cooldown, energia, física, dano ou loop dos quatro impactos terminais. |
| `rpg/SharedRpgEncounter.java` | Captura SCALE opt-in de HIT/DEATH/decisão de recompensa antes da janela16. Encontro com captura recusa `fork`: revisão exige novo contexto explícito; não herda silenciosamente o receptor. Demais forks permanecem anteriores. |
| `multiplayer/RpgSessionWorld.java` | Fábrica de laboratório cria stream; join vincula participação/geração ao lifecycle; leave primeiro cancela, depois libera binding, consumidor e geração; shutdown captura cancelamentos antes de liberar referências. Acesso ao stream é interno ao pacote. |
| `multiplayer/ScaleSessionLaboratory.java` | Acesso confinado ao owner ao stream do mundo. Não liga stream, mailbox ou reservas ao servidor TCP operacional. |

`subscribe(id, geração, after)` declara uma fronteira explícita de bootstrap ou continuidade, validada contra o histórico disponível. Não troca o cursor de um consumidor existente. `page` repete o mesmo lote até recibo; recibo só aceita a fronteira final realmente oferecida. Saltos/recibos futuros são INVALID; repetição cumulativa é DUPLICATE. Token de outro consumidor, stream, contexto ou geração é STALE. Não há mutação do cursor por ACK de snapshot ou terminal.

Quando a retenção remove um evento ainda não confirmado, o consumidor passa a GAP com intervalo perdido explícito e deixa de receber páginas READY. `recover` reproduz o lote retido; não avança o cursor através da lacuna. Perda de obrigatório registra MANDATORY_GAP e bloqueia promoção permanentemente. Ausência de consumidor não transforma a janela em arquivo histórico: uma assinatura posterior que peça fronteira anterior à retenção recebe GAP. Desconexão com dívida registra DISCONNECT_DEBT; novo token não comprova recuperação do anterior. Shutdown libera memória depois do diagnóstico, sem fingir ACK. Falha de captura/identidade/contador registra bloqueio sem interromper gameplay.

Terminais conservam um ledger separado: até `16+C` registros compartilhados e32 dívidas por consumidor, lote24. `terminalPage` oferece fatos independentemente do cursor; `terminalReceipt` exige execução/versão2 oferecidas. Recibo de evento nunca libera essa dívida, e ACK terminal nunca avança eventos. Duplicatas terminais são reconhecidas em janela finita dos últimos32 recibos; anteriores retornam INVALID sem mutação. Overflow registra TERMINAL_LEDGER/TERMINAL_SLOTS, sem aumentar fila ou atrasar o owner. Em C50, os18 términos além do ledger por observador são uma insuficiência explicitamente diagnosticada, **não recuperação garantida**. Não promovemos essa configuração nem declaramos as obrigações descartadas como cumpridas.

| Classe | Tratamento |
|---|---|
| Lifecycle ATIVA/NORMAL/CANCELADA, identidade/versão e motivos | Obrigatórios; terminal exige recibo próprio. Snapshot de ativos não demonstra equivalência com terminal ausente. |
| HIT, DEATH de inimigo, REWARD_REFUSED, SYNTHETIC_REWARD | Conservadoramente obrigatórios como fatos ordenados. HP/moedas atuais não recuperam a história desses fatos. |
| HP/energia/posição, inimigos/NPCs atuais, ficha/quest/cooldowns/roster | Estado recuperável pelo snapshot completo futuro. Não equivale a recuperar eventos perdidos. NPC sem ataque não produz evento no emissor atual. Ataques da IA atual atualizam HP do jogador, sem novo evento de combate próprio; morte do jogador aparece no estado e cancela execução no motor. |
| `RpgSkillEngine.Event` | Visual: origem, destino, skill e sequência de origem completos. Não decide dano. Mantido inclusive marcador thunder_5; apresentação futura deve usar lifecycle para sua semântica. |

Não agrupamos eventos. Leque conserva sete trajetórias e respectivos fatos; agrupar somente o lançamento não eliminaria impactos, gerações ou dívida terminal.

## Dimensionamento observado e limites demonstrados

Reutilizada a evidência SCALE-003: lançamento simultâneo de leque produz7C, fora da janela16. Nesta etapa, `ScaleEventIntegrationTest` captura todos em ordem em C2/5/10/20/30/50. Workload adicional aceita chuva de flechas e leque no mesmo tick, após escolha de domínio, e recusa recast pelo cooldown real. Alvos da chuva ficam25 unidades à frente de cada spawn legal. Simula90 ticks; um consumidor não confirma nada, outro drena.

| C | Leque: eventos no lançamento | Chuva+leque: pico/tick | Maior janela30 ticks | Total nos90 ticks |
|---|---:|---:|---:|---:|
| 2 | 14 | 16 | 35 | 45 |
| 5 | 35 | 40 | 71 | 96 |
| 10 | 70 | 80 | 132 | 182 |
| 20 | 140 | 160 | 250 | 350 |
| 30 | 210 | 240 | 378 | 528 |
| 50 | 350 | 400 | 621 | 871 |

São picos **observados nesses roteiros**, não máximo global nem campanha de30/50 clientes TCP. O roster ampliado e os casts são reais em memória. O conteúdo do mundo de integração tem um mob; o inventário abaixo usa quatro mobs, ainda abaixo do orçamento candidato global6.

`ScaleEventWorkloadTest` executa as40 skills individualmente,150 ticks após cast aceito, e compara a cada tick HP do lançador/aliado e views completas de inimigos com execução sem captura. Usa pré-requisito real de wind_5, aliado ferido para cura em área e morto para revive. O script adicional de600 ticks por kit limita tentativas a três skills e um ataque por tick, respeitando energia/cooldowns e usando ataque básico/Sentinela/IA/DoT reais. Não concede energia ou ignora recusas. Aetheri e Spirit compartilham kits entre seus dois domínios, sem duplicar as40 definições.

| Kit | Total por skill, slots1..5 | Maior pico individual/tick | Sobreposição: casts aceitos / pico tick / janela30 |
|---|---|---:|---|
| water | 3,5,1,17,6 | 5 | 25 /12 /21 |
| wind | 3,15,6,6,14 | 8 | 23 /9 /32 |
| thunder | 3,3,8,6,20 | 18 | 22 /7 /20 |
| fire | 3,22,33,6,37 | 8 | 18 /10 /39 |
| spirit | 17,2,3,1,1 | 5 | 18 /7 /18 |
| aetheri | 3,0,30,3,15 | 8 | 23 /9 /45 |
| light | 2,2,1,1,2 | 2 | 21 /3 /9 |
| martial | 2,8,5,3,25 | 5 | 22 /11 /46 |

Totais incluem lifecycle/combate quando emitidos. wind_5 inclui sua preparação; Sentinela isolada aceita a postura mas não emite sem ataque. A janela do teste é por amostras de ticks, não tempo de rede. Logs registram para cada definição cooldown, duração, hits, total, pico e janela. Catálogo: cooldown mínimo36 ticks, máximo900; duração até120; leque7 trajetórias, chuva5 ondas separadas por12 ticks; quatro cortes de thunder_5 no terminal32. Esses limites isolados não provam o máximo combinado: áreas multiplicam por vítimas, cura por aliados, morte por contribuintes, DoTs por lançador/tipo/geração e execuções pendentes podem sobrepor skills de slots diferentes. Cancelamento de Sentinela/checkpoint não cria lifecycle novo; seus estados atuais são observados pelo snapshot.

**Máximos demonstrados:** caps de retenção, lote24, contagem/bytes de fixtures, histórico completo dos roteiros executados e saturação do ledger50. **Máximo legal global de eventos/tick/janela: não demonstrado.** Não extrapolamos `18C`, `7C` ou os resultados de quatro mobs para todos os arranjos legais de seis atores de conteúdo, C aliados, atributos e comandos. Isso impede prometer janela mínima de recuperação ou SLA de drenagem. Não alteramos gameplay para diminuir emissão.

## Orçamento recalculado

Retirar história de eventos de G/K evita reproduzir janelas parciais como estado completo. A proposta mantém contagem de eventos zero nessas seções; eventos vão ao stream. G acrescenta geração:u64 e classe:u8 a cada ator. P contém roster/ativos; terminais vão a páginas independentes. A ficha em G continua privada ao destinatário: G não pode ser reutilizado entre consumidores sem separar a ficha primeiro.

Tamanhos estruturais da proposta: `G=3745+388C`, `K=97`, `P=2+76C`, montagem `M=3844+464C`. Fragmento payload≤3971, cabeçalho≤125, prefixo4: `F=ceil(G/3971)+ceil(K/3971)+ceil(P/3971)` e fio por corte `M+129F`. São caps de campos materializados por **fixtures de escrita em teste**, não codec aprovado, round-trip ou prova de que todos os campos máximos coexistam no conteúdo atual. Os antigos64KiB/18 fragmentos não são assumidos como aprovação.

| C | G / K / P, bytes | Montagem / fragmentos G+K+P | Corte no fio | Retenção R / bytes lógicos máximos |
|---|---|---|---:|---|
| 2 | 4521 /97 /154 | 4772 /2+1+1 | 5288 | 512 /81920 |
| 5 | 5685 /97 /382 | 6164 /2+1+1 | 6680 | 1280 /204800 |
| 10 | 7625 /97 /762 | 8484 /2+1+1 | 9000 | 2560 /409600 |
| 20 | 11505 /97 /1522 | 13124 /3+1+1 | 13769 | 5120 /819200 |
| 30 | 15385 /97 /2282 | 17764 /4+1+1 | 18538 | 7680 /1228800 |
| 50 | 23145 /97 /3802 | 27044 /6+1+1 | 28076 | 12800 /2048000 |

Cada página admite24 registros e orçamento≤3920B de body (`80+24×160`), sempre≤4096; prefixo dá≤3924B. O layout atual exige no máximo85B visual,54B combate,113B lifecycle pelos caps textuais; lifecycle real forest/thunder ocupa87B.160 é reserva conservadora, não preenchimento/padding nem bytes adicionais de schema. Página terminal independente tem orçamento de body2384B, fio2388B, por24 registros de até96B. Páginas não se fragmentam. Uma montagem G/K/P por conexão; até um corte pending e um inFlight, um lote de eventos e um de terminais em voo por consumidor. Uma página contém referências a registros compartilhados, não cópia completa da retenção por cliente.

| C | Snapshots máximos agregados10 /15 /30Hz, MB/s | Eventos, 1 página/tick por cliente, MB/s | Terminais, mesmo orçamento, MB/s |
|---|---|---:|---:|
| 2 | 0,106 /0,159 /0,317 | 0,235 | 0,143 |
| 5 | 0,334 /0,501 /1,002 | 0,589 | 0,358 |
| 10 | 0,900 /1,350 /2,700 | 1,177 | 0,716 |
| 20 | 2,754 /4,131 /8,261 | 2,354 | 1,433 |
| 30 | 5,561 /8,342 /16,684 | 3,532 | 2,149 |
| 50 | 14,038 /21,057 /42,114 | 5,886 | 3,582 |

MB decimal. Somar colunas somente para essa hipótese de serviço simultâneo; faltam bootstrap, ACKs, intenções, controles e TCP/IP. Páginas/tick é modelo de orçamento do writer futuro, não escalonador implementado. Nesse modelo, um cliente drena no máximo720 eventos/s; C50 já precisa17 páginas para o burst misto400, ao menos17 ticks de serviço, sem contar novos eventos e montagem. Não comprova frescor250ms. Cliente sem recibo drena zero; cliente que confirma q páginas/s drena até24q, e backlog cresce se produção ultrapassa isso. Não há timeout que transforme dívida em ACK.

Para um consumidor sem ACK, a retenção acaba depois de R novos eventos, ou antes se atingir bytes; o tempo depende da taxa real. A720 eventos/s ilustrativos, R dura0,711 /1,778 /3,556 /7,111 /10,667 /17,778s nos seis perfis. **Isso não é janela garantida:**720 é hipótese de taxa, não teto legal demonstrado. O teste de saturação emite4R eventos visuais com C consumidores parados, mantém exatamente R registros e os caps de bytes; testes separados esgotam retenção com obrigatórios, por bytes e contagem, e exigem GAP/bloqueio.

| C | Alocações medidas ao emitir4R eventos, bytes | Retidos visuais / bytes lógicos observados | Modelo contábil parcial, MiB |
|---|---:|---|---:|
| 2 | 362912 | 512 /32256 | 0,557 |
| 5 | 913368 | 1280 /80640 | 1,406 |
| 10 | 1815480 | 2560 /161280 | 2,857 |
| 20 | 3639672 | 5120 /322560 | 5,891 |
| 30 | 4803368 | 7680 /483840 | 9,102 |
| 50 | 7544432 | 12800 /806400 | 16,056 |

Alocações: `com.sun.management.ThreadMXBean`, thread do teste, Temurin17.0.20.1, uma amostra sem aquecimento comparável/controle de GC. Inclui emissões, wrappers e temporários da captura, não equivale a heap retido ou overhead isolado do motor. Varia com JIT/rodada. Modelo parcial: `1024R + C×(16KiB+4096) + 2CM`, para reservar contabilmente registros, cursores/ledgers/lotes e dois cortes brutos.1024B/registro e16KiB/consumidor são hipóteses conservadoras a verificar, não medição de objetos alcançáveis. Exclui DTO decodificado, mundo, stacks, JVM, buffers nativos/SO, conteúdo e GUI. Heap/RSS/GC/TPS e custo de captura no owner não estão homologados. `budget.json` preserva fórmulas; não tratar wire bytes como tamanho de objeto Java.

## Wire SCALE: candidato para aprovação, sem implementação TCP

Aplicação candidata **9**, schema **1**, revisão **1**; não reservados em `Protocol`. Inteiros big-endian, f32 IEEE754 finito; `u*` sem sinal, i32/i64 apenas onde indicado. Todos os contadores sem sinal têm faixa implementável positiva até Long.MAX_VALUE; overflow exige novo contexto explícito, nunca wrap. Prefixo u32 é comprimento do body, de6 a4096. Cabeçalho comum `H`: envelope:u8=1, opcode:u8, schema:u16=1, revisão:u16=1 (6B). Strings `S(n)` usam u8 de bytes e UTF-8 estrito≤n; chaves são ASCII imprimível; sem padding/cauda. UUID=dois u64; hash=32 bytes SHA-256. Flags não reconhecidas invalidam o frame.

| Opcode candidato | Mensagem |
|---|---|
| 32 /33 /34 | CONTRACT_OFFER /CONTRACT_ACCEPT /REFUSAL |
| 35 /36 /37 /38 | SNAPSHOT_PART /EVENT_PAGE /EVENT_RECEIPT /SNAPSHOT_ACK |
| 39 /40 /41 /42 | TERMINAL_PAGE /TERMINAL_ACK /RECOVER /RECOVERY_STATUS |
| 43 /44 /45 /46 | RESUME /INTENT /GAMEPLAY_REQUEST /SKILL_REQUEST |
| 47 /48 /49 | HELLO /WELCOME /CLOSE |
| 50 /51 /52 /53 /54 /55 /56 | CONTENT /PING /PONG /WORLD_REQUEST /APPEARANCE_REQUEST /ATTRIBUTES /ENERGY |

`I`=autoridade:UUID, contexto:u64, geraçãoStream:u64 (32B). `D`=destinatário:u32, geraçãoParticipação:u64 (12B). IDs positivos efêmeros, ator e participante relacionados pelo roster, nunca autenticam save/conta. Cada conexão aceita somente o D admitido. Instância nova usa autoridade nova; mudança de região/hash/revisão requer contexto crescente e outro stream/geração, sem herdar dívida silenciosamente.

Oferta fixa189B, abaixo do teto256B, em ordem:

| Offset / bytes | Campos |
|---|---|
| 0 /6 | H |
| 6 /32 | I |
| 38 /32 | digest do contrato |
| 70 /32 | hash do conteúdo |
| 102 /10 | C:u8, Hneg:u8, atores:u16, aparências:u8, ownerHz:u8, snapshotHz:u8, mailbox:u8, dispatch:u8, ACKs/ciclo:u8 |
| 112 /24 | seis u32 em ms: negociação2000, bootstrap10000, montagem500, frescor250, write5000, alvoComando100 |
| 136 /8 | body:u16=4096, payloadFragmento:u16=3971, montagemMáxima:u32=M(C) |
| 144 /12 | G/K/P máximos: três u32, valores da tabela |
| 156 /4 | máximos fragmentos G/K/P/total, quatro u8, valores da tabela |
| 160 /6 | eventos/página:u16=24, bytesBodyPágina:u16=4096, bytesRegistro:u16=160 |
| 166 /8 | retençãoEventos:u32=R, retençãoBytes:u32=160R |
| 174 /5 | consumidores:u8=C, slots:u16=16+C, ledger:u8=32, terminais/página:u8=24 |
| 179 /4 | pending/inFlight/controls/ACKinbox: quatro u8=1/1/4/4 |
| 183 /4 | passoSpawn:u16=40, candidatosSpawn:u16=256 |
| 187 /2 | máscaraCadências:u8 (bit0=10Hz,bit1=15Hz,bit2=30Hz), flags:u8=0 |

Hneg=min(C,4), atores=C+6, aparências=C, owner30Hz, mailbox8, dispatch4, ACKs/ciclo4. SnapshotHz deve estar na máscara, sem seleção adaptativa implícita. Digest=SHA256 dos bytes2..37 concatenados com70..188, excluindo o próprio digest e envelope/opcode. Aceite: `H,I,digest32`=70B, comparação exata. Recusa: `H,motivo:u8,digest32`=39B, digest zero antes da oferta. Motivos1..8: INCOMPATIBLE,FULL,BUSY,INVALID_CHARACTER,CONTENT_BUDGET,NO_SPAWN,RECOVERY_REQUIRED,IRRECOVERABLE.

HELLO: `H,application:u8=9,nome:S(240),raça:S(31),cabelo:S(31),roupa:S(31)`; máximo344B, nome também respeita validação de personagem vigente. WELCOME: `H,I,D,digest32,baselineEventos:u64`=90B. INTENT: `H,I,D,seq:u64,ação:u8,dx:f32,dy:f32`=67B; GAMEPLAY_REQUEST: `H,I,D,seq:u64,op:u8,arg:S(31)`≤91B; SKILL_REQUEST: `H,I,D,seq:u64,slot:u8,target:u32,targetGeneration:u64,x:f32,y:f32`=79B. Sequências de pedidos têm teto1.000.000.000.000 e coordenadas conservam validações do motor. CLOSE: `H,I,D,motivo:u8`=51B, motivos da recusa. Esses layouts são novos candidatos, não leitura permissiva de frames legados. Incluir I/D em cada pedido permite recusar comandos de contexto antigo antes da mailbox.

Mapeamentos canônicos desta revisão: ação0=MOVE,1=ATTACK,2=LIGHTNING_STEP,3=CRYOSTASIS. Operação0=EQUIP,1=UNEQUIP,2=USE,3=COLLECT,4=CHOOSE_DOMAIN,5=SELECT_TARGET,6=BASIC_ATTACK,7=SHUNPO_OFFENSIVE,8=QUERY_ATTRIBUTES,9=ALLOCATE_ATTRIBUTE,10=QUERY_ENERGY. Argumentos seguem `[a-z][a-z0-9_]{0,30}` e as verificações autoritativas atuais. WORLD_REQUEST: `H,I,D,seq:u64,açãoMundo:u8,target:S(31)`≤91B; ação0=RESPAWN,1=INTERACT,2=ACCEPT_QUEST,3=COMPLETE_QUEST,4=TRAVEL. APPEARANCE_REQUEST: `H,I,D,seq:u64,cabelo:S(31),roupa:S(31)`≤122B, validado no catálogo já existente. Nenhum pedido cliente fornece dano/XP/posição final.

ATTRIBUTES: `H,I,D,hash32,força/inteligência/agilidade/nível/pontos:i32`=102B. ENERGY: `H,I,D,hash32,tick:u64,seq:u64,treinado/atual/máximo/regeneraçãoPermille:i32`=118B. São respostas privadas de consultas, com os mesmos valores/limites do motor; não ampliam a ficha de outros jogadores. PING/PONG: `H,nonce:u64`=14B, nonce positivo e uma consulta em voo; não alteram prazo de bootstrap/montagem nem confirmam eventos.

CONTENT: `H,I,D,kind:u8,transação:u64,hash32,index:u32,length:u16,data[length]`, máximo2897B com data≤2800. Kind0=BEGIN,1=CHUNK,2=END,3=READY,4=ACTIVATE,5=ACTIVE,6=ABORT,8=REJECT;7 é recusado neste schema (RESUME é opcode43). BEGIN declara tamanho total em index, até4MiB, data vazia; CHUNK declara offset, sem sobreposição divergente, exigindo offset+length≤total; END e READY carregam tamanho total, sem data; demais fases index0/data vazia. Transação/hash devem coincidir com conteúdo oferecido; validar total e orçamento antes de alocar. Transferência pós-Welcome, uma transação em voo, hash do conteúdo integral antes de READY; ACTIVATE/ACTIVE precedem bootstrap do corte. Não aumenta número de atores/conteúdo. Overflow/REJECT/ABORT devolve tentativa e fecha bootstrap; não grava saves nem ativa revisão automaticamente. Reutiliza a semântica de conteúdo atual em envelope próprio proposto, sem ligar RevisionCoordinator ao laboratório.

Snapshot: cabeçalho máximo125B, seguido de≤3971B: `H,I,cut:u64,tick:u64,fronteiraEventos:u64,hash32,região:S(7),flags:u8,motivo:u8,seção:u8,índice:u8,contagem:u8,totalSeção:u32,comprimento:u16,D`. Regiões forest/village. Seções0=G,1=K,2=P; flags FULL1/DEGRADED2 mutuamente exclusivos, FROZEN4, ACK_INELIGIBLE8, RESET_BASELINE16; motivo0=NONE/1=PRESSURE/2=LEDGER/3=CAPTURE. FULL exige NONE. P ativos vazio em DEGRADED. G/K/P do mesmo corte são aplicados atomicamente; o ACK só segue aplicação completa, sem confirmar eventos.

Layout das seções, contagens u8, ordem canônica por ID/chave:

- **G:** atores≤C+6; cada ator `id:u32,geração:u64,classe:u8,nome:S(240),x/y:f32,hp/maxHp:i32,energia:f32,moedas:i32,boss:bool,faceX/faceY:f32,flags:u8`. Classe0=player,1=enemy,2=NPC; boss deve concordar com classe. Aparências≤C: `id:u32,raça/cabelo/roupa:S(31)`. ContagemEventos=0. Quests≤8: `id:S(31),estado:S(11),progresso/requerido:i32`. Ficha privada: inventário≤20, par item:modifiedUTF ASCII≤34 e quantidade:u8; equipamento≤4, par slot:modifiedUTF ASCII≤9/item:modifiedUTF ASCII≤31; progresso `xp:i64,nível:i32,próximoXp:i64,ataque:i32,defesa:i32,domínio:modifiedUTF ASCII≤31`; habilidades quatro i32 (ataque,shunpo,poção,alcance); aviso modifiedUTF≤600 bytes. ModifiedUTF usa comprimento u16, exatamente como a ficha existente; validação de caracteres/valores continua obrigatória.
- **K:** hash modifiedUTF ASCII exatamente64B, tick:u64, contagemEventos:u8=0, cinco cooldowns:i32, segundosSentinela:u8, checkpoint:bool.97B. Hash/tick devem coincidir com cabeçalho; bool só0/1.
- **P:** roster≤C: `ator:u32,participante:u32,geração:u64`, IDs correspondentes e presentes em G. Ativos≤C: `participante:u32,geração:u64,execução:u64,centroX/Y:f32,início/prazo/amostra/fronteira:u64`.60B por ativo; prazo=início+32 e amostra em[início,prazo), corpo físico sólido/fixo do mesmo ator. Não contém terminais ou lista parcial interpretada como quitação.

EVENT_PAGE tem cabeçalho fixo80B: `H,I,D,after:u64,through:u64,count:u16,payloadBytes:u32,head:u64`. Payload contém count registros contíguos. Prefixo comum do registro29B: `seq:u64,tick:u64,participante:u32,geração:u64,kind:u8`. Kind0=visual: `seqOrigem:u64,skill:S(31),fromX/fromY/x/y:f32` (54+len). Kind1=combate: `seqOrigem:u64,tipo:u8,inimigo:u32,geraçãoInimigo:u64,quantidade:i32` (54B); tipos1=HIT,2=DEATH,3=REWARD_REFUSED,4=SYNTHETIC_REWARD. Kind2=lifecycle: `execução:u64,fase:u8,motivo:u8,versãoLocal:u8,região:S(7),domínio:S(32),centroX/Y:f32,início/prazo/amostra:u64` (74+lenRegião+lenDomínio). Fases0=ATIVA,1=NORMAL,2=CANCELADA; motivos0=NONE,1=REMOVAL,2=CLEAR,3=INCOMPATIBLE,4=TOKEN_INVALID. Versão1 ativa/2 terminal; autoridade vem de I, participação/geração do registro. Evento visual não é aplicado como dano pelo consumidor.

TERMINAL_PAGE usa o mesmo cabeçalho80B, after/through=0 e head informativo; registro `participante:u32,geração:u64,execução:u64,amostra:u64,fase:u8,motivo:u8,versão:u8,região:S(7),domínio:S(32),centroX/Y:f32,início/prazo:u64`, orçamento≤96B/registro. Não move cursor. EVENT_RECEIPT: `H,I,D,through:u64`=58B. TERMINAL_ACK: `H,I,D,participanteExecução:u32,geraçãoExecução:u64,execução:u64,versão:u8`=71B. SNAPSHOT_ACK: `H,I,D,cut:u64,fronteiraEventos:u64`=66B. Nenhum ACK substitui o outro; confirmação de página não prova renderização física.

RECOVER: `H,I,D,after:u64`=58B. RECOVERY_STATUS: `H,I,D,status:u8,firstAvailable/head/lostFrom/lostThrough:u64,failureMask:u32`=87B; status0=REPLAY,1=GAP,2=STALE,3=CLOSED,4=IRRECOVERABLE. Máscara bits0..5 corresponde a CAPTURE,IDENTITY,TERMINAL_SLOTS,TERMINAL_LEDGER,MANDATORY_GAP,DISCONNECT_DEBT. GAP não autoriza passar para firstAvailable. RESUME: `H,I,D,cut:u64,fronteiraSnapshot:u64,reciboEventos:u64,digest32`=106B.

Fluxo: reservar H → HELLO → OFFER → ACCEPT exato → reservar C/validar conteúdo e spawn no owner → WELCOME → bootstrap completo G/K/P + replay desde baseline + terminais elegíveis → ACKs independentes → RESUME. Negociação2s absoluta; bootstrap10s desde Welcome até Resume; falhas desfazem recursos da tentativa. RESUME exige corte/contexto/hash/gerações e fronteiras corretos, replay aplicado até a fronteira requerida e dívida terminal elegível satisfeita. Não usa snapshot para pular história. Mudança de contexto sela o anterior; obrigações antigas exigem encerramento explícito ou recuperação comprovada. A implementação interna não oferece continuidade TCP pós-desconexão nem migração de contexto: isso permanece bloqueado até decidir o contrato de recuperação. Não transportar SCALE como aplicação8 nem fazer downgrade automático.

Validação futura **antes de alocação**: prefixo6..4096; aplicação/opcode/schema/revisão; I/D/hash/digest e domínio negociado; contagens≤caps; totais calculados com aritmética checada; `count=ceil(total/3971)` por seção e comprimento exato; soma≤M(C); uma montagem com prazo absoluto500ms não renovado por duplicata. Só então reservar buffers da seção. Página valida count≤24, payload≤body restante e soma exata dos registros; comprimentos textuais antes de arrays/strings. Duplicata de fragmento idêntica é idempotente; divergente/mistura de cut/contexto/hash invalida lote. Evento≤cursor é duplicata somente se coincide com fato já conhecido; divergência é falha; `seq>cursor+1` solicita RECOVER sem aplicar sufixo. Rejeitar trailing bytes, NaN/Inf, enums/flags desconhecidos, gerações nulas, quantidades incoerentes e ACK não oferecido. Writer opera fora do owner com orçamento finito/watchdog5s proposto; não foi implementado ou testado nesta etapa.

`ScaleWireProposalFixtureTest` materializa os campos G/K/P máximos dos seis perfis, header de página80B e lifecycle forest/thunder87B. Nomes UTF-8 de240B e aviso modifiedUTF600B exercitam bytes multibyte. É fixture de escrita do layout proposto, não decoder adversarial nem prova de recuperação. Falta fixture executável de todos os novos controles/negociação, consumidor SCALE e round-trip, que pertencem ao codec após aprovação. Os números acima não autorizam esse próximo patch.

## Validação, revisão e bloqueios

**PASSOU:** dirigida final `final-directed-2`,115 testes, zero falhas/erros/skips, incluindo71 desta etapa e44 da linha SCALE anterior. **PASSOU:** regressão `regression-2`,423 testes, também sem falhas/erros/skips, incluindo os71 novos. Não somar rodadas sobrepostas. Depois dessas rodadas, somente um comentário e o texto da enumeração da fixture de quest mudaram; a substituição IN_PROGRESS→UNAVAILABLE mantém os11 bytes, usando estado existente. **PASSOU:** conferência final `final-fixture`, dois testes de layout, zero falhas/erros/skips, recompilando todos os fontes/testes do estado final.

Comandos na raiz, após criar `.task-checkpoints/ALPHA-SCALE-004A/tmp` e direcionar TEMP/TMP/`JAVA_TOOL_OPTIONS=-Djava.io.tmpdir=...` para esse diretório. Wrapper inspecionado; cópias, homes, logs e resultados isolados, offline, Java headless:

```powershell
python -B tools/server_quality/run_quality.py --mode test --offline --tests ScaleEventStreamTest,ScaleEventIntegrationTest,ScaleEventWorkloadTest,ScaleWireProposalFixtureTest,ScaleReservationsLabTest,ScaleMailboxLabTest,ScaleWorldLabTest,ScaleLeasePublicationTest,ScaleEncounterLabTest,ScaleSessionLifecycleLabTest,ScaleCapacityTest,ScaleAdmissionTcpTest,ScaleCandidateFixturesTest --output .task-checkpoints/ALPHA-SCALE-004A/final-directed-2

python -B tools/server_quality/run_quality.py --mode test --offline --tests ScaleEventStreamTest,ScaleEventIntegrationTest,ScaleEventWorkloadTest,ScaleWireProposalFixtureTest,ServerHandshakeDeadlineTest,ProtocolPropertiesTest,NettyFrameCompatibilityTest,ProtocolFuzzTest,ProtocolTest,ProtocolBoundaryTest,SkillProtocolTest,LocalServerTest,NetworkRobustnessTest,FinalNetworkIsolationTest,Task225ProjectileTcpTest,RpgReconnectIsolationTest,PresentationProtocolTest,PresentationChannelTest,PresentationTransportTest,PresentationConsumerTest,Alpha002LightningTest,Alpha002LightningSessionTest,Alpha002B1ExecutionStateTest,PlayerBlockSessionTest,SharedRpgCombatTest,Task187BackpressureTest,RpgSessionServerTest,RpgAuthoritativeMovementTest,SessionCharacterSelectionTest,Task201CharacterSessionTest --output .task-checkpoints/ALPHA-SCALE-004A/regression-2

git diff --check -- server
```

Conferência final: o mesmo wrapper com `--mode test --offline --tests ScaleWireProposalFixtureTest --output .task-checkpoints/ALPHA-SCALE-004A/final-fixture`. Manifesto/hash dos nove fontes/testes e patch contra as cópias anteriores em `manifest.json`/`delta.patch` no checkpoint, além de `budget.json`, summaries e XMLs. Esses arquivos locais permitem conferir o delta sem confundi-lo com SCALE-003.

Asserções: páginas/ordenação, replay/duplicatas/saltos, duas retenções (bytes/contagem), consumidor sem ACK, independência de cursores, ACKs independentes, contexto/geração/autoridade obsoletos, desconexão/reentrada/shutdown,100 ciclos de ledger e owner em thread errada sem sleeps. Propriedades geradas:40 sementes×1000 operações comparadas com histórico de referência; verifica conteúdos e limites, não apenas ausência de exceção. Integração lifecycle exercita C consumidores em cada perfil, termina C execuções, exige C ATIVAs/C NORMALs, corpo fixo, ACKs de todos e ausência de bloqueio até30. C50 exige18C diagnósticos de dívida terminal excedida. Comparação de dano com captura desligada cobre40 skills com um conjurador e quatro mobs, não benchmark ou prova de todas as interações C50.

Falhas intermediárias preservadas: `workloads/` teve três fixtures marciais fora de alcance; corrigida escolha do inimigo mais próximo. `final-directed/` e `regression/` tiveram duas falhas de fixture/layout: gravação pelo pipe substituiu caracteres multibyte por `?`, corrigida com escape Unicode no fonte Java; contagem lifecycle superestimada em8B, corrigida para74+textos. Nenhuma asserção foi removida, nenhum dano/cooldown foi ajustado. Não apresentamos essas rodadas como sucesso; não houve falha operacional confirmada nesses casos.

PMD7.29, regras existentes, somente quatro fontes anteriores + stream novo:77 alertas antes/95 depois, exit4, zero erros de análise/configuração em ambos. Os18 do stream incluem regras de ConcurrentHashMap/threads incompatíveis com confinamento deliberado ao owner, nomes compartilhados por campo/método, nulificação de inFlight e padrões de condicionais. Não houve substituição por estruturas concorrentes para satisfazer lint; não declaramos lint limpo. Arquivos, logs e XMLs em `lint/`. Compilação Java17 de todos os fontes/testes pelo wrapper. Inspeções `lint`, `logic-review`, `copy-review` e `docs-sync` aplicadas ao delta, sem reescrever relatórios históricos.

Revisão independente delimitada `sg_reviewer`, read-only, contra `before/`: apontou duplicata de ACK terminal e lacuna de fanout. Corrigidos com janela finita de recibos e C consumidores. Conferência final de código, contrato/tamanhos e evidências115/423: **sem achados P0/P1/P2 pendentes**. O revisor não executou testes. Controles auxiliares de conteúdo/consultas e mapeamentos explícitos foram detalhados depois, no relatório; são somente proposta, sem implementação ou alegação de revisão executável desses codecs.

**Não testado/homologado:** TCP SCALE, parser/negociação novos, writer/watchdog, GUI/EDT/FPS, dois PCs/Radmin, RSS/GC/soak/carga distribuída, mapas reais máximos e equivalência semântica de snapshot para eventos. Sem imagens/exportadores, persistência193–196, ORG-03/D33, assets, saves, instalação, publicação, commit/push/reset/clean. Monitor apenas consultado; status sem pendências/falhas gravadas, sem iniciar/configurar processo.

**Decisão necessária antes de promoção/codec:** fechar o contrato de falha de entrega. Com owner não bloqueante, geração contínua, memória finita e consumidor sem progresso por tempo ilimitado, é impossível preservar e recuperar todo o histórico para esse consumidor. Aumentar R apenas adia o problema; ledger32 também não cobre50 terminais simultâneos. Recomenda-se decidir explicitamente uma janela/limite de atraso e tratamento IRRECOVERABLE por consumidor, deixando claro que isso não comprova cumprimento de eventos antigos; alternativamente, autorizar projeto separado de arquivo/outbox durável com quotas e política de exaustão. Qualquer abandono de obrigação antiga ou persistência exige autorização específica. Esta etapa não escolhe essa semântica nem amplia ledger por consequência. Fechar também máximo legal combinado e evidência de heap/owner antes de prometer o perfil30.

## Rollback

Interromper ensaio em memória e aguardar limpeza. Reverter somente os hunks desta etapa em RpgSkillEngine/SharedRpgEncounter/RpgSessionWorld/ScaleSessionLaboratory comparando as cópias `before/`; retirar ScaleEventStream e os quatro testes novos (ScaleEventStreamTest,ScaleEventIntegrationTest,ScaleEventWorkloadTest,ScaleWireProposalFixtureTest) e este relatório se não houver dependentes. Preservar evidências, SCALE-002/003 e governança local; nunca restaurar esses arquivos integralmente de HEAD. Reexecutar regressão operacional2 antes de outro ensaio. Não houve binário/serviço/transporte publicado a reverter.
