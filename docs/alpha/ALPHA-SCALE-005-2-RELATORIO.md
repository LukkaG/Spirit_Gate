# ALPHA-SCALE-005.2 — Regularização do ambiente e homologação C=2

30/11/2026 · SERVER · CRÍTICO · AGENT-OPT-002 · `beco` · base `31eb1a514640a752a7116db5d67b566fed11d639`.

**NÃO APTO PARA SCALE-006 EXPERIMENTAL.** A validação funcional em Windows fechou os recortes de respawn, reoferta, correlação e contabilização de obrigações. A promoção continua bloqueada pela ausência de homologação comparável em Linux/JVM17 e pela campanha prolongada pendente. A menor intervenção é executar o checkpoint no computador pessoal e julgar os limites antes de mexer no agendamento ou no transporte.

## Gate 1 — Ambiente e evidência histórica

O adendo identificou este checkout como o computador do trabalho e adiou o ambiente Linux. A etapa usou HotSpot 24.0.2 com `javac --release 17` e JUnit Platform Launcher 1.11.4/Jupiter 5.11.4 do cache existente. A 005.1 já registrava Maven 3.9.11 e o Surefire 3.5.2 incompleto por ausência de `SurefireReportParameters`. O PMD 7.29.0 da 004B reportou 269 alertas e exit 4. O XML original é necessário para triagem por regra e linha. Nenhuma sonda nova de WSL, instalação ou configuração global foi executada. No início, `logs/monitor/status.json` estava ausente e a pasta de erros não continha relatórios para atendimento.

A C1.1 registra Ubuntu 26.04.1 no WSL2, Temurin Linux 17.0.21.1+2 e Maven 3.10.0 com cache offline isolado. Os artefatos pessoais da C1.1 e os inventários históricos B1.4/B2 ficam para confirmação no computador pessoal. O checkpoint desta entrega contém o recorte SCALE disponível aqui. [Evidência C1.1](ALPHA-002-C1-1-RELATORIO.md).

## Gate 2 — Recortes funcionais

| Recorte | Resultado e alcance |
| --- | --- |
| Respawn durante DRAIN | `respawnRechecksSpawnOccupancyDuringDrain` usa dois clientes TCP. A fixture prepara a morte e muda de forma síncrona a posição de colisão do segundo ator no owner, após a selagem e imediatamente antes da decisão de respawn. O primeiro pedido é recusado com HP zero e abre uma observação nova. Após liberar a casa, o segundo pedido é aceito com HP positivo, nova geração de contexto e identidade de destino preservada. O segundo contexto permanece válido. A regressão também executou o caso com morte natural e o caso autoritativo de casa ocupada/livre. |
| Falha global histórica | `death-diagnostic.log` mostra o watchdog chamando `close` com um peer em DRAIN e o outro em RUNNING. Esse ramo exige `running=false` e `failure!=null`. Tanto uma `RuntimeException` em `tick` quanto uma falha no acceptor podiam publicar essa condição. A origem no owner durante DRAIN é hipótese e a exceção inicial ficou sem captura. As traces independentes do EOF individual em CONTEXT_ACCEPT demonstram a consulta ao cursor removido e a perda individual. A supervisão agora emite a stack preservada em SAMPLE, STOP ou QUIESCENT quando há falha. |
| Ofertas e reofertas | `ScaleTcpServer` e `ScaleMetrics` contam aplicações destinadas e obrigações terminais na oferta inicial e na reoferta, com `NOT_DESTINED` fora do contador de aplicações destinadas. Contam-se ofertas ao writer. O slot pode ser sobrescrito antes da escrita. O teste `recoveryCountsReoffersWithoutCreatingNewDestinations` usa RECOVER e recibos TCP controlados e verifica os dois canais sem duplicar a aplicação. |
| Obrigações encerradas | Antes de soltar o registro do peer, o teardown do owner contabiliza a perda associada ao consumidor. Obrigações terminais devidas e execuções anunciadas são campos separados e podem se referir à mesma execução. Os agregados são cumulativos. O anel recente guarda contexto individual, destino, causa e chaves. A quiescência exige a limpeza autoritativa e o término dos dois workers antes da liberação do par. |
| Correlação | A opção `-Dspiritgate.scale.tracePages=true` habilita diagnóstico com até 256 registros recentes por produtor. A chave usa autoridade, contexto, geração, destino e a fronteira de eventos ou a identidade da execução terminal. `deliveryTraceSequence` informa a posição no anel do servidor. O simulador também preserva leitura da página e envio do recibo no cliente. No N/N foram correlacionadas quatro páginas de eventos e duas obrigações terminais da oferta ao recibo aceito, com leitura e envio observados no outro processo. |

O P/P funcional gerou oito fatos de execução e perdeu duas observações por DEADLINE, com duas obrigações terminais registradas em contextos distintos. Os dois clientes pararam de ler após o bootstrap. Houve zero timeout de escrita. O teste de watchdog com transferência grande exercita separadamente uma escrita de socket de fato bloqueada e o progresso de outro cliente. O P/P após a perda de ambos mede apenas a fase posterior à pressão.

A revisão independente `sg_reviewer` cobriu rotação, lifecycle, quiescência, reoferta e os oráculos de desempenho. Os achados foram tratados preservando a stack mesmo se a falha aparecer durante QUIESCENT, exigindo dois assentos distintos para a soma de captura e usando as bordas dos buckets para uma comparação relativa conservadora. Uma reoferta agendada pode ser substituída antes da escrita e os anéis têm retenção limitada. O diagnóstico opt-in deve ficar desligado na comparação de desempenho.

### Validação neste computador

- Recompilação de fontes SCALE e testes selecionados com `javac --release 17 -encoding UTF-8` sobre as classes existentes. Execução com Launcher a partir de `server`, em JVM24 e com home, temporários e logs isolados.
- A suíte ampliada executou 371 testes com zero falhas e zero skips antes dos ajustes finais de telemetria. A regressão dirigida reexecutou 235 testes no estado final, com zero falhas e zero skips, em `regression-final-directed.log`. Foram exercitados TCP SCALE, prazos, mailbox, lifecycle, recuperação, codecs 6/7/8 e respawn. A suíte ampliada inclui oráculos de laboratório com capacidades internas maiores sob o teto C=2 do transporte SCALE.
- O runner e os dois classpaths foram exercitados em recortes curtos do Windows, com a JVM servidora separada do simulador. A passagem pelo comparador usou trace funcional e não aprovou os limites de desempenho. Cinco ciclos curtos acumularam dez participantes com IDs distintos, dez terminais de quatro impactos com recibo e quiescência completa a cada ciclo. Os 100 ciclos da 005.1, com 200 bootstraps e 200 recibos terminais, permanecem evidência histórica.
- As mudanças ficam no transporte e no harness SCALE. O teste usa conteúdo efêmero. A aplicação 9/schema 1/revisão 2 segue opt-in, em loopback, C=2, com contextos individuais e `NOT_DESTINED`. Foram preservados os contratos 6/7/8.

## Gates 3 e 4 — Homologação no computador pessoal

1. No WSL pessoal, confirmar distribuição, `JAVA_HOME`, `java -version`, `javac -version`, `mvn -version`, caches Maven/Surefire e checkpoints C1.1/B1.4/B2. Procurar o XML PMD histórico antes de decidir se a análise precisa ser reproduzida. Usar as ferramentas existentes do checkpoint. Se faltarem dependências, consolidar ferramentas, versões e finalidade antes de instalar.
2. No checkout de transferência em Linux, compilar com `mvn -o -f server/pom.xml test-compile`. Repetir a regressão dirigida com `tests-final-directed.txt`. Usar Surefire offline se o cache estiver completo, ou o Launcher 1.11.4 com Platform Engine/Commons, Jupiter 5.11.4, OpenTest4J 1.3.0 e API Guardian 1.1.2 do cache. Para o Launcher, compilar `ScaleSelectedJUnit.java` do checkpoint com `javac --release 17 -cp "$junit_cp" -d "$out/launcher" "$checkpoint/ScaleSelectedJUnit.java"` após criar o destino e apontar `junit_cp` para os jars locais. A partir de `server`, executar `java -cp "$out/launcher:target/classes:target/test-classes:$junit_cp" ScaleSelectedJUnit $(cat "$checkpoint/tests-final-directed.txt")` com home, temporários e logs em pastas isoladas do workspace.
3. Retomar B1.5/C1.1 com `tools/server_quality/run_presentation_calibration.py`. Começar pelo scheduler vazio, com `--scheduler-only --repetitions 3`, e depois seguir as variantes B1.3/app7, candidato/app7 e candidato/app8, com seis perfis, três frequências e três processos independentes por célula. O runner consome os inventários B1.4 e B2. Usar o mesmo JDK17, saídas inéditas sob `.task-checkpoints` e conservar os CSVs e JSONs. Essa calibração é separada da comparação SCALE/app9. [Critérios e referências](ALPHA-002-C1-1-RELATORIO.md).
4. Rodar `diagnostic` abaixo com o mesmo gerador e supervisor para a referência SCALE-005.1 e o candidato. A matriz SCALE usa os perfis N/N, N/L, N/P, L/L, P/P e N/R a 10/15/30 Hz de captura, três execuções por célula, 10 s de aquecimento e 60 s de coleta. Os processos são novos, sequenciais e a ordem das variantes alterna. Separar os dados de startup e os deltas da janela medida. Somar os histogramas antes de calcular quantis agregados. Guardar o GC e safepoints por PID, JIT por janela, duração do owner e tempo de execução/fila do owner em `/proc` quando o kernel o disponibilizar. Se for preciso atribuir um pico, fazer perfis JFR diagnósticos separados da rodada de aceite. Fila acumulada e tempo agregado de JIT/GC não atribuem, por si sós, a causa de um tick específico.
5. Após aprovar os diagnósticos, rodar `campaign` com três repetições críticas por perfil N/P e P/P a 30 Hz, 60 s de aquecimento e 10 min de coleta, além de 30 min saudáveis após 60 s de aquecimento. P/P inicia o burst no início da coleta e depois permanece sem leitura. Verificar fatos produzidos, deadlines esperados e recursos devolvidos. Medir bloqueio físico de escrita pela ocorrência de timeout no writer ou pela fixture dirigida em JVM17. Repetir a fixture de mailboxes cheias e quota por participante. Rodar `cycles` para repetir o teardown no estado final com 100 ciclos.

**Limites preservados.** Owner a 30 Hz, tick p99 < 33,333 ms e custo p99 do candidato ≤ referência + max(10%, 0,5 ms). Lag p99 ≤ 3,33 ms e zero sequências de três ciclos acima de 33,333 ms. Captura por peer p95 ≤ 0,5 ms e p99 ≤ 1 ms. Soma p99 dos dois ≤ 2 ms por ciclo. Codec p99 ≤ 2 ms por lote/peer, com write/flush medido à parte. Memória pós-GC ≤ 1 MiB de crescimento e inclinação ≤ 64 KiB/min em coletas comparáveis. Teardown sem contexto, slot ou descritor de socket remanescente, sem thread nova persistente após 5 s e heap retido ≤ 1 MiB em GC comparável.

Para memória, usar os pontos pós-GC da JVM servidora dentro da janela pela relação `jvmUptimeMillis` e `uptimeMs`, estratificar tipo de GC pelo identificador e pelo log e comparar começo/fim e inclinação no mesmo regime. Aplicar esse cuidado também aos dez primeiros e dez últimos ciclos após estabilização. Uma amostra isolada ou fases de GC diferentes deixam o resultado inconclusivo. O runner exporta os pontos e mantém o log bruto. A aprovação de memória e teardown físico requer conferência própria. O runner registra divergências de deadlines por perfil e para diante de falha, mantendo os dados da tentativa.

## Checkpoint e reprodução

Arquivo `.task-checkpoints/ALPHA-SCALE-005-2/transfer.zip`. O pacote contém o patch restrito à frente SCALE, os arquivos novos, a referência de servidor/métricas da 005.1 em bytecode Java 17, o Launcher de teste, a lista de testes, evidências novas e históricas selecionadas e `SHA256SUMS`. Usa a revisão-base na primeira seção. O overlay histórico se destina à comparação 005.1→005.2. A referência B1.3 tem origem própria nos checkpoints C1.1/B1.4/B2.

Extraia o pacote em uma pasta sob o checkout pessoal e confira os hashes nessa pasta. Em uma cópia isolada na base indicada, confira `git apply --check caminho/delta.patch` e aplique o patch, depois copie o conteúdo de `overlay/` para a raiz. Em um checkout que já tenha a 005.1, reconcilie os hunks SCALE existentes antes de aplicar o pacote cumulativo. Os comandos a seguir partem da raiz dessa cópia, com `checkpoint` apontando para o pacote extraído e `JAVA_HOME` para o Temurin Linux já disponível.

```bash
export PATH="$JAVA_HOME/bin:$PATH"
candidate="$PWD/server/target/classes"
out="$PWD/.task-checkpoints/ALPHA-SCALE-005-2/linux-$(date +%Y%m%d-%H%M%S)"
driver="$out/driver"
mkdir -p "$driver/com/projetok/multiplayer"
cp "$candidate"/com/projetok/multiplayer/ScalePlayerSimulator*.class \
   "$candidate"/com/projetok/multiplayer/ScaleWorkloadMain.class "$driver/com/projetok/multiplayer/"

python3 -B tools/server_quality/run_scale005_2.py trace --candidate "$candidate" --output "$out/trace"
python3 -B tools/server_quality/run_scale005_2.py diagnostic --candidate "$candidate" \
  --reference "$checkpoint/reference" --driver "$driver" --output "$out/diagnostic"
python3 -B tools/server_quality/run_scale005_2.py campaign --candidate "$candidate" --output "$out/campaign"
python3 -B tools/server_quality/run_scale005_2.py cycles --candidate "$candidate" --output "$out/cycles"
```

Execute `campaign` somente após o aceite dos diagnósticos, conforme o gate. Se um limite continuar excedido, use o menor recorte que discrimine a causa antes de propor correção. Os p99 de agenda da 005.1 em Windows variaram e incluíram 6,291 ms em N/N, acima de 3,33 ms. Ainda não existe evidência para atribuir essa variação a trabalho do owner, JIT, GC ou preempção no ambiente definitivo.

Para B1.5/C1.1, executar o scheduler primeiro e só iniciar a matriz de calibração após avaliar o controle. No runner histórico, `--include-application8` acrescenta explicitamente a variante 8. O modo `--diagnostic-complete-pairs` preserva o retorno 2 quando algum gate falha.

```bash
python3 -B tools/server_quality/run_presentation_calibration.py \
  --scheduler-only --repetitions 3 --output "$out/c11-scheduler"
for hz in 10 15 30; do
  for profile in NN NL NP LL PP NR; do
    python3 -B tools/server_quality/run_presentation_calibration.py \
      --snapshot-hz "$hz" --profile "$profile" --repetitions 3 --include-application8 \
      --diagnostic-complete-pairs --output "$out/c11-$hz-$profile"
  done
done
```

Para reverter a 005.2, retirar os hunks de instrumentação, retenção até teardown e fixture dos fontes SCALE e retirar o runner e este relatório. Preservar as correções já aprovadas da 005.1 e as evidências. A transferência usa arquivos e hashes locais, sem commit ou push.
