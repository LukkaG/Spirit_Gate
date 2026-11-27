# ALPHA-002-C1.1: Linux e aceite de desempenho

24/11/2026, America/Sao_Paulo. Pacote ALPHA-INFRA-PACK-001. **NÃO APTO PARA ENSAIO REMOTO PRIVADO.** Smoke Windows e smoke Ubuntu/WSL2 passaram, incluindo SIGTERM no Ubuntu. A campanha integral B1.5 permanece pendente.

## Escopo, autorização e estado inicial

Plano recebido nesta sessão, preservado integralmente em `.task-checkpoints/ALPHA-INFRA-PACK-001-20261124/user-directive.txt`. Lidos AGENTS, política de autonomia, Plano Diretor histórico, relatórios B1.1–B1.5, B2/B3 e C1. As autorizações específicas posteriores registradas nesses relatórios prevalecem sobre a memória histórica de B1.1 apenas avaliativa; nenhum contrato B foi reimplementado ou desfeito.

Branch `beco`, HEAD `11f4cbe5cc4586e0ea2744f97951c671941f2491`. Nove arquivos rastreados já modificados, com fontes/testes/documentos B/C não rastreados. `before/` guarda status, branch, HEAD, diff e hashes de fontes, recursos, testes, ferramentas e documentos do recorte. O inventário não abrange todo dado pessoal ou arquivo ignorado. Evidências históricas foram preservadas.

Monitor consultado em `logs/monitor/status.json`: registro antigo, pendentes vazios; isso não comprova monitor ativo. Seis TXT históricos inventariados, sem iniciar atendimento fora deste pacote. Maven e testes foram inspecionados antes da execução: sem exportadores, ORG-03, D33 ou laboratórios de persistência.

## Ambiente e instalação autorizada de WSL

`environment.json`: Windows 10 build 19045, JDK Temurin 17.0.20.1, Python 3.14.5, Maven existente. Docker, Podman, VirtualBox CLI e Multipass ausentes do PATH; isso não prova ausência de toda VM no computador. A consulta inicial WSL retornou 50 em `--status` e 1 em `--list --quiet`, sem Linux operacional demonstrado.

O responsável respondeu nesta conversa: **“Autorizo instalar Ubuntu no WSL2, se tecnicamente disponível”**. Essa autorização específica cobre a tentativa de instalação; não autoriza Cloudflare, publicação ou recursos pagos.

Executado:

```powershell
wsl --install --distribution Ubuntu --no-launch
```

O capturador usou timeout de 45 segundos, insuficiente para concluir a instalação. O stdout confirmou instalação de “Plataforma de Máquina Virtual” e “Subsistema do Windows para Linux”; a confirmação do pacote Ubuntu não chegou. O timeout encerrou o processo acompanhado, mas foram observados processos WSL remanescentes. Não foram encerrados à força nem houve segunda instalação concorrente. `wsl-install.json` conserva comando, saída parcial e estado `TIMEOUT_INCONCLUSIVE`; não é instalação concluída.

Consulta posterior em `wsl-after-install.json`: `wsl --status` e `wsl --list --verbose` retornam `4294967295`, erro `Wsl/WSL_E_WSL_OPTIONAL_COMPONENT_REQUIRED`, com indicação de que reiniciar pode ser necessário. O registro Windows `Component Based Servicing/RebootPending` está presente. Isso sustenta a necessidade de finalizar a ativação e reavaliar após reboot, sem provar que todo o bloqueio já foi resolvido. Nenhuma reinicialização foi executada. A sessão PowerShell não possui token de administrador; não houve alteração de permissões do Codex.

O checkpoint anterior indicou reiniciar o Windows e consultar `wsl --status` e `wsl --list --verbose`. O responsável informou que concluiu a intervenção. [Instalação oficial Microsoft](https://learn.microsoft.com/en-us/windows/wsl/install), [comandos WSL](https://learn.microsoft.com/en-us/windows/wsl/basic-commands).

Antes dos ensaios, verificar dentro do Linux `uname -a`, `java -version`, `javac -version`, `jar --version`, `python3 --version` e `mvn -version`. JDK 17, Python 3.12+ e Maven/cache offline ainda não foram verificados no Ubuntu. A autorização recebida não foi usada para instalar ferramentas adicionais. Se faltarem, apresentar a lista concreta de pacotes necessários antes da instalação. WSL2 não equivale a VPS dedicada nem garante equivalência de scheduler com Linux nativo.

## Retomada após a reinicialização

`wsl --list --verbose` confirmou Ubuntu em execução na versão 2. A sondagem dentro da distribuição confirmou Ubuntu 26.04.1 LTS, kernel Linux `6.18.40.1-microsoft-standard-WSL2`, arquitetura `x86_64`, usuário sem privilégios e Python 3.14.4. O indicador de reinicialização pendente consultado no Windows passou a ausente. As saídas estão em `wsl-after-reboot.json`.

Na sondagem inicial, `java`, `javac` e `jar` estavam ausentes no Ubuntu. O script POSIX `mvn` da distribuição Maven existente no Windows declarou falta de `JAVA_HOME`.

Após autorização do responsável para instalar as dependências necessárias, foi extraído o Eclipse Temurin 17.0.21.1+2 para Linux x86_64 em `jdk-linux/` dentro do checkpoint. O checksum SHA-256 do fornecedor foi conferido antes da extração. O ambiente de cada execução define `JAVA_HOME` e `PATH` localmente, sem `sudo`.

Com esse JDK, `python3 -B tools/server_quality/run_dedicated_smoke.py --output .task-checkpoints/ALPHA-INFRA-PACK-001-20261124/jar-smoke-wsl-01` retornou `PASS_LOCAL_SMOKE`. O JAR compilou, iniciou em loopback e encerrou no limite temporizado. No segundo processo, SIGTERM retornou 143 e a tentativa de conexão ao listener recebeu recusa explícita. O SHA-256 do JAR Linux é `e1bccae62c25f68db26cdf6b4bc713c1313d5674d065e2b8fa6d4365798a2459`.

O Maven 3.10.0 rodou no Ubuntu com esse JDK e uma cópia isolada do cache existente. `python3 -B tools/server_quality/run_quality.py --mode test --offline --tests DedicatedServerProcessTest,Alpha002LightningTcpTest,AllyTargetSupportServerTest,RpgReconnectIsolationTest,PresentationChannelTest,PresentationTransportTest --output .task-checkpoints/ALPHA-INFRA-PACK-001-20261124/focused-wsl-01` passou **23 testes**, com zero falhas, erros ou ignorados. A seleção inclui dois clientes TCP 6/7 em processo separado, falha do owner, isolamento/reconexão, morte e revive e transporte opt-in 8. Os 23 são o total Linux desta rodada. Os 665 arquivos preexistentes do recorte `server/src` e `tools/server_quality` conservaram seus hashes.

O gerador `GoldenWire.java` da C1 foi recompilado no Ubuntu contra o JAR desta rodada. Os **18 frames 6/7** coincidiram byte a byte com a referência da C1. A comparação decodificou os arquivos hexadecimais em bytes, pois o separador de linhas varia por plataforma. Evidência em `legacy-wsl-01/summary.json`.

## Verificações novas executadas

Destino exclusivo `.task-checkpoints/ALPHA-INFRA-PACK-001-20261124/`. Comandos da raiz:

```powershell
python -B tools/server_quality/run_quality.py --mode test --offline --tests DedicatedServerProcessTest,Alpha002LightningTcpTest,RpgReconnectIsolationTest,PresentationChannelTest,PresentationTransportTest --output .task-checkpoints/ALPHA-INFRA-PACK-001-20261124/focused-01
python -B tools/server_quality/run_dedicated_smoke.py --output .task-checkpoints/ALPHA-INFRA-PACK-001-20261124/jar-smoke-01
```

| Evidência | Resultado | Alcance |
| --- | --- | --- |
| `focused-01/summary.json` e XMLs | **20 testes, zero falhas/erros/ignorados; exit 0** | Processo headless, dois clientes 6/7, quatro impactos, isolamento/reconexão, falha do owner, canal/ACK e transporte opt-in 8. |
| `jar-smoke-01/summary.json` | **PASS_LOCAL_SMOKE** no Windows | Compilação release 17, JAR, startup baseline, aplicação 8 desligada, término temporizado e recusa TCP após término. Wildcard e combinação de recompensas recusados pelas causas esperadas. |
| SIGTERM | **NOT_TESTED_WINDOWS** | Nenhuma evidência Linux produzida. |

SHA-256 do JAR desta rodada: `d1744a129a5890d51910a7ea1b1feba297c4bd5352f7c07c1fc2f189354153f3`. Artefato de teste local; não distribuído. O checksum está ao lado do JAR. Reempacotamento pode mudar o hash por timestamps.

Não somar os 20 aos 459 históricos da C1 ou às reexecuções B. Não houve nova comparação golden nesta rodada: os 18 frames preservados são evidência histórica C1, referenciada em seu relatório. Nenhum arquivo de protocolo/runtime foi modificado neste pacote.

## Campanha B1.5: contrato e lacunas verificadas

Referência: seção 5 de `ALPHA-002-B1-ADENDO-FECHAMENTO.md`. Variantes: B1.3/app7, candidato/app7 e candidato/app8 explicitamente opt-in. Cadências **de snapshots** 10/15/30 Hz, mantendo owner 30 Hz. Perfis: N normal/aplicação e ACK imediato; L leitura/aplicação 2 Hz com ACK cumulativo; P sem leitura/aplicação; R lê normalmente, aplicação/ACK parados. Combinações N/N, N/L, N/P, L/L, P/P e N/R.

Cada célula exige três processos independentes, 10 s de aquecimento e 60 s medidos. A matriz tem 162 rodadas e mínimo de 189 minutos, além de compilação, soaks e teardown. Alternar ordem das variantes sem cargas de medição concorrentes. Agregar amostras, nunca percentis resumidos. Soaks críticos 30 Hz N/P e P/P: 60 s de aquecimento e 10 minutos medidos conforme contrato. Teardown: 100 ciclos sequenciais de dois peers/cast, comparando dez primeiros e dez últimos após estabilização.

| Gate do contrato | Requisito preservado |
| --- | --- |
| Tick | candidato ≤ referência + max(10%, 0,5 ms), p99 < 33,33 ms |
| Agenda | lag p99 ≤ 3,33 ms; nenhuma sequência de três ciclos acima de 33,33 ms |
| Captura | por peer p95 ≤ 0,5 ms e p99 ≤ 1 ms; soma p99 dos dois ≤ 2 ms/ciclo |
| Codec | p99 ≤ 2 ms/lote/peer; separar write/flush |
| Memória | crescimento pós-GC ≤ 1 MiB e inclinação ≤ 64 KiB/min; GC incomparável é inconclusivo |
| Teardown | zero contexto/slot/descritor do socket fechado; nenhuma thread nova persistente após ≤ 5 s; heap retido ≤ 1 MiB com GC comparável |

Os demais tetos de filas/ledger e retenção continuam exatamente os do contrato, sem ampliação. CPU, RSS, heap pré/pós-GC, pausas, TPS, transporte, erros e desconexões exigem coleta própria.

`run_presentation_calibration.py` implementava somente calibração neutra a 30 Hz, com 10 s de aquecimento, 60 s de medição e quantis de tick e atraso. Em 25/11/2026, o runner passou a aceitar `--snapshot-hz 10|15|30`, com 30 Hz por padrão. Essa opção usa a configuração existente na JVM isolada, mantendo o owner em 30 Hz. `PresentationLoadProbe` e `PresentationCalibration` agora exportam um CSV de amostras por processo depois do encerramento do executor. O runner calcula `aggregateByVariant` a partir dessas amostras, separadas por versão e aplicação. A retomada exige preparação feita com o formato novo.

O runner oferece N/N, N/R, N/P, P/P, N/L e L/L com dois consumidores sintéticos. `PresentationCalibration.Peer` limita ACK a um intervalo de 34 ms e a 30 Hz pode confirmar aproximadamente a cada dois cortes. O perfil N contratual exige ACK imediato. Os ensaios prolongados, os 100 ciclos e as demais métricas ainda precisam de implementação.

As medições C1 históricas mostraram custo p99 abaixo de 1 ms e lag próximo de 15 ms também no executor vazio. Isso separa indício de agendamento do custo computacional, sem provar causa específica do Windows/JVM nem desempenho Linux. O scheduler, período e gates não foram alterados. Não foi repetido benchmark durante instalação de componentes do SO: a carga do instalador contaminaria a comparação. A calibração histórica permanece reprovada no gate de lag; nenhuma aprovação nova foi inferida.

No Ubuntu/WSL2, o executor vazio foi medido a 30 Hz com 10 s de aquecimento e 60 s de coleta. As 1.800 amostras registraram lag p99 de **0,209 ms**, custo p99 de **0,009 ms** e zero ciclos com atraso acima de 33,33 ms. A rodada local passou os limites da calibração. O JSON está em `scheduler-wsl-01/summary.json`. O runner foi preparado com `--scheduler-only --repetitions 1 --prepare-only` e executado com os mesmos argumentos e `--resume-prepared` em lugar de `--prepare-only`. A mudança de plataforma e versão do JDK impede atribuir a diferença histórica a uma causa única.

A calibração TCP no Ubuntu/WSL2 usou `--repetitions 1 --include-application8 --diagnostic-complete-pairs`, com pasta `calibration-wsl-nn30-01`. Cada variante executou 10 s de aquecimento e 60 s de coleta com dois clientes, registrando 1.800 ciclos válidos. O runner recompilou a referência B1.3 a partir do inventário histórico.

| Variante | Tick p50 (ms) | Tick p95 (ms) | Tick p99 (ms) | Lag p99 (ms) |
| --- | ---: | ---: | ---: | ---: |
| Referência B1.3, aplicação 7 | 0,353 | 0,662 | 0,833 | 0,188 |
| Candidato, aplicação 7 | 0,371 | 0,666 | 0,851 | 0,221 |
| Candidato, aplicação 8 opt-in | 0,326 | 0,613 | 0,804 | 0,171 |

As três variantes passaram os limites da calibração. Os quantis do candidato também ficaram dentro da tolerância relativa para a repetição medida. O resumo registra `CALIBRATION_ONLY_COMPLETE`. Para o aceite B1.5, ainda faltam instrumentar as métricas contratuais e executar a matriz de perfis, repetições, soaks e teardown.

Em 25/11, `python3 -B tools/server_quality/run_presentation_calibration.py --snapshot-hz 10 --repetitions 1 --include-application8 --diagnostic-complete-pairs --output .task-checkpoints/ALPHA-INFRA-PACK-001-20261124/calibration-wsl-nn10-01` validou o runner alterado no Ubuntu. Cada variante produziu 1.800 amostras e cada peer recebeu entre 701 e 705 snapshots, incluindo o aquecimento. Os quantis p99 de cada CSV coincidiram com os respectivos resumos. O teste sintético da agregação também verificou duas repetições da mesma variante, separação entre aplicações e rejeição de contagem divergente.

| Variante a 10 Hz | Tick p99 (ms) | Lag p99 (ms) |
| --- | ---: | ---: |
| Referência B1.3, aplicação 7 | 0,884 | 0,173 |
| Candidato, aplicação 7 | 0,880 | 0,171 |
| Candidato, aplicação 8 opt-in | 1,254 | 0,403 |

As três variantes passaram a calibração.

### 15 Hz com leitura ativa e aplicação pausada

`--profile NR` mantém o segundo cliente lendo e remontando cortes no TCP. Ele pausa a aplicação dos cortes e o envio de ACKs durante a carga, enquanto o primeiro cliente segue no modo neutro. Os contadores da rodada incluem aquecimento. A aplicação 7 não usa ACK de apresentação.

A primeira preparação N/N a 15 Hz foi interrompida antes de medir porque a referência e o candidato receberam versões diferentes do harness durante a edição. O runner agora lê os arquivos Java do harness uma vez e usa os mesmos bytes em todas as compilações. Os hashes das cópias foram conferidos na rodada seguinte.

No Ubuntu, `python3 -B tools/server_quality/run_presentation_calibration.py --profile NR --snapshot-hz 15 --repetitions 1 --include-application8 --diagnostic-complete-pairs --output .task-checkpoints/ALPHA-INFRA-PACK-001-20261124/calibration-wsl-nr15-01` retornou `CALIBRATION_ONLY_COMPLETE`. O owner registrou 1.800 amostras por variante. O segundo cliente recebeu entre 1.051 e 1.053 snapshots em 70 segundos e registrou zero aplicações e zero ACKs.

| Variante N/R a 15 Hz | Tick p99 (ms) | Lag p99 (ms) |
| --- | ---: | ---: |
| Referência B1.3, aplicação 7 | 0,822 | 0,182 |
| Candidato, aplicação 7 | 1,081 | 0,179 |
| Candidato, aplicação 8 opt-in | 1,084 | 0,574 |

Na aplicação 8, o primeiro cliente enviou 1.050 ACKs e o segundo recebeu 1.021 cortes com motivo `LEDGER` e flag `ACK_INELIGIBLE`. Esses cortes demonstram que o protocolo sinalizou saturação enquanto a leitura continuava. A medição direta da ocupação e do heap do ledger permanece pendente. A rodada cobre uma repetição de N/R a 15 Hz. Para reverter esta etapa, retirar apenas o perfil N/R, seus contadores e a alteração de preparação do harness. Preservar as evidências e o trabalho anterior.

### Clientes sem leitura a 30 Hz

O modo P do harness completa o bootstrap até `RESUME` e não inicia uma thread de leitura. Mantém o envio dos comandos sintéticos durante a carga, inclusive o movimento periódico que evita o timeout de entrada ociosa. A validação exige duas sessões ativas, progresso do owner e zero leituras, aplicações e ACKs após o bootstrap para cada consumidor P. O consumidor N continua sujeito à prova de frescor e, na aplicação 8, à observação de cortes ativos e recibos normais. A revisão estática de `sg_reviewer` não encontrou bug funcional no delta.

No Ubuntu/WSL2, `python3 -B tools/server_quality/run_presentation_calibration.py --profile NP --snapshot-hz 30 --repetitions 1 --include-application8 --diagnostic-complete-pairs --output .task-checkpoints/ALPHA-INFRA-PACK-001-20261124/calibration-wsl-np30-01` retornou `CALIBRATION_ONLY_COMPLETE`. Cada variante coletou 1.800 ciclos. O cliente N recebeu 2.106 snapshots por variante contando o aquecimento. Na aplicação 8, ele também registrou 20 observações de recibo normal. O cliente P leu zero snapshots em todas as variantes.

| Variante N/P a 30 Hz | Tick p99 (ms) | Lag p99 (ms) |
| --- | ---: | ---: |
| Referência B1.3, aplicação 7 | 0,529 | 0,291 |
| Candidato, aplicação 7 | 0,427 | 0,321 |
| Candidato, aplicação 8 opt-in | 0,523 | 0,306 |

P/P foi verificado em uma execução direta da aplicação 8 opt-in com as classes compiladas para N/P, 10 s de aquecimento e 60 s de coleta. A rodada encerrou com duas sessões ativas. Os dois clientes registraram zero cortes, aplicações e ACKs. O owner coletou 1.800 ciclos, com custo p99 de 0,537 ms e atraso p99 de 0,129 ms. Comando e resultado em `calibration-wsl-pp30-app8-01/`. Esse ensaio verifica a ausência de leitura e o progresso do servidor. A aceitação de casts e seu ciclo de vida não foram observados em P/P.

O tempo sem leitura não mede a ocupação dos buffers do SO, o bloqueio de `write` ou o heap do ledger. As sondas dessas métricas e os ensaios prolongados continuam pendentes. A reversão desta etapa consiste em retirar os perfis N/P e P/P dos dois arquivos do harness e preservar as evidências.

### Clientes com leitura lenta a 15 Hz

O modo L espera 500 ms após cada corte completo na aplicação 8 ou snapshot de gameplay no legado. Os fragmentos de um corte são remontados em sequência. A aplicação 8 usa o ACK exato do corte aplicado quando elegível, com a semântica cumulativa existente do ledger. O teto é de dois cortes por segundo. Os contadores incluem aquecimento. A validação de L usa cadência e progresso da leitura, pois o backlog pode deixar seu snapshot antigo. A revisão estática não encontrou problema confirmado e distinguiu ACK enviado de ACK aceito e drenagem.

`python3 -B tools/server_quality/run_presentation_calibration.py --profile NL --snapshot-hz 15 --repetitions 1 --include-application8 --diagnostic-complete-pairs --output .task-checkpoints/ALPHA-INFRA-PACK-001-20261124/calibration-wsl-nl15-01` terminou em `CALIBRATION_ONLY_COMPLETE` no Ubuntu/WSL2. Em todas as variantes o cliente N recebeu 1.054 cortes e o cliente L aplicou 140. Na aplicação 8 o cliente L enviou 51 ACKs elegíveis. A contagem não comprova quantos ACKs o servidor aceitou.

| Variante N/L a 15 Hz | Tick p99 (ms) | Lag p99 (ms) |
| --- | ---: | ---: |
| Referência B1.3, aplicação 7 | 0,461 | 0,309 |
| Candidato, aplicação 7 | 0,505 | 0,296 |
| Candidato, aplicação 8 opt-in | 0,490 | 0,148 |

Em L/L, a aplicação 8 opt-in foi executada diretamente com as classes compiladas na rodada N/L. Os clientes aplicaram 141 e 140 cortes e enviaram 51 ACKs cada. Foram observados cortes ativos e recibos normais em ambos os clientes. A rodada não mede entrega completa nem drenagem. O owner registrou 1.800 amostras, custo p99 de 0,570 ms e atraso p99 de 0,157 ms. Comando, log, CSV e resultado estão em `calibration-wsl-ll15-app8-01/`.

Para reversão, retirar somente o modo L e as opções N/L e L/L em `PresentationCalibration.java` e `run_presentation_calibration.py`. Preservar as medições e os modos anteriores.

## Procedimento Linux preparado e dimensionamento pendente

Em cópia isolada dos arquivos necessários, sem saves/credenciais, repetir os dois comandos de verificação acima com `python3` e destinos novos. O smoke usa SIGTERM automaticamente em POSIX; confirmar no JSON retorno 143 e listener recusando conexão. A suíte selecionada fornece os dois peers e a propagação de falha do owner; o smoke isoladamente não fornece dois jogadores.

Não copiar apenas HEAD: ele não contém os arquivos B/C ainda não commitados. Conferir inventário/hashes e incluir fontes, testes, recursos, POM e wrappers necessários; não transportar repositório pessoal inteiro nem dados privados. A referência B1.3 da calibração também depende dos checkpoints históricos explicitamente lidos pelo runner, portanto precisa de recorte próprio validado.

Não foram aplicados limites de 2 vCPU/2 GB ou 2 vCPU/4 GB. Heap 256 MiB do smoke é teto da JVM de ensaio, não RSS nem memória total do SO. Proposta: ensaiar em Linux isolado com limites reais aprovados e medir CPU, heap, memória nativa, RSS, GC e consumo do ambiente/conector separadamente. Não editar `.wslconfig` global ou prometer capacidade de VPS com base no host Windows.

## Revisão, riscos, reversão e gate

Estratégia independente `sg_test_strategist` identificou lacunas da matriz e diferença de ACK do harness; revisão `sg_reviewer` registrada no relatório geral. Nenhum código de produção, regra de habilidade, limite de sessões, save, asset, launcher ou configuração Cloudflare foi alterado. Não houve commit, push ou publicação.

Reversão dos documentos: retirar apenas os arquivos novos do pacote após conferir dependências posteriores; preservar checkpoints. A instalação WSL é alteração do SO explicitamente autorizada, separada dos diffs do repositório. Não executar `wsl --unregister`, desabilitar recursos ou apagar distribuições como rollback automático; isso pode destruir dados e exige avaliação própria.

**Gate C1.1: NÃO APTO.** Smoke, SIGTERM e multiplayer TCP local foram verificados no Ubuntu/WSL2. Pendem instrumentação e campanha integral, soaks, 100 ciclos e dimensionamento.

## Retomada operacional de 25/11/2026

As evidências Linux, SIGTERM,23testes TCP,18golden frames e controle vazio acima foram preservadas; não houve repetição desses ensaios nesta retomada. Branch `beco` e HEAD `11f4cbe` conservados. Inventário inicial em `.task-checkpoints/ALPHA-INFRA-RETOMADA-20261125/`; instrumentos C1 em `.task-checkpoints/ALPHA-INFRA-PACK-001-20261125/`. Alterações anteriores B/C foram preservadas.

**ACK imediato corrigido no harness.** Perfil N confirma cada corte completo elegível depois da aplicação, sem a espera34ms; os perfis parados continuam sem ACK. `PresentationCalibrationAckTest` usa reader real e uma rajada TCP de dois cortes. Rodada `ack-regression-01/summary.json`:1teste passou, zero falhas/erros/ignorados. Não foi alterado o teto de ACK do servidor ou qualquer mensagem6/7/8. Contagem de ACK enviado continua distinta de aceitação/drenagem pelo owner.

Contraprova em `ack-regression-mutant-01/summary.json`: restaurada a espera34ms somente em cópia isolada, o mesmo teste terminou com exit1 e `SocketTimeoutException` aguardando o segundo ACK. A cópia corrigida passou. O erro esperado dessa contraprova não é regressão nova do runtime; nenhuma fonte do workspace foi revertida para o defeito.

Instrumentação limitada às cópias de ensaio: captura por peer e soma/ciclo; codec separado de write/flush; filas/slots/ledger; bytes de frames concluídos; pressão observável por write pendente e filas de kernel; RSS,CPU,heap e notificações GC. Buffers primitivos pré-alocados e exportação após o executor/sampler encerrarem evitam que um log crescente simule vazamento. RSS/CPU/heap/GC cobrem **servidor e dois consumidores sintéticos na mesma JVM**, sem atribuir todo o consumo ao servidor dedicado.

O primeiro ensaio instrumentado N/N30Hz, em `prepare-harness-wsl-06`, interrompeu na referência B1.3. A sonda de codec acumulava tempo entre lotes porque faltava seu reset no writer histórico; esse resultado de codec é **INVÁLIDO**, não uma reprovação comprovada do runtime. Foram coletados1800ciclos: tickp99=0,629ms, lagp99=0,153958ms, capturap99 por peer=0,2651/0,1745ms e RSS máximo agregado255,762MiB. Não contar essa execução como repetição integral B1.5. Corrigir o instrumento e conferir âncoras das duas versões antes de medir novamente; gatecodec2ms e lag3,33ms permanecem iguais.

### Retenção estrutural medida separadamente

Comando: `python -B tools/server_quality/run_presentation_retention.py --output .task-checkpoints/ALPHA-INFRA-RETOMADA-20261125/retention-01`. Agente JVM local gerado por `javac/jar`, sem dependência externa ou instalação. `Instrumentation.getObjectSize()` e travessia por identidade, falhando em campo inacessível, medem raízes `observer.slots` e `channel.ledger`, incluindo os DTOs G/K/P alcançáveis e excluindo raízes outgoing/inflight/assembly. Compartilhados deduplicados na união.

| Fixture | Slots/peer | Ledger/peer | Peer1 | Peer2 | Compartilhados | União |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Estado atingível |17|32|37208B|36968B|3448B|70728B|
| Envelope sintético |18|32|37456B|37216B|3632B|71040B|

Ambas as medições ficaram abaixo de262144B por observador. O18ºslot é um slot terminal real de outra autoridade inserido explicitamente como envelope sintético; não foi alegado alcance natural desse estado. Ambiente Windows10/build19045,AMD64,Adoptium17.0.20.1+1,heap64–256MiB,G1; checksum do agente e parâmetros em `retention-01/summary.json`. O resultado mede grafo alcançável dessas roots/fixture, não dominadores de heap nem máximo universal para fichas arbitrárias. Revisão independente confirmou método, deduplicação e limites da conclusão.

### Controle da campanha e recursos

`tools/server_quality/run_b15_campaign.py` prepara e executa células sequencialmente, com três repetições e aplicações7referência/7candidato/8opt-in, sem medições concorrentes. Fixa hashes de fontes/recursos/harness e interrompe por falha ou mudança de candidato. Seus3testes de controle passaram, usando subprocessos simulados; **não são162execuções JVM nem prova de desempenho**. Destinos e logs são novos e as amostras brutas continuam separadas por célula/variante. Soaks60+600s e100ciclos têm modos próprios; conclusão exige seus resultados reais.

Consulta de recursos em `resource-limits.json`: cgroup CPU=`max100000`, memória=`max`, sem escrita disponível no recorte consultado. Isso não demonstra2vCPU/2ou4GB reais. Não foi alterado `.wslconfig`, instalado hipervisor ou criado recurso pago. Dimensionamento continua pendente de ambiente adequado. A conclusão da campanha e as pendências finais serão registradas no consolidado desta retomada, sem transformar calibração em homologação física.
