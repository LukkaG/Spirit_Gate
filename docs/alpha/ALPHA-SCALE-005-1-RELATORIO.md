# ALPHA-SCALE-005.1 — Estabilização e correção de bloqueios

30/11/2026 · SERVER · CRÍTICO · AGENT-OPT-002 · branch `beco` · HEAD `31eb1a514640a752a7116db5d67b566fed11d639` com as alterações locais da SCALE-005 como referência funcional.

**Parecer sobre SCALE-006: bloqueada.** Há evidência positiva para a admissão concorrente e para a cadência visual desacoplada no simulador. A regressão de respawn e os critérios de desempenho e campanha ainda impedem a promoção. O recorte usou C=2, loopback, aplicação 9/schema 1/revisão 2 e owner a 30 Hz.

## Gate 1 — Admissão concorrente

O acceptor usava a mesma identidade para registro do socket e para entrada no mundo. Ao receber os ACCEPTs em ordem inversa, o owner admitia o ID maior primeiro e o guarda de `joinLaboratory` recusava o menor. O teste TCP mantém duas ofertas válidas em aberto e solta o ACCEPT da segunda primeiro. Na referência funcional da 005, o segundo ACCEPT recebido pelo owner retornou REFUSE (34) em vez de WELCOME (48). No candidato, ambos foram admitidos em ordem crescente de ID autoritativo, com nonces distintos e recusa explícita do terceiro participante.

`ScaleTcpServer.java` passou a registrar o transporte por chave do acceptor e atribuir o ID autoritativo apenas no owner, no processamento de ACCEPT. O limite de ID autoritativo e as validações de reserva, geração e contexto continuam em vigor. Tentativas recusadas podem deixar lacunas numéricas. As negociações continuam concorrentes. O simulador lança todas as solicitações sem a barreira entre os dois primeiros bootstraps.

No recorte de 50 solicitações houve dois bootstraps completos, 44 erros de socket e quatro EOF durante negociação. Os participantes admitidos tinham índices 22 e 29 no gerador e receberam IDs 1 e 2. Pico C=2. O STOP confirmou `terminated=true`, zero peers, pares físicos, reservas e dívida terminal. Os encerramentos de transporte sob saturação conservam sua classificação. A rodada não mede a elegibilidade individual de cada tentativa recusada. O caso controlado de ACCEPT invertido verifica a ausência da recusa indevida para duas reservas elegíveis.

Os testes de abandono e timeout usam TCP real. O abandono verifica a volta a uma reserva e um par de transporte, zero negociações e admite uma reposição. Na primeira rodada da classe de prazos houve sete aprovações. Na repetição houve uma falha de watchdog: a fixture podia ler `players()==1` entre WELCOME e a publicação da contagem ao fim do tick. A medição agora observa primeiro o segundo jogador, mantendo o prazo e as asserções de watchdog. A regressão final passou **182 de 182 casos** via JUnit Launcher no diretório do módulo, incluindo SCALE TCP, watchdog, mailbox, codecs 6/7/8 e o caso autoritativo de respawn ocupado/livre. Uma tentativa anterior a partir da raiz falhou em três testes legados por resolverem `../assets` fora do projeto. Reexecutados a partir de `server`, passaram.

## Gate 2 — Respawn e EOF

Duas execuções da mesma fixture por versão, em JVMs novas e com os mesmos parâmetros, antecederam as correções deste gate. A referência da 005 apresentou EOF durante a troca de contexto e uma falha com HP zero. O candidato inicial apresentou duas falhas com HP zero após retomar a observação.

As traces de rotação mostraram o tick chamar `loss` com a sessão em `CONTEXT_ACCEPT` havia 1 a 2 ms. O cursor antigo já tinha sido removido do stream, mas continuava registrado no peer. A consulta retornava ausência e o owner encerrava a conexão. O candidato limpa o cursor na rotação, deixa a sessão sob a reserva de contexto e publica o novo relógio antes de anunciar a fase. WELCOME vincula o cursor novo após ACCEPT válido. Uma trace anterior, coletada com instrumentação experimental diferente, registrou fechamento dos dois sockets após falha global do owner durante DRAIN. A exceção original desse caso ficou sem captura. As traces confirmam o mecanismo individual de rotação em duas execuções.

A fixture TCP nova retém o ACCEPT no cliente por seis ciclos observáveis do owner. Na referência, o servidor publicou um participante quando deveria manter dois. No candidato, manteve o participante sem cursor, preservou a segunda observação e completou RESUME com a região correta após liberar ACCEPT.

Para HP zero, a trace confirmou casa livre no tick 379 de uma rodada e casa ocupada no tick 382 de outra, depois de ambas passarem pelo filtro do snapshot da fixture. No tick ocupado, os inimigos nas posições aproximadas (152,24, 275,98) e (127,76, 275,98) estavam a menos de 31 unidades da casa (140,300). O segundo jogador estava em (140,410). A recusa é regra legítima do mundo. O teste de respawn bem-sucedido agora observa a casa que o ator recebeu no bootstrap e aguarda margem para o movimento de inimigos antes de pedir respawn. A fixture continua exigindo HP positivo e geração nova. O caso autoritativo preexistente cobre casa ocupada e depois livre com posições controladas. A mudança de ocupação foi observada em TCP, e ainda falta uma fixture que a sincronize deterministicamente durante DRAIN.

## Gate 3 — Consumidor lento

O L da 005 dormia 500 ms no callback de snapshot. Isso atrasava o retorno ao poll, a leitura de eventos e o envio de recibos. No candidato a observação aplica todos os cortes normalmente, e o simulador conta amostras de apresentação separadas com intervalo mínimo de 500 ms. O recorte headless funciona por amostragem no callback rápido e mantém estado finito. Uma integração gráfica com fila de apresentação continua fora desta entrega.

Comparação com seed 42, BOW, 5 ações/s, snapshots a 10 Hz, atraso de recibo/PONG de 50 ms, aquecimento de 10 s e coleta de 20 s. O L da referência aplicou 11 snapshots e 59 eventos antes de perder a observação por DEADLINE, com zero timeouts de escrita. No candidato N e L aplicaram 309 snapshots e 206 eventos cada. L contou 56 amostras visuais e ambos terminaram sem perda ou timeout de escrita. Os contadores de cliente incluem bootstrap, aquecimento, coleta e drenagem.

Os novos perfis de diagnóstico do simulador são E, que atrasa o callback de evento, e T, que limita a frequência de chamadas à leitura TCP. `stageDelay` é independente do atraso dos recibos. T limita leitura por frames do aplicativo. O buffering TCP e do JDK continua ativo. P para de ler depois do bootstrap, R lê e valida as páginas sem aplicar eventos/terminais, e `delay` atrasa recibos de evento e PONG. E permite medir atraso no estágio de aplicação, embora a aplicação síncrona também atrase a próxima leitura e o recibo. Os limites de retenção, prazo absoluto de 5 s e ordem de aplicação e confirmação continuam regidos pelo contrato da 004B.

Os recortes abaixo usaram BOW a 5 ações/s e 10 Hz, 2 s de aquecimento e 10 s de coleta. N completou todas as rodadas e o STOP confirmou teardown. Nenhum ensaio teve timeout de escrita.

| Recorte | Aplicação do segundo peer | Perda no servidor |
| --- | --- | --- |
| N/E, callback de evento +100 ms | 8 snapshots, 55 eventos, encerrou | 1 DEADLINE |
| N/T, poll a cada pelo menos 100 ms | 31 snapshots e 95 eventos, completou | 0 |
| N/N, recibo/PONG +250 ms para ambos | 130 snapshots e 105 eventos por peer, completaram | 0 |
| N/P, sem leitura | Só o snapshot de bootstrap, zero eventos | 1 DEADLINE |
| N/R, sem aplicar páginas | 54 snapshots, zero eventos, encerrou | 1 DEADLINE |

E e T também podem reduzir a cadência efetiva de pedidos do peer afetado, pois compartilham o loop de ações. Os JSONL preservam `commandsWritten` e os contadores aceitos por peer. Os recortes localizam o atraso introduzido com o mecanismo escolhido. A perda em N/P demonstra isolamento por dívida de aplicação mesmo com outro peer ativo. A ausência de timeout de escrita impede usá-la como evidência de bloqueio de socket.


## Gate 4 — Ambiente e reprodução

Windows 10 Pro x64, build 19045, oito processadores lógicos, aproximadamente 7,8 GiB de RAM, Maven 3.9.11 e HotSpot JDK 24.0.2. Os runtimes portáteis encontrados são 24.0.2 e o Red Hat Java do VS Code contém Temurin 25.0.4.1. A consulta a PATH, registro e instalações conhecidas não localizou JVM 17 utilizável. `wsl -l -v` retornou ajuda de instalação e o registro Lxss do usuário não listou distribuições. Os testes rodaram em JVM 24, compilados com `--release 17`.

O Maven offline com o cache local concluiu `test-compile` por reaproveitamento. Para garantir recompilação, `javac --release 17 -encoding UTF-8` compilou os fontes alterados em uma sobreposição em `server/target/scale005-1/classes`. O log histórico do Surefire 3.5.2 registra ausência de `SurefireReportParameters`. O jar do plugin existe no cache local, sem o conjunto de jars Surefire de suporte nos dois caches inspecionados. O Launcher JUnit Platform 1.11.4 e o Jupiter 5.11.4 estavam disponíveis no cache de usuário. A execução usou classe lançadora reutilizada da 005 e home, logs e tmp isolados no workspace. O relatório da 004B registra 269 alertas PMD 7.29 e exit 4. O XML e a distribuição PMD histórica não foram localizados nas pastas de evidência e instalação conhecidas. O monitor não tinha `logs/monitor/status.json` e não havia relatórios brutos em `logs/erros`.

## Gate 5 — Desempenho

Ensaios sequenciais, sem builds concorrentes, JVMs servidoras novas e quatro processadores ativos configurados. Os p99 abaixo são bordas superiores de buckets da diferença entre as duas amostras de coleta. Os picos de startup vêm do anel de ticks acima de 33,333 ms, fora da janela medida.

| Rodada | Owner p99 ms | Agenda p99 ms | Oferta a recibo p99 ms | GC ms / JIT ms na coleta | Alocações owner / writers, MB |
| --- | ---: | ---: | ---: | ---: | ---: |
| N/N referência | 3,146 | 3,146 | 100,663 | 12 / 1.265 | 19,97 / 40,50 |
| N/N candidato | 3,146 | 3,146 | 100,663 | 11 / 1.248 | 19,84 / 40,47 |
| N/L referência | 2,097 | 8,389 | 100,663 | 0 / 935 | 11,61 / 15,31 |
| N/L candidato | 2,621 | 4,194 | 100,663 | 10 / 1.411 | 19,72 / 40,38 |

O N/L da referência sofreu perda no aquecimento e mediu só um peer ativo na coleta. Suas alocações mais baixas refletem uma configuração efetiva diferente. No N/N, ambos os processos mantiveram dois peers e não registraram novo tick acima de 33,333 ms na coleta. Ambas as versões tiveram picos iniciais no owner e lag subsequente. Tempo agregado de compilação, GC e alocação caracteriza a janela, mas por si só não atribui o pico a JIT, GC ou preempção. O lag p99 do candidato N/L superou o referencial de 3,33 ms. O par de medições curtas não fecha B1.5/C1.1.

Um ensaio adicional por versão anexou JFR do JDK ao processo servidor via `jcmd PID JFR.start name=scale005 settings=profile filename=...`. O attach ocorreu antes da coleta. O custo observado inclui attach e perfil. No N/N de referência, o p99 de agenda passou de 3,146 ms sem perfil para 8,389 ms com perfil. No candidato passou de 3,146 ms para 12,583 ms. Cada condição tem uma amostra. A diferença combina instrumentação e variação entre processos e não estima overhead isolado. O JFR registrou uma coleta G1 em cada rodada, com 6,31 MB pós-GC na referência e 6,04 MB no candidato, 30 e 29 amostras de execução no owner, e amostras de alocação nos writers e no owner. Uma coleta por processo não permite inferir tendência de retenção. O relógio do histograma de picos não foi alinhado ao perfil em resolução suficiente para atribuir preempção, GC ou JIT a ticks específicos. Essas gravações foram feitas antes da correção de rotação.


A prova de justiça em mailboxes usa a fixture determinística de filas cheias, rotação do primeiro participante e visita por quota. O teardown mostra recursos SCALE zerados nas rodadas saudáveis. Continuam pendentes a medição de memória pós-GC em série, as ofertas por destino separadas de reofertas, as obrigações terminais não cumpridas por contexto e a correlação de página e recibo entre os processos.

## Gate 6 — Campanha e reversão

A primeira rodada de 100 ciclos concluiu 200 bootstraps com 200 IDs distintos, 200 evidências de terminal com quatro hits e 200 recibos terminais. No ciclo 42, a amostra `QUIESCENT` publicou `liveObservations=1` com jogadores, pares, reservas, ledger e dívida zero. O owner atualizava a contagem de observações depois de publicar a contagem de jogadores. A barreira da 005 só esperava os recursos do transporte e podia colher o estado entre essas duas publicações. O predicado de supervisão agora exige também a publicação de zero observações, negociações, peers registrados, backlog e ledgers. Mantém o timeout de 2 s do comando `QUIESCENT`. A amostra do ciclo 42 e o STOP original foram preservados em `final-cycles100.jsonl`. Os dois testes específicos de admissão inversa e rotação passaram após recompilar o último hunk.

A repetição final, `quiescence-cycles100.jsonl`, completou **100 ciclos, 200 bootstraps e 200 IDs distintos**, com 200 terminais de quatro hits observados e 200 recibos no servidor. As 100 amostras de quiescência zeraram participantes, observações, peers, pares, reservas, negociações, backlog e ledgers. Pico C=2, 10 threads após cada ciclo e 7 no STOP, com `terminated=true`. Cada terminal observado conta uma aplicação por destinatário. A inclinação de memória pós-GC segue aberta.

O N/L final, `quiescence-NL.jsonl`, manteve os dois participantes sem perda ou timeout. Cada peer aplicou 309 snapshots e 206 eventos. L contou 55 amostras visuais. O p99 de owner e de agenda foram 3,146 ms e 2,621 ms, respectivamente. A rodada curta posterior não substitui a repetição de B1.5/C1.1 e a investigação da dispersão de agenda em Windows.

O N/N final, `quiescence-NN.jsonl`, aplicou 309 snapshots e 216 eventos por peer, sem perdas e com teardown completo. O owner marcou p99 de 3,670 ms e a agenda, **6,291 ms**, acima do referencial de 3,33 ms. Ambos os diagnósticos finais mantiveram 100,663 ms de p99 entre oferta e recibo. O p99 de agenda voltou a exceder o referencial em uma execução sem JFR, com binário final e sem build concorrente.

As repetições de 60 s + 10 min, P/P sob pressão e o saudável de 30 min permanecem em espera por B1.5/C1.1. Um P/P sem atividade não demonstra watchdog. O teste dirigido de watchdog demonstra escrita bloqueada e progresso de um peer saudável sob outra condição. C=2 permanece o teto aprovado e SCALE-006 segue bloqueada.

As evidências novas estão em `server/target/scale005-1/`, incluindo `reverse-reference.log`, `admission-50.jsonl`, `death-*.log`, `reference-*.jsonl`, `candidate-*.jsonl` e `isolated-*.jsonl` e `quiescence-*.jsonl`. A referência da 005 veio do overlay `server/target/scale005/updated`, colocado antes dos binários candidatos no classpath. A comparação de respawn reutilizou a mesma classe de teste.

### Comandos de reprodução

Na raiz, com o classpath apontando primeiro para a sobreposição das classes da 005.1. Use o mesmo JDK para as duas versões e um nome novo para cada saída.

```powershell
$env:JAVA_TOOL_OPTIONS = '-Djava.awt.headless=true -XX:ActiveProcessorCount=4'
java -cp 'server/target/scale005-1/classes;server/target/classes' com.projetok.multiplayer.ScalePlayerSimulator players=2 seed=42 warmup=10 seconds=20 hz=10 actions=5 behavior=BOW profiles=N/L delay=50 out=server/target/scale005-1/repro-nl.jsonl
java -cp 'server/target/scale005-1/classes;server/target/classes' com.projetok.multiplayer.ScalePlayerSimulator players=2 seed=42 warmup=0 seconds=1 hz=10 actions=5 behavior=THUNDER profiles=N delay=0 cycles=100 out=server/target/scale005-1/repro-cycles.jsonl
```

Para reproduzir a ordem inversa com o Launcher local, use o seletor `com.projetok.multiplayer.ScaleTcpDeadlinesTest#acceptsBothEligibleSocketsWhenAcceptOrderIsReversed`. Para a rotação, use `com.projetok.multiplayer.ScaleTcpTest#contextOfferCanWaitSeveralOwnerTicksForAccept`. A referência de rotação troca só as classes de `ScaleTcpServer`, para usar a mesma fixture e o mesmo cliente com gancho em ambas as rodadas.


Para reverter, remova somente os hunks da 005.1 em `ScaleTcpServer.java`, `ScalePlayerSimulator.java`, `ScaleTcpClient.java`, `ScaleTcpDeadlinesTest.java` e `ScaleTcpTest.java`. Preserve a instrumentação e os arquivos locais anteriores da 005. Os dados de reprodução podem ser preservados separadamente do código. A revisão independente inicial dos hunks de IDs, simulador e teste de admissão não apontou P0/P1 e encontrou duas lacunas, tratadas pelos oráculos de devolução de reserva/par e pela separação entre snapshots aplicados e amostras visuais.
