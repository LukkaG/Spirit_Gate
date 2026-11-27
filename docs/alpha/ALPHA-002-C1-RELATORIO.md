# ALPHA-002-C1: pré-implantação do servidor dedicado

24/11/2026, America/Sao_Paulo. Recomendação: **NÃO APTO PARA ENSAIO REMOTO neste fechamento**. O servidor independente e o multiplayer TCP local funcionaram; faltam execução Linux, encerramento por SIGTERM nessa plataforma e aceite quantitativo B1.5. Esta recomendação pode ser reavaliada para um ensaio privado por túnel após essas verificações. Não autoriza exposição pública.

## Checkout e escopo

Branch `beco`, HEAD `11f4cbe5cc4586e0ea2744f97951c671941f2491` (também em `before/head.txt` nas evidências). O checkout já continha nove arquivos rastreados modificados e os componentes/documentos B não rastreados. Foram preservados; não houve commit, troca de branch, reset, clean ou publicação.

Foram lidos AGENTS, Plano Diretor original em `.task-checkpoints/CORUJAO-IX/TASK-223/user-directive.txt`, política de autonomia e relatórios finais B1.1 a B1.5 e B2/B3. O pedido C1 atual autoriza esta frente; restrições históricas de avaliação não foram usadas para desfazer as implementações B. Aplicadas as skills de servidor e verificação multiplayer, com revisão independente `sg_reviewer` e seleção de cobertura por `sg_test_strategist`. Também foram conferidos testes, sintaxe, documentação e texto dos artefatos novos.

Evidências novas: `.task-checkpoints/ALPHA-002-C1-20261124/`. `before/` guarda status, diff, HEAD, cópia do inicializador e hashes das fontes, testes, recursos e documentos envolvidos. O monitor consultado tem estado antigo e pendentes vazios; isso não comprova monitor ativo. Os seis TXT históricos foram inventariados, sem iniciar atendimento alheio à C1.

## Mudanças locais

| Arquivo | Resultado |
| --- | --- |
| `server/src/main/java/com/projetok/multiplayer/LocalSimulationServer.java` | Mantém o servidor/owner/transporte existentes. Acrescenta `--baseline-content`, que inicializa explicitamente `WorldContent.baseline()` e habilita as capacidades 6/7 já implementadas. A espera do processo observa encerramento/falha, em vez de manter uma JVM ociosa após falha do owner. |
| `server/src/test/java/com/projetok/multiplayer/DedicatedServerProcessTest.java` | Inicia outra JVM headless com dois clientes TCP 6/7; verifica bootstrap, movimento, Quatro Relâmpagos, sessão nova e término. Testa também falha sintética real do owner e propagação da causa pela espera dedicada. |
| `tools/server_quality/run_dedicated_smoke.py` | Compila com `javac --release 17`, empacota classes/recursos e executa smoke do JAR em diretório novo. Não instala ferramentas. Prepara também ensaio SIGTERM em POSIX. |
| `tools/server_quality/run_presentation_calibration.py` | Reconstrói referência B1.3 por hashes, inclusive fontes anteriores ao B2. Permite completar pares por opção diagnóstica mantendo falha do gate e retorno 2. Aplicação 8 requer `--include-application8`. |
| Este relatório | Consolida evidências, limitações, procedimento Ubuntu e rollback. |

O `main` anterior já era independente da GUI, mas `--combat` sozinho não inicializava revisões e não admitia aplicações 6/7. A nova opção escolhe somente o mundo sintético builtin, sem ler canal publicado, saves ou banco. Não equivale ao mundo expandido do launcher/World Studio.

Os caminhos antigos sem `--baseline-content` permanecem disponíveis. O construtor usado pelo inicializador mantém aplicação 8 desligada; não foi criada opção de ativação no CLI de produção. Os testes B que usam 8 o fazem pelos construtores/factories explicitamente opt-in já existentes.

Foi detectada uma limitação anterior: `enableRevisions` fixa recompensas sintéticas mesmo quando o construtor recebeu `DISABLED`. Para preservar gameplay nesta frente, a combinação nova `--baseline-content --no-synthetic-rewards` é recusada antes de iniciar. A política de recompensas não foi alterada.

## Evidências funcionais executadas

Java Temurin 17.0.20.1, Maven 3.10.0, Windows 10. Wrapper inspecionado, Maven offline, cópias isoladas com home/logs próprios. Não foram selecionados exportadores de imagens, ORG-03, D33 ou laboratórios de persistência.

| Rodada | Resultado | Alcance |
| --- | --- | --- |
| `regression-01` | 459 testes; zero falhas, erros ou ignorados | Os 454 casos B2/B3 reexecutados, três `Alpha002LightningTcpTest` e dois testes de processo dedicado. |
| `death-tcp-01` | 3 testes; zero falhas, erros ou ignorados | `AllyTargetSupportServerTest`: dois clientes reais, dano/cura, morte causada por cinco lobos da IA e revive autoritativo. |
| `legacy` | 18 frames idênticos byte a byte | GoldenWire histórico recompilado contra os codecs atuais e comparado com o golden anterior à B1.3. SHA-256 `671d06e41e9c64bd5a51a9b3992b3a6015de877b284619ed432796809d330595`. |
| `process-final` | 2 testes; zero falhas, erros ou ignorados | Revalidação do processo e espera de falha após o último ajuste no tratamento do hook de shutdown. Reexecução dos dois casos já incluídos nos 459; não somar. |
| `jar-smoke-final-02` | PASS_LOCAL_SMOKE | Compilação, JAR executável, startup headless, término temporizado e porta recusando conexão; wildcard público e combinação de recompensas recusados com retorno 1 e causa específica. |

As rodadas não são somadas com resultados históricos nem com reexecuções. `process-01` falhou na compilação do teste novo por uma variável chamada `java` que ocultava o pacote; corrigido. `process-02` passou dois testes. A revisão eliminou duas condições de corrida nos asserts: observar o HIT recebido pelo segundo cliente e aguardar o fechamento após a falha do owner. As correções passaram em `regression-01`.

`jar-smoke-01` passou antes do endurecimento dos oráculos. A primeira reexecução estrita, `jar-smoke-final`, ficou FAILED porque o timeout de 1 s venceu antes da recusa TCP do Windows. Uma sonda posterior na mesma porta recebeu `ConnectionRefusedError/10061` em 2,041 s (`closed-port-investigation.json`). A segunda reexecução usa timeout de 5 s, mas continua aceitando somente recusa explícita: timeout permanece falha. Não foi afrouxado o gate de desempenho nem aceito timeout como listener fechado.

O teste de processo conecta um cliente 7 e um cliente 6 simultaneamente; observa quatro HITs e terminal de `thunder_5`, desconecta o primeiro e conecta uma sessão nova, com outro ID e sem domínio herdado. `RpgReconnectIsolationTest` exercita adicionalmente `LocalClient.reconnect()` e rejeição de comandos da conexão encerrada. Nenhuma dessas evidências demonstra recuperação persistente de progresso.

`Alpha002LightningTcpTest` verifica duração de 32 ticks, corpo fixo, quatro impactos, movimento do observador e desconexão durante execução sem impactos tardios. Cancelamento por revisão e morte durante execução também têm cobertura determinística no engine/owner. Essa última morte usa injeção controlada; o ensaio TCP de morte por IA é uma cena separada e não prova morte durante a invulnerabilidade de Quatro Relâmpagos. A suíte de regressão do engine/catálogo exercita as demais técnicas, sem alteração de suas regras; não é homologação TCP individual das 40 habilidades.

Comandos principais, a partir da raiz:

```powershell
python -B tools/server_quality/run_quality.py --mode test --offline --tests Alpha002B12OwnerCaptureTest,Alpha002B1ExecutionStateTest,Alpha002LightningSessionTest,Alpha002LightningTest,LightningProjectionRendererTest,LocalServerTest,NetworkRobustnessTest,PresentationChannelTest,PresentationClientTest,PresentationConsumerTest,PresentationProtocolTest,PresentationTransportTest,ProtocolBoundaryTest,ProtocolTest,RpgReconnectIsolationTest,RpgSkillCatalogTest,RpgSkillEngineTest,ServerHandshakeDeadlineTest,SkillProtocolTest,SnapshotRefreshTest,Task177TimelineTest,Alpha002LightningTcpTest,DedicatedServerProcessTest --output .task-checkpoints/ALPHA-002-C1-20261124/regression-01
python -B tools/server_quality/run_quality.py --mode test --offline --tests AllyTargetSupportServerTest --output .task-checkpoints/ALPHA-002-C1-20261124/death-tcp-01
python -B tools/server_quality/run_quality.py --mode test --offline --tests DedicatedServerProcessTest --output .task-checkpoints/ALPHA-002-C1-20261124/process-final
python -B tools/server_quality/run_dedicated_smoke.py --output .task-checkpoints/ALPHA-002-C1-20261124/jar-smoke-final-02
```

São os comandos executados: para repetir, escolher outro destino, pois os runners recusam sobrescrever evidência. Os comandos exatos do golden estão em `legacy/summary.json`. Os XMLs e `summary.json` de cada rodada são a referência dos totais.

## B1.5: comparação e limites

Comparação concluída em `performance-final/summary.json`: três pares, cada processo com 10 s de aquecimento e 60 s medidos, 30 Hz, G1, heap 256/256 MiB, headless e mesma instrumentação nas cópias. Referência B1.3 reconstruída com 291 fontes e 49 recursos conferidos por hashes históricos; não é baseline anterior a toda a B1. O candidato inclui B1/B2/B3 e o inicializador C1. Nenhuma sonda foi adicionada ao runtime do checkout.

| Variante | Repetição | Tick/tarefa p99 (ms) | Lag p99 (ms) |
| --- | ---: | ---: | ---: |
| Referência B1.3, aplicação 7 | 1 | 0,6868 | 15,344239 |
| Candidato, aplicação 7 | 1 | 0,6648 | 15,629777 |
| Candidato, aplicação 7 | 2 | 0,6974 | 15,711028 |
| Referência B1.3, aplicação 7 | 2 | 0,6899 | 15,667452 |
| Referência B1.3, aplicação 7 | 3 | 0,7325 | 15,679135 |
| Candidato, aplicação 7 | 3 | 0,6824 | 15,534171 |
| Executor vazio, sem jogo ou sockets | 1 | 0,0159 | 15,772244 |

Cada rodada teve 1.800 amostras, sem overflow ou deadline inválido e sem três ciclos consecutivos com atraso acima de 33,33 ms. Os pares alternaram a ordem de execução em JVMs separadas. Não houve outras cargas de teste nossas durante as medições; o host Windows não é dedicado e as demais cargas do SO não foram controladas.

O custo envolve comandos, step, captura e oferta no owner. O lag é medido contra o deadline real de `ScheduledFuture` da invocação corrente. Os nove comparativos de custo p50/p95/p99 por par ficaram dentro da tolerância proposta `referência + max(10% da referência, 0,5 ms)`; detalhes em `performance-comparison.json`. Não foi calculado percentil agregado a partir de percentis resumidos. O p99 de custo ficou abaixo do limite absoluto proposto de 33,33 ms em todas as rodadas.

**Gate não atendido:** todas as rodadas excederam lag p99 de 3,33 ms. Pares e controle terminaram com `GATE_NOT_MET` e retorno 2. O modo `--diagnostic-complete-pairs` permitiu obter a comparação solicitada, sem converter violações em sucesso. O controle vazio reproduz lag semelhante com custo de tarefa muito menor; isso sustenta uma hipótese de limitação de agendamento Windows/JVM, sem isolar a causa nem provar desempenho Linux.

A carga N/N usou dois consumidores neutros e servidor na mesma JVM, mesma revisão `eb9dfbd885fabb552e2663bc1fd384f721f75f0e702522ec631442b97c31a35e`, cena sem inimigos, movimentação periódica e tentativas de cast respeitando energia/cooldown. As observações dos clientes incluem aquecimento; os quantis cobrem somente os 60 s medidos. Aplicação 8 permaneceu desligada e não foi medida nesta rodada. Não extrapolar estes números para combate intenso, consumidor parado, EDT, memória estável, rede física ou produção.

Comandos executados:

```powershell
python -B tools/server_quality/run_presentation_calibration.py --repetitions 3 --diagnostic-complete-pairs --prepare-only --output .task-checkpoints/ALPHA-002-C1-20261124/performance-final
python -B tools/server_quality/run_presentation_calibration.py --repetitions 3 --diagnostic-complete-pairs --resume-prepared --output .task-checkpoints/ALPHA-002-C1-20261124/performance-final
python -B tools/server_quality/run_presentation_calibration.py --scheduler-only --repetitions 1 --output .task-checkpoints/ALPHA-002-C1-20261124/scheduler-control
```

`performance/` inicial ficou apenas PREPARED. Seus checks de contrato do runner são sintéticos e não contam como medições/JUnit. Não houve flag de timer de alta resolução nem mudança de período, limites ou configuração de produção. B1.5 continua sem aceite quantitativo integral: faltam campanha 10/15/30 Hz nos demais perfis, aplicação 8, soaks, heap pós-GC e 100 ciclos de teardown.

## Operação e isolamento verificados

O listener padrão é `127.0.0.1:54557`; os ensaios usam porta efêmera `--port 0`. O processo anuncia a porta efetiva no stdout. O bind aceita loopback ou LAN privada expressamente autorizada; rejeita wildcard e endereço público. Não foi alterada essa política.

O limite atual é duas conexões, com owner único e readers/writers separados. A fila de comandos tem 64 entradas; filas de transporte continuam limitadas. Negociação tem prazo total de 2 s, leitura ociosa de 5 s, teto de 120 frames/s e duração de conexão de aproximadamente 30 minutos, verificada ao receber frames. Não foi ensaiada uma sessão de 30 minutos nesta C1.

O smoke usa heap inicial de 64 MiB e teto de 256 MiB; a calibração usa 256/256 MiB e G1. Esses valores delimitam os ensaios, sem comprovar dimensionamento de VPS. O JAR inclui classes e recursos do módulo; assets gráficos externos, contas e saves não são necessários para o baseline headless.

Stdout/stderr ficam nos logs de cada processo. `spiritgate.logs.dir` direciona os relatórios locais; `user.home` aponta para home descartável da rodada. Os logs de falhas sintéticas são esperados nos testes correspondentes. O servidor permanece experimental e sem autenticação de contas; nomes e IDs de sessão não são credenciais. Logs detalhados devem ficar restritos ao responsável pelo ensaio.

Término temporizado e remoção do listener foram executados no Windows. O hook existente fecha sockets e executor no encerramento da JVM. A integração POSIX/SIGTERM está preparada no script, mas precisa ser executada em Linux. Não há comprovação de drenagem durável ou persistência no shutdown.

## Linux isolado e procedimento Ubuntu

**Preparado, NÃO EXECUTADO em Linux.** Não há Docker/Podman no PATH; `wsl --status` retornou 50 e `wsl --list --quiet` retornou 1. Logs em `environment/`. Nenhuma distribuição, pacote ou VM foi instalada.

Pré-requisitos a serem disponibilizados pelo responsável: Ubuntu de teste com usuário sem privilégios, Java/JDK 17 (`java`, `javac`, `jar`) e Python 3.12 ou superior já instalados. Para testes JUnit, Maven e cache compatível também são necessários; não usar downloads implícitos. Confirmar `java -version` antes de executar. Não usar dados pessoais ou uma cópia com saves.

No checkout isolado Linux, executar:

```bash
java -version
python3 -B tools/server_quality/run_dedicated_smoke.py \
  --output .task-checkpoints/ALPHA-002-C1-linux-smoke-01
```

O script compila/empacota, registra hashes e comandos, inicia o JAR, testa término temporizado e recusas e, em POSIX, envia SIGTERM a um segundo processo. Espera saída 143 e listener fechado. Isso é smoke de processo, não teste de dois jogadores. Para repetir os dois clientes no Linux, executar o wrapper offline com `--tests DedicatedServerProcessTest,Alpha002LightningTcpTest,AllyTargetSupportServerTest,RpgReconnectIsolationTest` e outro `--output`. Não declarar sucesso se faltar cache ou houver falha.

O empacotamento usa `jar --create --file ... --main-class ... -C ...`, conforme a [documentação do JDK 17](https://docs.oracle.com/en/java/javase/17/docs/specs/man/jar.html). O artefato Windows validado está em `.task-checkpoints/ALPHA-002-C1-20261124/jar-smoke-final-02/spiritgate-c1-test.jar`, SHA-256 `812cc69ed630478a593fa8e016fefbb0676d3e8568a54046ed8a9fdadb2b7eef`. É um artefato local de teste, sem release ou distribuição autorizada. Novo empacotamento pode ter outro hash por timestamps; usar sempre seu próprio `.sha256`.

Somente após autorização específica para a VPS, transferir o JAR de teste e o arquivo `.sha256` gerados pelo smoke, usando o acesso SSH já fornecido pelo responsável. Não transferir o checkout pessoal, homes, logs, credenciais ou saves. Confirmar o hash no destino com `sha256sum -c spiritgate-c1-test.jar.sha256`.

Exemplo de instância em uma pasta nova, pertencente ao usuário de teste, com o JAR e checksum nessa pasta:

```bash
mkdir home logs &&
sha256sum -c spiritgate-c1-test.jar.sha256 &&
java -Xms64m -Xmx256m -XX:+UseG1GC \
  -Djava.awt.headless=true -Dfile.encoding=UTF-8 \
  -Duser.home="$PWD/home" -Dspiritgate.logs.dir="$PWD/logs" \
  -jar spiritgate-c1-test.jar \
  --baseline-content --synthetic-level 20 --bind 127.0.0.1 \
  --port 54557 --run-seconds 30 >server.log 2>&1
```

Remover `--run-seconds 30` somente para a sessão de teste acompanhada. Manter o processo em foreground ou supervisionado pelo operador; nenhum serviço systemd foi criado ou instalado nesta entrega. Nível 20 é a opção sintética existente de teste das habilidades, sem alterar desbloqueios ou saves reais.

Para um futuro ensaio privado, cada uma das duas máquinas cliente pode encaminhar uma porta local ao listener da VPS:

```bash
ssh -N -o ExitOnForwardFailure=yes \
  -L 127.0.0.1:54557:127.0.0.1:54557 usuario@host-autorizado
```

O encaminhamento `-L` cria o acesso TCP através do canal SSH, conforme o [manual OpenSSH](https://man.openbsd.org/ssh.1). O serviço SSH e suas permissões devem ser previamente administrados pelo responsável, seguindo a [documentação Ubuntu](https://ubuntu.com/server/docs/how-to/security/openssh-server/). O exemplo não abre a porta pública do jogo. Exigir porta local livre em cada cliente e verificar o fingerprint SSH pelo procedimento do responsável.

Os clientes de ensaio devem usar o mesmo build e as aplicações 6/7 apontadas para `127.0.0.1:54557`, pelo túnel. As factories headless `LocalClient.gameplay` e `LocalClient.skillGame` foram testadas; o `main` legado de `RpgNetworkClientLauncher` não é uma nova entrada de CLI para personagem 6/7. Homologar separadamente a entrada gráfica já existente antes de prometer acesso visual completo pela VPS. Não ativar 8 para contornar essa pendência.

Critérios do ensaio futuro: registrar SO/JDK/hash, dois IDs distintos, revisão comum, movimento visto pelo observador, quatro impactos/terminal, cancelamento e morte sem efeitos residuais, desconexão e nova sessão, ausência de falha do owner, encerramento e porta liberada. Guardar logs e repetir calibração no Linux. Não tratar JUnit em uma máquina como homologação de dois PCs ou rede Radmin.

## Pendências para reavaliar o ensaio remoto

1. Executar smoke e dois clientes em Linux isolado, incluindo SIGTERM. O ambiente atual não forneceu Linux utilizável.
2. Resolver ou qualificar o atraso de agenda e concluir o aceite B1.5, sem alterar limites para aprovar a suíte. A comparação C1 curta foi concluída; campanha T30 completa, demais perfis, aplicação 8, soaks, heap pós-GC e 100 ciclos de teardown continuam pendentes.
3. Homologar duas máquinas/entrada gráfica e latência pelo túnel autorizado; não executados nesta sessão.
4. Definir o conteúdo de um ensaio remoto: esta entrega usa baseline sintético e recompensas sintéticas existentes. Mundo publicado e recompensas desativadas exigem avaliação própria.

A ausência de autenticação e a restrição de bind impedem recomendar serviço público. O caminho proposto para ensaio privado mantém loopback e SSH, sem alterar autenticação, protocolo ou infraestrutura. Não foi feita estimativa de plano pago ou contratação de VPS.

## Revisão, preservação e reversão

Revisão independente inicial identificou os dois problemas de inicialização/supervisão. A revisão final não identificou P0/P1 nos hunks Java, teste, runner de calibração ou procedimento Ubuntu. As corridas de teste e os dois P2 dos oráculos do smoke foram corrigidos. O teste de falha comprova a causa propagada pela espera dedicada; não injeta falha no processo CLI para provar seu código de saída nessa trajetória.

PMD 7.29.0, com ruleset do projeto e escopo `LocalSimulationServer.java`: 47 alertas, zero erros de análise/configuração, retorno 4 por alertas (`pmd/`). Não foi declarado lint limpo. A triagem dos trechos C1 inclui threads explícitas de uma aplicação standalone, a sintaxe preexistente do parser e a captura estreita de `IllegalStateException` ao remover um hook durante shutdown já iniciado. Essa exceção esperada não é usada para ocultar falhas do mundo. Parsing dos scripts e `git diff --check` passaram. A conferência de 688 arquivos preexistentes encontrou somente alterações no inicializador e no runner de calibração, sem remoções (`preservation.json`); os três arquivos novos C1 estão enumerados no manifesto. A revisão final também vinculou a inicialização Ubuntu ao sucesso do checksum.

Nenhuma regra das 40 habilidades, codec legado, save, banco, asset, manifest, launcher ou fluxo de publicação foi editado nesta frente. As imagens em memória dos testes B2/B3 não foram exportadas. Não houve acesso a servidor externo, abertura de porta pública, instalação, commit, push ou release.

Rollback local: encerrar somente os processos desta rodada; comparar `LocalSimulationServer.java` com `before/LocalSimulationServer.java` e retirar apenas os hunks C1 do inicializador/espera, preservando B1.4 e quaisquer alterações posteriores. O patch está em `c1-server.patch`. Para o runner, comparar com `before/run_presentation_calibration.py`, cuja cópia anterior foi recuperada e conferida byte a byte pelo SHA-256 do inventário inicial. Retirar `DedicatedServerProcessTest.java`, `run_dedicated_smoke.py` e os deltas C1 do runner somente se não houver trabalho posterior dependente. Preservar as evidências e os arquivos B anteriores; não restaurar o arquivo inteiro a partir de HEAD.

Rollback do ensaio Ubuntu futuro: interromper clientes e túneis, enviar SIGTERM ao PID específico do processo de teste, aguardar término e confirmar listener fechado. Guardar logs/checksum, iniciar o JAR de teste anterior em outra pasta se houver baseline aprovado. Não existe progresso persistente a recuperar por este procedimento. Não apagar pastas ou serviços compartilhados.

Próximo passo sugerido: executar o smoke Linux isolado preparado aqui e repetir a calibração nesse ambiente, antes de autorizar qualquer implantação remota.
