# ALPHA-SCALE-005 — Simulador de jogadores e estabilidade TCP

30/11/2026 · SERVER · CRÍTICO · AGENT-OPT-002 · branch `beco`, base `31eb1a514640a752a7116db5d67b566fed11d639`.

**Parecer: manter C=2 e bloquear a promoção para SCALE-006.** O simulador opera em JVM própria e usa sockets TCP reais contra outra JVM no loopback. A configuração de 50 solicitações chegou a dois bootstraps completos e pico autoritativo de dois participantes. Houve falhas de estabilidade que impedem aprovar a campanha prolongada.

A aprovação humana encerrou a etapa experimental SCALE-004B no contrato documentado. A 005 usa aplicação 9, schema 1, revisão 2, contextos individuais, NOT_DESTINED e owner a 30 Hz. A opção nova de cadência altera somente a captura periódica de snapshots do candidato de medição. Os construtores existentes continuam em 10 Hz. C1.1 e C2 seguem como gates independentes. A execução foi feita no Windows, com bytecode Java 17 e JDK 24.0.2 disponível. Nenhuma distribuição WSL foi encontrada no ambiente desta sessão.

## Gates e evidência

| Gate | Resultado |
| --- | --- |
| 1. Gerador | Implementado. De 1 a 50 pedidos, seed, aquecimento, duração, cadência 10/15/30, frequência de ação, comportamento, perfis, atraso de 0/50/100/250 ms, conteúdo de laboratório e JSONL. A região inicial é forest por contrato. Um comportamento de viagem permite visitar village. |
| 2. Jogadores | `MOVE`, `BOW`, `THUNDER`, `TRAVEL` e `DEATH` usam pedidos reais e observam o estado e os fatos recebidos. O contador de comandos aceitos usa o retorno do mundo. Em viagem/respawn, a aceitação é medida quando a ação drenada chega ao mundo. |
| 3. Consumidores | N lê e aplica. L limita a aplicação de snapshots a cerca de 2 Hz, bloqueando somente a thread daquele cliente. P encerra a leitura após bootstrap. R lê e valida páginas, descartando eventos e terminais antes da aplicação/ACK. O atraso artificial usa os slots finitos existentes de recibo de eventos e PONG. |
| 4. Estabilidade | Diagnóstico com os seis pares solicitados nas três cadências. Houve perda esperada em N/P e N/R, desconexão inesperada em N/L e picos acima do limite de tick. A matriz de três repetições 60 s + 10 min e o saudável de 30 min ficaram suspensos. |
| 5. Instrumentação | Parciais. Contadores e faixas finitas por estágio, variação de RTT, picos recentes, backlog, dívida, perdas, threads, recursos, heap, CPU, GC, JIT, alocações e bytes em amostras separadas. Lacunas de medição listadas abaixo. |
| 6. Promoção | Bloqueada. Investigar a admissão simultânea, o consumidor lento e os picos antes de aumentar o número de sessões. |

### Admissão e resultado por perfil

O primeiro N/N simultâneo terminou com uma recusa em dois pedidos. O acceptor atribui IDs antes da negociação e `joinLaboratory` rejeita IDs menores ou iguais ao último admitido. Assim, se o ID maior termina a negociação primeiro, o menor encontra o guarda de monotonicidade. A ordenação de bootstrap dos dois participantes de referência é uma escolha explícita do simulador. Admitidos esses dois, o excedente é lançado em paralelo. Na rodada de 50 foram 2 RESUMEs, 4 recusas wire, 40 falhas de socket e 4 EOFs antes de concluir bootstrap. O teardown devolveu os recursos observados. A classificação dos 44 encerramentos de transporte conserva a falha real recebida pelo cliente.

| Perfil / cadência / atraso | Evidência diagnóstica |
| --- | --- |
| N/N / 15 Hz / 100 ms | Dois saudáveis. 78 comandos ofertados, enfileirados e visitados, 65 aceitos. 84 sequências produzidas e 168 aplicações destinadas confirmadas até a amostra de saída da janela. |
| N/L / 10 Hz / 50 ms | N completou com 130 snapshots e 80 eventos. L encerrou com 11 snapshots e 59 eventos. O servidor contou uma perda. Falha de permanência. |
| N/P / 30 Hz / 0 ms | N completou com 375 snapshots e 57 eventos. P teve apenas o snapshot de bootstrap. Uma perda no servidor. Zero timeouts de escrita. |
| N/R / 30 Hz / 0 ms | N completou com 381 snapshots e 57 eventos. R teve 157 snapshots e zero eventos aplicados, com encerramento da observação. O servidor contou uma perda. |
| L/L / 15 Hz / 250 ms | Dois consumidores completaram com 25 snapshots e 84 eventos aplicados por cliente. A diferença entre aplicação e recibo até o fim da janela permanece visível no backlog. |
| P/P / 30 Hz / 0 ms | Ambos permaneceram com um snapshot inicial. A rodada ficou ociosa, sem fatos, dívida ou timeout de escrita. Inconclusiva para watchdog. |

O cenário BOW observou ataques básicos, leque e chuva por fatos `aetheri_1`, `aetheri_5` e `aetheri_3`, além de mudanças de posição, quedas de energia e recargas. As contagens de progresso são derivadas dos callbacks do cliente e independem do contador de aceitação do mundo. A asserção de ordem rejeita a reaplicação de sequência.
Colisão detalhada, NOT_DESTINED, recuperação e watchdog têm provas dirigidas nas fixtures TCP/laboratório anteriores e precisam ser lidos separadamente das rodadas autônomas.

O roteiro de viagem corrigido resolveu o ID a partir do conteúdo recebido. O primeiro cliente realizou duas mudanças de região e voltou a forest. O segundo permaneceu em forest. No roteiro DEATH, o primeiro observou HP zero e depois HP positivo. A volta foi decidida pelo mundo, como na operação normal. Em `final-thunder-victim.jsonl`, cada observador associou quatro impactos na mesma vítima e geração a um terminal normal. A correlação usa o marcador de resolução que compartilha o relógio global dos hits, mais a identidade da execução entregue pelo canal terminal. O servidor confirmou dois recibos distintos e zerou o ledger e a dívida.

Em `cycles100.jsonl`, 100 ciclos de dois participantes fizeram 200 bootstraps com IDs distintos e 400 recibos terminais. Todas as amostras pós-cliente mostraram zero observações, sockets, reservas, pares de transporte, ledger ocupado e dívida. Pico autoritativo C=2. A JVM do servidor manteve 10 threads nas dez primeiras e nas dez últimas amostras pós-cliente. Após STOP registrou sete threads, zero recursos SCALE e `terminated=true`. As faixas de heap usado foram 6,76–56,04 MB nas dez primeiras e 11,25–78,20 MB nas dez últimas, medidas em fases de GC diferentes. O critério de crescimento pós-GC permanece inconclusivo. Essa campanha foi executada com a primeira versão da telemetria, antes do acréscimo de métricas individuais e da revisão do roteiro THUNDER.

Com os contadores de perda adicionados, os reensaios N/R e N/L registraram `DEADLINE=1` cada. O N continuou nos dois casos. Em N/L o consumidor lento recebeu 11 snapshots e 59 eventos antes de cair, e o servidor registrou zero timeouts de escrita. Portanto, a falha confirmada nessa rodada foi de prazo de recuperação da observação.

### Medições e interpretação

A 005 usa histogramas cumulativos de 256 faixas, quatro subdivisões por potência de dois. O relatório subtrai as faixas de início e fim e usa a borda superior da faixa para aproximar percentis. Máximos do processo incluem startup e aquecimento. O TPS divide a diferença de ciclos pelo tempo monotônico entre amostras. Os contadores de clientes abrangem bootstrap, aquecimento, medição e drenagem. A coleta vai para JSONL em uma thread de supervisão e para o processo filho por stdio, fora do owner e dos writers.

| Rodada | TPS | Owner p50 / p95 / p99 / máximo, ms | Agenda p50 / p95 / p99 / máximo, ms |
| --- | ---: | --- | --- |
| N/N 15 Hz | 30,06 | 3,67 / 20,97 / 41,94 / 290,06 | 5,24 / 41,94 / 167,77 / 284,08 |
| N/R 30 Hz | 30,03 | 2,62 / 14,68 / 25,17 / 120,93 | 2,10 / 5,24 / 16,78 / 88,83 |
| N/P 30 Hz | 30,03 | 1,31 / 20,97 / 67,11 / 174,33 | 2,10 / 41,94 / 167,77 / 221,61 |
| N/L 10 Hz | 30,02 | 0,92 / 3,67 / 16,78 / 63,15 | 1,84 / 3,15 / 25,17 / 40,85 |
| L/L 15 Hz | 30,05 | 1,31 / 5,24 / 14,68 / 60,40 | 1,84 / 3,67 / 12,58 / 29,12 |
| P/P 30 Hz | 30,01 | 1,57 / 3,67 / 8,39 / 60,33 | 1,84 / 2,62 / 14,68 / 53,51 |

Essas séries curtas incluem rodadas em janela de atividade de build/testes. O backlog observado (posições globais, incluindo excluídas) atingiu 48 em N/N e 67 em L/L. O RTT N/N com atraso artificial de 100 ms atingiu 215,74 ms. RTT inclui processamento nos endpoints e espera pelo owner. Comparação com B1.5 exige repetição isolada, referência equivalente e gates de captura por peer, frescor, memória pós-GC e teardown. O lag p99 de referência é 3,33 ms e o p99 de tick precisa ficar abaixo de 33,333 ms. TPS perto de 30 pode coexistir com atraso devido aos ciclos de recuperação do scheduler.

A rodada diagnóstica dedicada N/N 15 Hz em `isolated-nn.jsonl` coletou 600 ciclos em 20 s após 10 s de aquecimento, a 30,02 TPS. O owner teve p50/p95/p99 de 0,786/3,146/7,340 ms e a agenda 1,835/3,146/20,972 ms. A agenda segue acima do referencial. Os p99 de captura por operação, busca, página, codec e escrita foram 1,573/0,041/0,655/1,311/0,655 ms. O p99 de RTT, variação de RTT e oferta a recibo foi 41,943/10,486/50,332 ms. Os pares confirmaram 308 aplicações destinadas para 154 novos fatos compartilhados e chegaram a backlog zero no fim da janela. O servidor escreveu 557.340 bytes de aplicação e leu 63.853 bytes em frames completos durante a coleta.

A JVM servidora anotou quatro ciclos de 41,55 a 57,76 ms no primeiro 1,32 s do medidor. Nenhum ciclo excedeu 33,333 ms no owner ou no lag durante a janela coletada. O log da JVM atribui a primeira pausa GC observada a 2,640 s, depois daqueles picos, e mostra atividade de compilação durante startup. O lag no início dos quatro ciclos variou de 0,54 a 4,03 ms. Os valores apontam para custo ou preempção durante o trabalho inicial do owner. A compilação é uma hipótese concorrente. A atribuição por método ou por espera da CPU requer um perfil de execução com relógios alinhados. Na janela, o servidor acumulou 2,56 s de CPU, 1,73 s de tempo de compilação reportado, duas coletas e 18 ms de GC. O owner alocou 23,49 MB e os writers 60,26 MB. Os processos foram amostrados separadamente com working set de 88,77–136,72 MB no servidor e 73,99–101,74 MB no gerador. O RSS vem de `isolated-rss.json`, não do heap da JVM. A instrumentação de diagnóstico e o polling de RSS fazem parte das condições desse ensaio.

Uma página em voo por canal torna o tempo de recibo parte da capacidade de drenagem. L segura o próprio callback de snapshot e, enquanto isso, também posterga a leitura de páginas e PONG. Os controles competem na inbox de quatro itens, cujo owner visita até quatro por ciclo. A ordem interna da mailbox roda entre participantes com quota por participante. Os pares com frequências diferentes dão uma visão de visita e aceitação por peer, mas falta provar justiça com filas cheias e carga simétrica. A retenção e o prazo de 5 s seguem vigentes. O perfil R provoca dívida e posterior perda. P/P ocioso não força bloqueio de escrita. A busca segue O(CR) no pior caso. A microfixture histórica da 004B encontrou 284/437/1.285 ns em média para R=0/52/512 em C=2. Falta medir a taxa sustentável e a inclinação de memória pós-GC em carga prolongada. A 005 preserva as estruturas de entrega e o protocolo.

Limites das métricas: a instrumentação mede fatos produzidos, confirmações de fatos destinados e exclusões reconhecidas, com dívida e perdas por motivo, mas ainda falta contabilizar cada destino ofertado e cada obrigação terminal não cumprida por contexto. A latência de oferta a recibo e os tempos de callback são relógios separados. Falta relacionar as duas medidas por página. Bytes do experimento são de aplicação, com prefixo e sem TCP/IP, e a leitura soma frames completos. Alocações do servidor abrangem owner/writers. As do gerador abrangem workers de clientes. O working set é uma amostra externa. Retenção pós-GC e atribuição por pico continuam abertas.

### Revisão e PMD

Revisão independente somente leitura com `sg_reviewer`. A revisão encontrou falso positivo com zero admissões entre 50 pedidos, janela de liberação dos pares físicos, correlação frágil de hits terminais e mistura de janelas de medição. Foram aplicados guardas de RESUME, teardown de reservas/pares, correlação por execução e identidade da vítima com relógios explícitos e campos separados por callback e janela. As rodadas P/P e N/R são classificadas pelo sinal observado, além do exit code.

A árvore local não contém o XML dos 269 alertas da 004B nem a instalação PMD 7.29 usada pela rodada histórica. A contagem e a descrição agregada foram recuperadas do relatório anterior. A classificação individual por arquivo, linha e regra permanece pendente por falta da lista original. Ordem de triagem aplicável ao XML original:

1. Concorrência e lifecycle. Publicação de peers, owner/watchdog, transições de contexto e validade dos recibos.
2. Recursos e integridade. Socket, lease, fila, memória retida, validação dos frames e limites de débito por observação.
3. Heurísticas de confinamento. Conferir thread/volatile/sincronização contra a propriedade real das estruturas.
4. Estilo e manutenibilidade. Priorizar somente quando obscurecer uma falha concreta.

## Reprodução

Na raiz do checkout, usando o cache já disponível. Os arquivos de saída devem ser novos.

```powershell
$cache = (Resolve-Path .maven-repository).Path
mvn -B -o -f server/pom.xml "-Dmaven.repo.local=$cache" -DskipTests test-compile
$env:JAVA_TOOL_OPTIONS = '-Djava.awt.headless=true -XX:ActiveProcessorCount=4'
New-Item -ItemType Directory -Force server/target/scale005 | Out-Null
java -cp server/target/classes com.projetok.multiplayer.ScalePlayerSimulator players=2 seed=42 warmup=0 seconds=12 hz=30 actions=5 behavior=BOW profiles=N/R delay=0 out=server/target/scale005/repro-nr.jsonl
```

Perfis individuais são separados por `/` e um único perfil vale para todos. `content=BASELINE|TRAVEL|DEATH` escolhe conteúdo efêmero. `behavior=TRAVEL` resolve os portais pelo conteúdo recebido pelo socket. `cycles=100 seconds=1 behavior=THUNDER` repete entrada/saída na mesma instância, aguardando liberação física entre os ciclos. Para retomar os soaks depois de resolver as falhas, use JVMs limpas, rodadas sequenciais, nomes únicos, `warmup=60 seconds=600` para as três repetições críticas e `warmup=60 seconds=1800` para o saudável.

Evidência de máquina em `server/target/scale005/`. A execução Maven `test-compile` usou `--release 17`. O wrapper de qualidade offline parou por falta de `maven-compiler-plugin:3.14.1` no cache selecionado. O Surefire do módulo também falhou com a classe `SurefireReportParameters` ausente no cache. A regressão dirigida foi recuperada com o JUnit Platform Launcher 1.11.4 do cache de usuário, restrito às classes TCP/SCALE, protocolo e servidor local. A rodada dirigida executou 195 casos, 194 passaram e um falhou com EOF na fixture TCP de respawn. A repetição com a instrumentação final também teve 194 de 195 casos aprovados, com falha por HP zero após a troca de observação na mesma fixture. A comparação da mesma fixture isolada em JVMs novas mostrou dois fracassos por HP permanecer zero em três rodadas do baseline e três em três rodadas do candidato. O teste considera o spawn livre a partir de um snapshot, enquanto a ação roda após a drenagem e o mundo revalida ocupação naquele instante. Essa diferença é uma hipótese para a asserção de HP. A causa do EOF da rodada completa permanece aberta. As propriedades de home, logs e tmp da JVM de teste apontaram para o diretório do ensaio. Os logs e a saída JSONL ficam fora do Git.

## Academy

`ScaleTcpClient` mostra delimitação de frames, timeout de leitura e recibo depois da aplicação. `ScaleConsumer` separa estado, eventos ordenados e terminais. `ScalePlayerSimulator` mostra confinamento por thread e barreira de início. `ScaleMetrics` e `ScaleWorkloadMain` separam agregação finita de coleta e mostram por que RTT, throughput e lag de agenda são medidas distintas.

Exercício para SpiritGate-Lab. Construir um servidor loopback de mensagens numeradas com dois leitores e um emissor por sessão. Implementar um cliente normal e outro que atrasa a aplicação. Medir tempo ida-volta, taxa de recibos e backlog. Entregar um JSON com duas janelas, identificar quando aparece dívida sem perda de ordem e demonstrar que fechar o leitor lento devolve seu recurso enquanto o normal continua. Usar protocolo próprio do exercício e um oráculo independente de sequência.


## Arquivos e rollback

`ScalePlayerSimulator.java` contém a CLI e os roteiros. `ScaleWorkloadMain.java` passa de suporte de teste para uma entrada explícita de laboratório. `ScaleTcpClient.java` fornece o modo de leitura sem aplicação e resolve os portais do conteúdo recebido. `ScaleTcpServer.java` e `ScaleMetrics.java` expõem a cadência experimental e as medições limitadas. Testes existentes continuam referenciando a mesma classe supervisora.

Encerrar o gerador e a JVM servidora e verificar `terminated=true`. Remover somente `ScalePlayerSimulator.java` e mover `ScaleWorkloadMain.java` de volta ao diretório de testes, restaurando ali seu conteúdo em `31eb1a51`. Reverter localmente os hunks desta etapa em `ScaleTcpServer.java`, `ScaleTcpClient.java` e `ScaleMetrics.java`. Preservar as evidências da 004B e os JSONL desta rodada. Os caminhos experimentais continuam isolados em loopback. As aplicações 6/7/8, gameplay, saves, assets, ORG-03/D33, persistência, launcher e distribuição não receberam alterações.
