# ALPHA-SCALE-004A.1 — Recuperação limitada e isolamento

29/11/2026. SERVER, CRÍTICO, AGENT-OPT-002. Branch `beco`, HEAD `a10335e0fd9b6294a13e278e0b39715176627fc8`. Autorização específica do responsável nesta tarefa: recuperação finita, encerramento individual e obrigações perdidas classificadas como não cumpridas. Resultados experimentais anteriores aprovados, sem homologação de capacidade ampliada.

**Implementado somente em laboratório.** Capacidade operacional dois, Java17, TCP, owner30Hz, gameplay e aplicações6/7/8 preservados. B1.5/C1.1 continuam gates; C1.1 e C2 independentes. Sem codec TCP9, transporte ampliado, persistência ou arquivo durável. Este relatório substitui as propostas de recuperação, ledger e os campos wire expressamente corrigidos abaixo da SCALE-004A; o relatório histórico permanece intacto.

## Decisões e comportamento

- Retenção compartilhada `R=max(512,256C)` registros, até `160R` bytes lógicos, sem mínimo de segundos garantido. Páginas24 registros/body4096B; cabeçalho80B; registro≤160B.
- Episódio de atraso começa na primeira obrigação de evento/terminal pendente. Prazo absoluto monotônico5s; relógio injetado no laboratório. Termina somente com cursor no head e dívida terminal zerada. ACK parcial pode avançar legitimamente o cursor, mas não muda o início; duplicata, replay e ACK terminal não quitam o outro canal. Nova dívida após quitação completa inicia outro episódio legítimo.
- Histórico eliminado antes do recibo causa `IRRECOVERABLE` imediatamente, mesmo antes de5s. Prazo vencido também encerra: não transforma histórico ainda presente em entrega confirmada. Recebimento verificado no limite exato5s já é tardio. Owner verifica antes de despachar comandos e depois do tick; API de páginas/recibos também verifica. Não há thread/timer adicional nem espera pelo consumidor.
- A perda registra token completo (autoridade/contexto/geração do stream, participante/geração e nonce), causa, ACK efetivo, head, intervalo de histórico perdido e obrigações terminais/execuções anunciadas. Todos os eventos em `(ACK,head]` ficam **não confirmados/não cumpridos**, inclusive os ainda retidos. `mandatoryLost` sinaliza obrigatórios no trecho eliminado; em assinatura pedindo passado já eliminado é limite inferior1, não contagem histórica exata. Não existe histórico durável para reconstruí-la.
- Recursos de entrega são liberados uma vez; o owner usa o teardown existente para ator, mailbox, bindings e reserva. Cancelamentos podem provocar outra perda de histórico: o isolamento repete até estabilizar antes do dispatch, com até C rodadas que removem sessões e uma verificação final. Cada ação também estabiliza perdas surgidas durante comandos anteriores e confere o token antes de chamar o mundo. Comando enfileirado do consumidor vencido não chega ao mundo. `Dispatch.applied` continua contando closures visitadas, inclusive recusadas pela guarda; não mede casts/ações aceitos pelo mundo. Token antigo fica STALE após remoção; nova entrada exige novo ID crescente e geração do mundo, nova identidade de personagem sintético e nonce. Bootstrap novo usa baseline explícita; não constitui continuidade da sessão perdida.
- Diagnóstico conserva os últimos C registros imutáveis de perda e contador total saturante. Cada registro contém até L terminais e C ativos, sem payloads de eventos. Rotação do diagnóstico volátil é deliberada; não equivale a confirmação e não promete auditoria durável. Shutdown preserva esse diagnóstico e libera os buffers/ledgers vivos.
- CAPTURE, IDENTITY e falta sistêmica de reserva continuam bloqueando promoção permanentemente. Atraso individual, desconexão e dívida encerrada não acionam esses bloqueios. Não houve redução de dano, duração, efeitos ou catálogo.

## Ledger e admissão

Adotado candidato `L(C)=max(32,16+C)` para slots compartilhados de **ativos reservados + términos retidos**, dívidas por consumidor e janela de recibos terminais duplicados. A ampliação32→66 em C50 resolve a causa demonstrada na004A:50 términos simultâneos não cabiam em32, independentemente da rede. Não é aumento arbitrário para acomodar histórico ilimitado.

ATIVA reserva antes do anúncio; terminal troca a reserva por fato, preservando espaço para o término. Ao esgotar slots para novo anúncio, consumidores que retêm dívida terminal são encerrados como `TERMINAL_BUDGET`, liberando somente suas referências; consumidores sem essa dívida continuam. Um consumidor pode perder antes de5s por este orçamento. Isso é política de admissão da observação experimental, sem negar o cast físico. Se só reservas ativas esgotassem L, a falha seria sistêmica e bloquearia promoção: não seria atribuída a consumidor lento. O motor atual admite até C execuções observadas simultâneas, portanto C≤L.

Recibos atrasados nunca confirmam outra execução, nonce ou geração. Após perda retornam GAP no cursor ainda presente, STALE após teardown. Duplicatas aceitas só na janela finita L; anteriores retornam INVALID. Não existe ACK sintético na limpeza. Desconectar após confirmar ATIVA registra a obrigação futura como não cumprida, mesmo com cursor no head e nenhum terminal emitido. Testes exercitam C30/C50 simultâneos, acumulam até L, anunciam outra execução, isolam o consumidor que reteve os términos, cancelam e concluem novas execuções e drenam os demais.

## Teto conservador de emissão legal

O teto abaixo é matemático e deliberadamente frouxo, **não um burst atingível nem taxa sustentável**. Escopo: C participantes, seis atores de conteúdo no total (todos tratados como vítimas para majorar),40 definições atuais, sem revisão de conteúdo/mudança de contexto concorrente. NPCs sem ataque próprio não acrescentam fatos no capturador atual. Ataques da IA alteram estado; não têm novo fato neste stream. Recompensas e cancelamentos são contados. Fora desse domínio, recalcular; conteúdo com mais de seis atores não é admitido pelo contrato candidato.

Inspeção de `RpgSkillEngine`, `RpgSkillCatalog`, `RpgWorld`, `SharedRpgEncounter` e `RpgSessionWorld`:

1. Mailbox despacha até4C comandos/ciclo; o mundo, chamado diretamente nos testes, admite até8C antes da quota. Contamos todos como ações produtoras, ignorando energia, cooldown mínimo36, controle e recusas, portanto majorando inclusive atributos extremos e múltiplos slots. Ofertas aceitas na fila ainda não são casts aceitos.
2. Projéteis/linhas têm alcance≤320 e passo18; contato/parede encerra o trajeto. WindCuts termina os três lançamentos; Chain tem quatro impactos; rain tem cinco ondas; zonas duram≤120 e fissura adiciona até90 após o trajeto. Uma janela inclusiva de257 ticks cobre conservadoramente todos os grupos emitentes por cast/básico, exceto DoT e Dash aguardando reaparição. Dash bloqueia novas ações enquanto pendente: no máximo C adicionais; a espera de reaparição só pode emitir uma conclusão, não pulsos infinitos.
3. Por grupo de origem e tick, majorante `W=max(C,16)+64+2`: até max(C,16) visuais (cura por aliados; leque tem sete saídas e até sete conclusões, WindCuts/rain/chain abaixo disso);64 chamadas de HIT majoram seis vítimas por até sete trajetórias/pulsos, quatro cortes de thunder_5 e repulsão. As duas transições cobrem lifecycle/cancelamento. Somar todos os grupos simultaneamente conta sobreposição entre as40 definições sem assumir kit/cooldowns mutuamente exclusivos.
4. DoT tem chave lançador/tipo/vítima/geração; somente BLEED/BURN, dois tipos e seis vítimas. Renova prazo, não empilha a mesma chave. Até12C pulsos efetivos por tick; entradas de geração antiga são descartadas sem HIT. Morte/respawn pode ocorrer nos lados de comando e pós-encontro do ciclo: majoramos12 mortes e12C decisões de recompensa. Uma morte por geração; não multiplicar recompensa por HIT.

Logo, para B comandos por participante/ciclo:

`E_B(C) = ((257B+1)C) × (max(C,16)+66) + 24C + 12` eventos/tick.

O termo final soma DoTs e morte/recompensa. Para uma janela T ticks, `T×E_B` também é teto, superestimado. `ScaleEmissionBudgetTest` guarda os40 parâmetros do catálogo usados na prova; não confundir a guarda dos parâmetros com enumeração exaustiva de todas as execuções. A prova depende também dos caminhos temporais inspecionados acima.

| C | E4/tick laboratório | E8/tick mundo direto | Páginas24 para E4 | Pico misto observado/tick |
|---|---:|---:|---:|---:|
|2|168816|337408|7034|16|
|5|422022|843502|17585|40|
|10|844032|1686992|35168|80|
|20|1770372|3538532|73766|160|
|30|2964252|5924892|123511|240|
|50|5969412|11931812|248726|400|

Picos mistos são o roteiro real chuva+leque de90 ticks, reexecutado nesta tarefa; os kits sobrepostos e as40 habilidades continuam comparados com captura desligada. Não são máximos globais. O teto frouxo basta para demonstrar que **não se pode prometer5s de histórico ou drenagem de todo cenário legal com R**; não autoriza filas de milhões. Capacidade sustentável de cada perfil segue não homologada.

## Orçamento candidato final

G/K/P não mudam: `G=3745+388C`, K97, `P=2+76C`, `M=3844+464C`. Payload de fragmento≤3971; header≤125, prefixo4; fragmentos `F=ceil(G/3971)+2`; bytes/corte=`M+129F`. Um pending e um inFlight por consumidor, uma montagem, uma página de eventos e uma terminal. Um serviço hipotético por tick drena até720 eventos/s e720 terminais/s por cliente **somente com recibos**; páginas vazias, duplicadas ou sem recibo não são progresso.

O burst misto observado requer1/2/4/7/10/17 páginas nos seis perfis: pelo menos o mesmo número de ticks com um serviço/tick, antes de novos eventos e latência de ACK. C30/C50 já ultrapassam o alvo de frescor250ms nesse modelo. C30/C50 terminais simultâneos requerem2/3 páginas por consumidor. Para backlog B, produção λ e drenagem efetiva μ, o limite ideal de alcance é `B/(μ−λ)` se μ>λ; com μ≤λ não há convergência contínua. A implementação usa progresso real até o head, caps de retenção/ledger e prazo absoluto, sem inferir recuperação de um ACK duplicado ou prometer μ. A rede precisa medir o serviço real na004B.

| C | L | R / bytes lógicos | Corte fio / F | Modelo parcial MiB |
|---|---:|---|---|---:|
|2|32|512 /81920|5288 /4|0,589|
|5|32|1280 /204800|6680 /4|1,485|
|10|32|2560 /409600|9000 /4|3,013|
|20|36|5120 /819200|13769 /5|6,204|
|30|46|7680 /1228800|18538 /6|9,571|
|50|66|12800 /2048000|28076 /8|16,837|

Modelo contábil parcial atualizado: `1024R + C×(32KiB+4096) + 2CM`, majorando cursores, três conjuntos de ledger, recibos, diagnóstico de perda e lote terminal dentro de32KiB/cliente. É hipótese de heap a verificar com medição de objetos alcançáveis, não wire bytes convertidos em heap. Exclui mundo/DTOs/JVM/stacks/buffers nativos e conteúdo.

| C | Snapshots agregados10 /15 /30Hz MB/s | Eventos / terminais MB/s a1 página/tick/cliente |
|---|---|---|
|2|0,106 /0,159 /0,317|0,235 /0,143|
|5|0,334 /0,501 /1,002|0,589 /0,358|
|10|0,900 /1,350 /2,700|1,177 /0,716|
|20|2,754 /4,131 /8,261|2,354 /1,433|
|30|5,561 /8,342 /16,684|3,532 /2,149|
|50|14,038 /21,057 /42,114|5,886 /3,582|

MB decimal; body máximo de eventos3920B, fio3924; terminal2384B, fio2388. Somar colunas só nessa hipótese de serviço; exclui bootstrap/conteúdo, pedidos, ACKs/controles e TCP/IP. OFFER195B, RECOVERY_STATUS128B, CLOSE104B e RESUME122B são controles finitos; não são tráfego contínuo por tick.

Custo do owner: append visita até C consumidores; evicção visita C por registro eliminado; construção de página procura até R registros (`O(CR)` por rodada completa); verificação de prazo visita C. Ledger/limpeza varre até L registros contra até C conjuntos, por consumidor removido, pior caso `O(C²L)` para perda simultânea; estabilização em cascata e guardas por comando acrescentam `O(C²)` de inspeção por ciclo com B fixo. C50 implica até640000 visitas de busca por rodada de páginas; `C²L=165000` verificações de conjuntos por conjunto de C varreduras de ledger, que teardown/registro de perda podem repetir, além de alocações/combate. Nenhum I/O/espera no owner. A amostra `emit4Rns` mede somente captura/evicção/diagnóstico em memória, sem writer/rede/GUI, sem aquecimento controlado: final-directed registrou1,701 /1,824 /3,428 /11,063 /19,790 /13,142ms para emitir4R nos seis perfis, respectivamente. Variação/JIT impedem extrapolar esses números para33,33ms do mundo. Heap/RSS/GC/soak e tempo total do owner permanecem bloqueios de promoção.

## Fechamento candidato aplicação9/schema1/revisão1

Não há reserva/ativação em Protocol. Continuam os tipos, enums, opcodes32..56, strings e layouts G/K/P da [proposta004A](ALPHA-SCALE-004A-RELATORIO.md), com as substituições normativas desta seção. O digest novo torna o candidato anterior incompatível: comparação exata; sem aceitação permissiva ou downgrade automático. `H=6`, `I=32`, `D=12`, nonce UUID16. Inteiros big-endian, contadores positivos implementáveis até Long.MAX_VALUE, sem wrap. Perda é identidade/contexto específicos, nunca autenticação de conta/save.

**OFFER agora195B:** offsets0..173 iguais à004A;174 consumidores:u8;175 slots:u16=L;177 ledger:u16=L;179 terminais/página:u8=24;180 pending/inFlight/controls/ACKinbox:u8×4=1/1/4/4;184 passoSpawn:u16=40;186 candidatos:u16=256;188 máscaraCadências:u8=7;189 flags:u8=0;190 recoveryMs:u32=5000;194 registrosDiagnóstico:u8=C. Digest SHA256 dos bytes2..37 concatenados com70..194; oferta continua≤256B. Slots incluem reservas ativas. R/bytes e cadências continuam explicitamente negociados.

| Opcode | Controle / layout após H,I,D quando indicado | Body máximo B |
|---|---|---:|
|32|OFFER, acima (sem D)|195|
|33 /34|ACCEPT /REFUSAL, anteriores|70 /39|
|35|SNAPSHOT_PART, header125 +payload≤3971|4096|
|36 /39|EVENT_PAGE /TERMINAL_PAGE, header80 +registros|3920 /2384|
|37 /38 /40|EVENT_RECEIPT /SNAPSHOT_ACK /TERMINAL_ACK, anteriores|58 /66 /71|
|41|RECOVER: H,I,D,after:u64|58|
|42|RECOVERY_STATUS, abaixo|128|
|43|RESUME anterior106 +nonce16|122|
|44 /45 /46|INTENT /GAMEPLAY_REQUEST /SKILL_REQUEST|67 /91 /79|
|47|HELLO anterior, sem I,D|344|
|48|WELCOME anterior90 +nonce16|106|
|49|CLOSE, abaixo|104|
|50|CONTENT anterior, data≤2800|2897|
|51 /52|PING /PONG anteriores, sem I,D|14 /14|
|53 /54|WORLD_REQUEST /APPEARANCE_REQUEST|91 /122|
|55 /56|ATTRIBUTES /ENERGY|102 /114|

**Correção aritmética ENERGY:** `50+32+8+8+4×4=114B`, não118. Não altera aplicação legada. Todos os tamanhos são body; fio acrescenta prefixo4.

RECOVERY_STATUS: `H,I,D,status:u8,firstAvailable/head/lostFrom/lostThrough:u64,failureMask:u32,nonce:UUID,ack:u64,pendingEvents:u64,pendingTerminals:u16,announced:u16,remainingMs:u32,reason:u8` =128B. Status0=REPLAY,1=GAP apenas diagnóstico transitório anterior ao encerramento,2=STALE,3=CLOSED,4=IRRECOVERABLE. Reason0=NONE,1=HISTORY,2=DEADLINE,3=TERMINAL_BUDGET,4=DISCONNECT. FailureMask bits0..5 continuam correspondendo à enumeração histórica, mas atraso individual não liga MANDATORY_GAP/DISCONNECT_DEBT globais; CAPTURE/IDENTITY/ausência sistêmica de reserva são impeditivos. Remaining é arredondado para cima, máximo5000, sem permitir renovar started. PendingEvents=`head-ack`, nunca ACK declarado pelo cliente. Contagens são informativas; identidades completas das obrigações ficam no registro finito do owner.

CLOSE: `H,I,D,nonce:UUID,motivo:u8,ack/head/lostFrom/lostThrough:u64,pendingTerminals:u16,announced:u16,disposition:u8` =104B. Motivos1..8 da recusa; perda individual usa8=IRRECOVERABLE. Disposition0=sem dívida,1=UNFULFILLED; jamais existe CONFIRMED por fechamento. Uma tentativa de envio de STATUS/CLOSE no orçamento de controles já negociado; writer/watchdog não pode bloquear cleanup esperando ACK. Cliente pode desaparecer sem receber CLOSE; diagnóstico local não alega entrega do controle.

RECOVER exige after igual ao ACK efetivamente aceito do D atual; repete lote em voo, sem alterar cursor/nonce/prazo, ou informa IRRECOVERABLE e encerra. RESUME só vale na conexão/nonce atual e após bootstrap atômico, hash/contexto/cut/fronteiras exatos, replay até fronteira necessária e terminais elegíveis quitados. É controle de retomada após bootstrap, não reconexão TCP. WELCOME novo fornece nonce e baseline novos; não pode carregar obrigação antiga como satisfeita.

**Mudança de contexto:** primeiro parar admissão/comandos do contexto anterior, capturar cancelamentos e selar head. Drenar até esse head com as reservas já feitas e o prazo absoluto restante, nunca renová-lo. Só abrir outro I/geração após quitar os dois canais; se impossível, CLOSE/UNFULFILLED da sessão antiga e nova entrada independente. Não transportar dívida, cut parcial ou mailbox para outro contexto; mensagens antigas STALE antes da mailbox. Falha sistêmica impede ativação/promoção do novo contexto. O laboratório continua recusando fork/revisão; esta é especificação implementável para004B, não migração implementada.

**Validação antes de reservar/alocar no futuro codec:** prefixo6..4096; H/opcode/schema/revisão exatos; I/D/nonce/hash/digest atuais; inteiros/flags/enums/coordenadas; comprimento textual antes de decodificar. S(n):u8 de bytes UTF-8 estrito, sem substituição, cap≤255; nomes240B, chaves31B (domínio lifecycle32, região7); rejeitar ASCII fora da gramática de cada chave. ModifiedUTF somente nos campos privados legados da proposta, prefixo u16, aviso≤600 bytes; proibir NUL/surrogates/chaves fora de ASCII conforme campo. Bool apenas0/1. Não truncar texto para caber.

Fragmentos: totalSeção positivo≤G/K/P, contagem exata ceil(total/3971), índice<contagem, tamanho exato min(3971,total−índice×3971), body com header real+payload, soma≤M, cálculos checados em long antes de converter. Teto por seção/total de fragmentos conforme C; uma montagem com prazo absoluto500ms. Duplicata idêntica não renova prazo; divergente, outro cut/contexto/hash ou trailing bytes invalida. Validar metadados completos antes dos buffers; estado parcial não é baseline. Página: count≤24, payloadBytes exatamente body−80 e soma dos registros decodificados; máximo160/96 por registro, sequências contíguas, after/through coerentes, terminais after/through0, fonte/gerações/versões válidas. Limites CONTENT4MiB/2800 e negociação2s/bootstrap10s continuam absolutos.

`ScaleWireRecoveryFixtureTest` escreve campos tipados de todos os controles32..56, incluindo headers35/36/39, oferta dos seis perfis e strings multibyte. O modelo de metadados testa overflow u32, contagem/índice/comprimento inválidos antes de retornar tamanho reservável. Isto verifica aritmética e especificação; **não é decoder/round-trip de produção nem prova adversarial de um codec que ainda não existe**.004B precisa implementar essas validações, serialização canônica/digest e consumidor antes de qualquer ativação de transporte.

## Evidências, revisão e bloqueios

Arquivos de produção alterados nesta etapa: `rpg/ScaleEventStream.java`, `multiplayer/ScaleSessionLaboratory.java`, injeção de relógio exclusivamente experimental em `multiplayer/RpgSessionWorld.java`. Testes novos: `ScaleRecoveryPolicyTest`, `ScaleConsumerIsolationTest`, `ScaleEmissionBudgetTest`, `ScaleWireRecoveryFixtureTest`; expectativas antigas atualizadas em `ScaleEventStreamTest` e `ScaleEventIntegrationTest` para a decisão explicitamente autorizada, acrescentando asserções de perda/ausência de ACK fictício. Sem alteração no motor/catálogo/código de codecs6/7/8.

Baseline anterior dos cinco arquivos já existentes preservada em `.task-checkpoints/ALPHA-SCALE-004A.1/before/`. Rodada inicial `directed` falhou na compilação por método de isolamento ausente no patch; corrigido, sem mudar critérios. `directed-2`:33 testes,0 falhas/erros/skips. `integration`:81 testes,0 falhas/erros/skips, incluindo40 skills e execução com30 participantes. Rodadas não são somadas.

**PASSOU final-directed:**124 testes,0 falhas/erros/skips. **PASSOU regression:**432 testes,0 falhas/erros/skips. A revisão delimitada `sg_reviewer` encontrou a cascata de cancelamento e levantou a obrigação futura de ATIVA na desconexão. Ambos corrigidos e cobertos; `review-fixes`:8 testes,0 falhas/erros/skips; `final-regression`:434 testes,0 falhas/erros/skips. Não somar rodadas sobrepostas.

Conferência posterior do mesmo mecanismo encontrou perda durante dispatch de outro participante; a guarda nas três entradas foi acrescentada e revisada. `sg_reviewer` conferiu o delta e os três novos cenários de isolamento: **sem novos achados P0/P1/P2**, revisão estática sem execução de testes pelo revisor. A última guarda é exclusiva do laboratório; não modifica motor/captura nem aplicações6/7/8. O ensaio focal final do laboratório é registrado abaixo, distinguindo seu estado dos434 testes anteriores.

**PASSOU final-laboratory no estado final:**64 testes,0 falhas/erros/skips, recompilando todos os fontes/testes e cobrindo guarda durante dispatch, cascata por cancelamento, desconexão após ATIVA, recuperação/prazo/ledger, lifecycle, mailbox, reservas, admissão TCP operacional2 e perfis do mundo. Os434 testes de regressão incluem as40 habilidades e aplicações6/7/8; precedem somente a última guarda exclusiva do laboratório e seu teste, depois validados nesta rodada focal. Não se somam434+64 como casos distintos.

O oráculo dos29 compara por60 ticks com saída manual no mesmo tick na referência: posição/HP/moedas/cooldowns, inimigos completos e contadores autoritativos de eventos. Todos29 têm comando de movimento visitado após a perda. Não é comparação integral de saves/quests/inventários nem ensaio de30 conexões TCP: estes não foram alterados ou usados como prova nesta etapa. Nova entrada31 recusa comandos/saídas do token antigo; shutdown exige zero reservas/atores/bytes vivos. Os testes de40 habilidades comparam captura ligada/desligada e mantêm energia/cooldown reais.

**Lint:** compilação Java17 de todos os fontes/testes nas cópias isoladas; PMD7.29/regras existentes limitado aos três fontes alterados:58 alertas antes,59 depois/final, exit4, zero erros de análise/configuração. Delta líquido+1 (inclui nomes campo/método e nulificação explícita de lote, com redução de outras regras); não declarar lint limpo nem alterar confinamento ao owner para satisfazer heurística. Logs/XMLs em `lint/`. `git diff --check -- server` e conferência do delta novo sem conflitos/whitespace. Aplicadas também `copy-review` e `docs-sync` somente ao relatório/comentários desta etapa, preservando documentos históricos e distinguindo proposta wire de runtime.

Evidências em `.task-checkpoints/ALPHA-SCALE-004A.1/`, com `manifest.json`, `delta.patch`, seleções de testes em `tests-*.txt`, summaries e XMLs por rodada. Wrapper isolado/offline inspecionado, TEMP/TMP/JAVA_TOOL_OPTIONS sob `tmp/` desse checkpoint. Nenhuma imagem/exportador, saves, ORG-03/D33 ou laboratório193–196 executado. Monitor apenas lido: status gravado sem pendências/falhas; não foi iniciado/configurado. Nenhuma instalação, operação externa, commit/push/reset/clean.

Comandos executados na raiz (seleções completas preservadas nos arquivos indicados; cada output é uma pasta nova):

```powershell
$env:TEMP=(Resolve-Path .task-checkpoints/ALPHA-SCALE-004A.1/tmp).Path
$env:TMP=$env:TEMP
$env:JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$env:TEMP"
$sgRegression=Get-Content -Raw .task-checkpoints/ALPHA-SCALE-004A.1/tests-regression.txt
python -B tools/server_quality/run_quality.py --mode test --offline --tests $sgRegression --output .task-checkpoints/ALPHA-SCALE-004A.1/final-regression
$sgLaboratory=Get-Content -Raw .task-checkpoints/ALPHA-SCALE-004A.1/tests-laboratory.txt
python -B tools/server_quality/run_quality.py --mode test --offline --tests $sgLaboratory --output .task-checkpoints/ALPHA-SCALE-004A.1/final-laboratory
git diff --check -- server
```

PMD foi chamado diretamente pelo `PmdCli check --file-list`, com o mesmo ruleset/Java17/aux-classpath do wrapper e somente os três fontes; listas de arquivos e relatórios em `lint/`. Não chamar instalação ou campanha ampla para reproduzir lint. Para repetir testes, usar outro output novo, nunca sobrescrever as evidências existentes.

**Bloqueios de promoção preservados:** capacidade sustentável/tempo total do owner, heap/GC/soak, implementação e validação real do codec/consumer/writer/watchdog9, ensaio TCP ampliado, GUI/EDT e dois PCs/Radmin, mais gates B1.5/C1.1. Um timeout individual não homologa o perfil30/50; CAPTURE/autoridade/integridade continuam impeditivos. Wire aqui é candidato implementável, sem autorização automática para004B.

## Rollback localizado

Encerrar o laboratório e seus recursos. Reverter somente o delta desta etapa nos cinco arquivos com cópia `before/`, preservando toda a SCALE-004A e alterações locais anteriores; retirar os quatro testes novos e este relatório apenas se sem dependentes. Guardar evidências. Não restaurar arquivos de HEAD nem usar reset/clean. Nenhum transporte/binário/serviço foi publicado. Próximo passo sugerido: avaliar o candidato fechado para autorizar004B separadamente, sem iniciá-la nesta entrega.
