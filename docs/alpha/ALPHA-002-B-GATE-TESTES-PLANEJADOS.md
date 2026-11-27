# ALPHA-002-B-GATE — Testes planejados

20/11/2026. **Nenhum teste foi executado nesta GATE.** Esta é uma matriz para implementação futura autorizada, não resultado de homologação. [Contrato](ALPHA-002-B-GATE-CONTRATO-PROPOSTO.md), [compatibilidade](ALPHA-002-B-GATE-COMPATIBILIDADE.md), [relatório/evidências](ALPHA-002-B-GATE-RELATORIO-DECISAO.md).

P0 bloqueia ativação do contrato; P1 bloqueia aceite visual/distribuição. Identificadores abaixo são cenários locais deste documento, não novas TASKs.

## Matriz determinística futura

| ID/prioridade | Cenário | Evidência/asserção necessária | Teste futuro / base disponível |
| --- | --- | --- | --- |
| T01 P0 | Cast aceito, ticks relativos 0/7/8/15/16/23/24/31/32/33 | Quatro segmentos em ordem; janela `[T,T+32)`; posição/corpo físico constantes e saída única. | JUnit engine + relógio injetado de apresentação, sem exportar imagem; `Alpha002LightningTest` como referência de servidor. |
| T02 P0 | Terminal normal | Quatro chamadas autoritativas no terminal, sem dano em cada projeção; ledger não duplica ao repetir tick. | Engine/encounter, preservar controle `fourImpactsAndRewardLedgerCannotRepeatWhenTickIsRepeated`. Vítima que morre cedo não exige quatro HITs. |
| T03 P0 | Cancelamento em T+1, T+15 e T+31 com ator vivo na mesma região/revisão | Recibo CANCELADA da chave exata; corpo reaparece no consumo, sem cortes futuros/dano tardio. | JUnit lifecycle + TCP de integração com causa controlada no owner. Fixture não deve fingir que há comando público de cancelamento. |
| T04 P0 | Início sai do histórico global após mais de 16 outros eventos | Snapshot completo ainda contém ativo; cliente entra na fase corrente sem replay de anteriores. | Engine/serialização e observador com consumo pausado; não basta injetar DTO isolado para provar transporte. |
| T05 P0 | Cancelamento/terminal perdidos e histórico transbordado | Recibo continua nos cortes até ACK; classifica NORMAL/CANCELADA sem silêncio/cooldown. | JUnit retenção + TCP lento; substituir deliberadamente lotes antes da escrita. |
| T06 P0 | Início e cancelamento inteiramente entre dois consumos | Nenhuma ocultação criada por evento antigo; inativo confirmado e recibo idempotente se execução foi anunciada. | JUnit consumidor + round-trip wire; observador nunca informado não reencena passado. |
| T07 P0 | Evento/lote duplicado, reordenado, antigo ou de mesmo tick | Ordem por corte/fronteira; duplicata não reinicia; mesmo tick com corte maior aceito quando válido. | JUnit receptor e codec; tráfego TCP real não precisa ser reordenado para simular atraso da EDT. |
| T08 P0 | Snapshot físico anterior ao início ou par de frames incompleto | Não cancela efeito novo nem autoriza ocultação com geração indefinida. | JUnit montagem/correlação e writer com barreiras determinísticas. |
| T09 P0 | Writer recebe gameplay de corte A e skills de B | Nova aplicação entrega lote pareado ou recusa; nenhuma mistura aceita como snapshot completo. | Teste de concorrência com latches/filas, sem sleeps arbitrários. Controle da publicação atual em campos separados. |
| T10 P0 | Novo cast do mesmo player, terminal velho atrasado | Terminal velho resolve apenas chave antiga; novo cast não herda estado encerrado. | JUnit token/geração/apresentação + engine real; `oldCancellationAndLatePendingCannotAffectReplacementExecution` como base. |
| T11 P0 | Dois lançadores com áreas simultâneas | Limpeza individual, controle restante intacto; até oito projeções totais e sem dano duplicado. | Engine e dois peers, `overlappingExecutionsRemoveOnlyTheirOwnAreaContribution` como referência. |
| T12 P0 | ID reciclado, ator/mundo substituído e restart com contadores iguais | Geração/época diferentes impedem ocultação/ACK antigos. | JUnit identidade/roster; simular nova autoridade sem banco/persistência. |
| T13 P0 | Domínio incompatível, morte, leave, remove, clear | Capturar resultado antes da remoção; nenhuma fase/IA órfã. Ator vivo continua visível após confirmação. | Engine/coordenador; ampliar fixtures ALPHA, sem mudar permissão de gameplay para forçar domínio em janela bloqueada. |
| T14 P0 | Região/revisão muda, volta ao hash/região anterior e rollback de revisão | Contexto novo mesmo com hash repetido; memória e ACK antigos recusados. | JUnit installRevision/recover + TCP de conteúdo em ensaio isolado autorizado. Sem publicação real. |
| T15 P0 | Reconexão/novo observador tardio em T+19 ou depois de T+32 | Baseline completo, começa na fase corrente ou sem ocultar; não herda execução anterior. | TCP local e `LocalClient.reconnect`, preservando contrato efêmero e sem promessa de recuperar progresso. |
| T16 P0 | Participante entra tarde no servidor já em tick alto | Progresso calculado com relógio correto; diferença de ticks mundo/coordenador não desloca deadline. | JUnit coordenador + TCP, comparar amostra/início/deadline normalizados. |
| T17 P0 | Simulação congelada, duplicatas/Pong e rede sem novos cortes | Deadline de combate não usa parede; frescor expira visualmente sem afirmar cancelamento, duplicata não renova. | Relógios injetados e ensaio de freeze; antes/em/depois do limite candidato de 250 ms. |
| T18 P0 | Limite de recibos e ACK perdido/duplicado/futuro | Retenção limitada; reserva encerra ativos já anunciados; modo degradado não apaga recibos nem muda casts. ACK fora do contexto/intervalo não libera. | JUnit 16+2 candidato e TCP com atraso; assertivas de memória/fila e corte realmente enviado. |
| T19 P0 | Drenagem após degradação | Volta somente após ACK e baseline completo, fase corrente sem replay; sem novas invisibilidades sob cobertura incompleta. | JUnit protocolo/cliente; pausar e retomar consumo determinístico. |
| T20 P0 | Cliente 6/7 antigo em servidor novo | Golden bytes/envelopes iguais; nenhum novo frame; ambos continuam conectados. | Codec + TCP misto em sessões de no máximo dois peers; `SkillProtocolTest`, `ProtocolTest`, `ProtocolBoundaryTest`. |
| T21 P0 | Cliente novo com servidor antigo e novo | Negociação explícita, recusa antes de admissão, downgrade em socket novo apenas quando permitido; falha/timeout pós-Welcome não duplica admissão. | Fixtures de bootstrap e TCP; preservar prazo total de negociação existente. |
| T22 P0 | Solicitação falsa de suporte/ACK ou payload inválido | Não habilitar pelo nome/aplicação incompleta; limites validados antes de alocar; frame >4096, contagens, chaves, relógios e enums inválidos recusados. | Codec + testes de fronteira, sem instalar ferramentas. Novo tipo nunca enviado em 6/7. |
| T23 P0 | Broadcast e privacidade | Somente identidades efêmeras e dados visuais de região; sem cooldown alheio, ficha privada, token, inventário ou UUID persistente. | Inspeção de DTO + round-trip com dados privados distinguíveis nos dois peers. |
| T24 P0 | Corpo oculto e colisão visual | Snapshot, seleção/minimapa/hitbox preservados; `hidden` de thunder_5 não desativa correção física de RemoteTimeline. | JUnit timeline + GUI dirigida; preservar exceções das outras investidas. |
| T25 P0 | Regressão de autoridade | Quatro danos, energia, recargas, IA, tangência/LOS, colisão, XP, missão, inventário e progressão idênticos ao contrato A. | Seleção ALPHA e regressões relevantes após revisar efeitos colaterais das classes. Não repetir suite irrestrita. |
| T26 P1 | Movimento reduzido e queda de frames | Flashes limitados, sem rajada de segmentos passados, corpo volta ao fim/cancelamento; sem afirmar paralisia por geometria local. | JUnit apresentação + revisão humana GUI. Sem arte nova nesta GATE. |
| T27 P1 | 1366×768, 1000×700 e 640×480, resize/foco/retorno ao jogo | Centro/pivô/camadas corretos; hotkeys/HUD preservadas; nenhum travamento/efeito órfão. | GUI manual ou automatizada autorizada; não chamar exportadores históricos de galeria. |
| T28 P1 | Fechamento, listeners, timer e worker de assets terminando tarde | Nenhum callback reabre efeito/janela nem mantém conexão; descarte idempotente. | GUI/lifecycle dirigido, registrar threads/listeners antes/depois. |
| T29 P0 | Pior payload, taxa e fila | Frames ≤4096; apresentação cabe no orçamento aprovado; no máximo um lote pendente, recibos/fila limitados. | Contagem real por serialização, inclusive roster/18 recibos/strings máximas e overhead de associação do gameplay. |
| T30 P0 | CPU/memória/tick sob carga limitada | Custo owner sem I/O e sem crescimento após ciclos; tick nominal 33,33 ms; comparar percentis com baseline e reportar backlog. | Benchmark determinístico com 2 peers, 10/15/30 Hz e consumo lento; métricas de NetworkDiagnostics. Limite de regressão p95/p99 deve ser aprovado antes da rodada. |
| T31 P1 | Offline/Coop e outras 39 skills | Sem ativação acidental da extensão/ocultação; comandos/renderização existentes preservados. | Regressões selecionadas e smoke manual dirigido, fora de dados pessoais. |
| T32 P1 | Dois PCs físicos via Radmin + launcher EXE candidato | Mesma execução observada, atraso medido, reconexão/fechamento e conteúdo empacotado corretos. | Homologação posterior por operadores; identificar build/hash/configuração, nunca somar TCP loopback como prova física. |

## Preparação e isolamento obrigatórios na fase futura

- Confirmar Java 17 e `server/pom.xml`; revisar wrapper `tools/server_quality/run_quality.py` antes de usá-lo. Nenhum comando Maven/build foi executado nesta GATE.
- Trabalhar em cópia isolada com logs/home/docs/saves de teste e saída separada; não sobrescrever resultados históricos, PNGs, manifests ou saves pessoais.
- Selecionar classes após inspecionar escritas em disco. `NetworkSkillPresentationTest` exportou galerias em rodada histórica da frente A; não incluí-lo por simples correspondência de nome. Novos testes de apresentação devem validar estado/ordem/contagens sem gerar imagens.
- Testes propostos novos não têm nomes de classes reservados. Não escrever comandos `--tests` com classes ainda inexistentes como se fossem executáveis.
- Gates: codec/owner e retenção → cliente/reconciliação → apresentação/GUI → desempenho → ensaio físico. Parar expansão se regressão aparecer.

## Critérios de aprovação e evidência

Cada teste futuro deve registrar baseline/HEAD, comando exato, isolamento, configuração, asserções, resultado e limitações. JUnit usa ticks/relógio injetados; TCP cobre bootstrap/filas/writer reais com timeout finito. Teste que injeta causa equivalente deve ser rotulado, não apresentado como prova de gatilho público inexistente.

Não há SLA de rede física ou orçamento CPU aprovado nesta GATE. Propostas: payload/contagens com limites rígidos do contrato; tick p95/p99 e memória comparados com baseline sob o mesmo cenário. Definir tolerância de regressão e frescor antes de implementar, sem inventar desempenho medido.

Os 242 casos relatados em `ALPHA-002-A-SERVER-TESTES.md` são evidência histórica, não novos resultados. A presença dos testes ALPHA no checkout foi inspecionada; nenhum foi reexecutado. GUI, dois PCs/Radmin, launcher EXE, desempenho e aceite artístico permanecem pendentes.
