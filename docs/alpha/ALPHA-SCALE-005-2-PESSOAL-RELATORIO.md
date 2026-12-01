# ALPHA-SCALE-005.2 — Recuperação local e homologação no computador pessoal

30/11/2026 · SERVER · CRÍTICO · AGENT-OPT-002.

**NÃO APTO PARA SCALE-006 EXPERIMENTAL.** A recuperação permite executar os testes independentes em JVM17. A referência histórica 005.1 não foi recuperada com proveniência suficiente para aprovar a comparação relativa. A matriz comparativa e a campanha prolongada permanecem pendentes.

## Estado e proveniência

Checkout inicialmente limpo, branch `beco`, HEAD `60312c0caa173738f3a015095443185569b9ef5b`. A base `31eb1a514640a752a7116db5d67b566fed11d639` existe e é ancestral direto. As referências remotas locais `origin/beco` e `origin/HEAD` apontam para o HEAD atual; não houve fetch ou contato remoto.

O histórico de `ScaleTcpServer` contém a base e o commit atual. A base ainda atribui IDs no acceptor e não contém a seleção `snapshotHz`: é anterior às correções 005.1. O commit atual reúne as mudanças posteriores. A inspeção de 1.183 blobs inacessíveis pelas referências não encontrou outra versão de `ScaleTcpServer`; o único commit inacessível encontrado é de 19/11 e não contém esse arquivo. Não foi possível identificar um estado intermediário 005.1 sem inferir ou desfazer seletivamente alterações cumulativas.

O pacote original, seus hashes, o overlay 005.1 e a lista histórica `tests-final-directed.txt` estão indisponíveis. Nenhum patch de transferência foi aplicado. A revisão localizada confirmou nos fontes atuais os recortes de admissão, rotação/respawn durante DRAIN, reofertas, obrigações no teardown, traces contextuais e preservação de stack descritos nos relatórios 005/005.1/005.2. Presença de código não comprova os testes históricos.

Evidências novas: [pessoal-20261130-01](../../.task-checkpoints/ALPHA-SCALE-005-2/pessoal-20261130-01/). Os artefatos são **RECONSTRUCTED_LOCALLY**:

| Componente | Recuperação e limite |
|---|---|
| Candidato | Snapshot Git de `60312c0c`, fontes e testes extraídos em cópia isolada; bytecode recompilado com JVM17, major 61. |
| Base anterior | Snapshot isolado de `31eb1a51`, identificado como `base-pre0051`; não usado como comparador 005.1. |
| B1.3/B1.4/B2 | 291/291 fontes B1.3 recuperados com SHA256 correspondente ao inventário B1.4, usando checkpoints locais. `historical-recovery.json` registra a origem de cada arquivo. |
| Launcher e seleção | Launcher novo e `tests-local-directed.txt`, seleção nova de 24 classes por contrato. Não reproduzem a identidade da lista histórica de 235 testes. |
| Classpaths | Candidato, testes, oito jars JUnit de versões fixadas e overlay comum do driver recuperados; caminhos e hashes registrados. Classpath histórico 005.1 permanece ausente. |
| Manifestos | `reconstruction-manifest.json`, `frozen-artifacts.json` e `SHA256SUMS` contêm hashes novos; não são os hashes do pacote perdido. |

## Ambiente e testes novos

Ubuntu 26.04.1 em WSL2, kernel `6.18.58.1-microsoft-standard-WSL2`, Temurin Linux **17.0.21.1+2**, `javac 17.0.21.1`, Maven **3.10.0** e Python **3.14.4**. Foram reutilizados JDK e cache C1.1 existentes. O cache contém os jars necessários; não houve instalação ou download. O XML PMD histórico não foi localizado na evidência SCALE-004B consultada.

| Verificação | Resultado |
|---|---|
| Scheduler vazio, três processos | **PASS**: 1.800 ciclos por processo; lag p99 0,213/0,168/0,172 ms, zero sequências de três atrasos acima de um tick. Agregado de 5.400 amostras: lag p99 0,200 ms. |
| Maven offline, cópia isolada | **BUILD SUCCESS**: 321 fontes de produção e 342 de teste, `--release 17`. |
| Regressão dirigida final | **264/264**, zero falhas, abortos ou skips; Launcher/Platform 1.11.4, Jupiter 5.11.4, OpenTest4J 1.3.0 e API Guardian 1.1.2. Inclui watchdog de escrita bloqueada, respawn/DRAIN, reofertas, lifecycle, mailboxes e codecs. |
| Trace funcional separado | **PASS**: quatro páginas de eventos e duas obrigações terminais correlacionadas nos quatro estágios; zero perdas, erros de peer e teardown completo. |
| Cem ciclos | **PASS funcional**: 100 ciclos, 200 participantes distintos, 200 terminais completos de quatro impactos, 800 impactos e 200 recibos terminais; zero erros de peer, perdas, timeout de escrita ou obrigações terminais não cumpridas. |

As 100 amostras de quiescência e o STOP zeraram participantes, observações, sockets/pares/reservas SCALE, negociações, slots, backlog e dívida terminal. Nas dez primeiras e nas dez últimas amostras houve nove threads e 14 descritores do processo; esses valores permaneceram constantes nas 100 amostras. O STOP informou seis threads, 13 descritores e `terminated=true`. Isso comprova a devolução dos recursos lógicos observados e estabilidade das contagens. A conferência por descritor de socket e de threads após cinco segundos de quiescência na JVM viva continua **INCONCLUSIVA**.

Memória pós-GC: oito pontos naturais G1 Young/Normal foram preservados com ID, uptime, regime e heap. Houve somente um ponto em cada borda de dez ciclos; o ensaio não delimita estabilização. O gate de crescimento ≤1 MiB/inclinação ≤64 KiB/min e o de heap retido no teardown permanecem **INCONCLUSIVOS**. `cycle-analysis.json` não converte os cálculos exploratórios em aprovação. Esta rodada curta de ciclos não substitui os soaks de dez e trinta minutos.

Uma primeira execução também aprovou 264 testes, mas incluía versões antigas do cache no classpath. A seleção foi repetida com versões fixadas; os totais não são somados. Uma edição do script em execução interrompeu seu encadeamento após o primeiro JUnit. A retomada usou scripts separados, preservou os logs e não repetiu o build.

O transporte permaneceu opt-in, loopback, **C=2**, aplicação 9/schema 1/revisão 2, mantendo os contratos 6/7/8. Algumas fixtures existentes exercitam capacidades maiores exclusivamente em memória, como já distinguido no relatório operacional; não houve expansão da capacidade TCP. O trace ficou ligado apenas no recorte funcional, desligado nos ciclos. Não houve JFR ou profiler durante os ensaios.

Comandos executados, a partir da raiz, com os scripts na pasta de evidências:

```powershell
wsl -d Ubuntu -- bash .task-checkpoints/ALPHA-SCALE-005-2/pessoal-20261130-01/check-environment.sh
python -B .task-checkpoints/ALPHA-SCALE-005-2/pessoal-20261130-01/recover.py
python -B .task-checkpoints/ALPHA-SCALE-005-2/pessoal-20261130-01/recover-history.py
wsl -d Ubuntu -- bash .task-checkpoints/ALPHA-SCALE-005-2/pessoal-20261130-01/run-independent.sh
wsl -d Ubuntu -- bash .task-checkpoints/ALPHA-SCALE-005-2/pessoal-20261130-01/run-pinned-regression.sh
wsl -d Ubuntu -- bash .task-checkpoints/ALPHA-SCALE-005-2/pessoal-20261130-01/run-trace-cycles.sh
```

São comandos da rodada preservada; saídas futuras precisam de novos destinos. O Maven executado pelo script usa `-B -o -f <cópia>/server/pom.xml -Dmaven.repo.local=<cache-C1.1> -DskipTests test-compile`. O Launcher roda a partir do módulo `server`, com home, temporários e logs isolados. Os modos `trace` e `cycles` usam o runner existente `tools/server_quality/run_scale005_2.py`.

## Gates pendentes e proposta para aprovação

B1.5/C1.1: o controle do scheduler passou e os fontes B1.3 foram recuperados. O preflight encontrou três PNGs de UI adicionais nos recursos atuais, sem recursos históricos ausentes ou modificados. O runner exige igualdade exata dos recursos compartilhados; sua montagem precisa ser reconciliada em cópia isolada antes da matriz, preservando os assets aprovados.

SCALE: não foram executados `diagnostic` comparativo nem `campaign`, pois falta o comparador 005.1 verificável. A revisão independente também identificou três cuidados no runner existente: `diagnostic` pode retornar zero com comparações falsas/inconclusivas; um overlay vazio pode carregar classes candidatas pelo fallback do classpath; não há agregação dos histogramas das três repetições. Esses recortes exigem validação explícita antes de qualquer aceite, sem alterar os limites.

**Proposta, ainda não aprovada:** adotar o snapshot recompilado e congelado `SCALE-005.2-LOCAL/60312c0c` como nova baseline para comparações futuras. A cópia está em `reconstructed/baseline-proposed-60312c0c`, com hashes e aprovação marcada como falsa. Preservar todos os critérios absolutos e o orçamento relativo de custo `+max(10%, 0,5 ms)` para alterações posteriores. Medir uma cópia contra si mesma é controle, não prova de ausência de regressão perante 005.1 e não autoriza promoção. A substituição do comparador perdido requer decisão humana expressa.

Nenhum fonte de produção, protocolo, gameplay, asset, persistência, ORG-03/D33 ou configuração global foi alterado. Não houve instalação, infraestrutura externa, commit, push, reset ou clean. A reversão é localizada: retirar este relatório e os artefatos exclusivos desta retomada, preservando os checkpoints anteriores.
