# ALPHA-SCALE-005.3 — Fechamento metodológico da homologação

01/12/2026 · SERVER · CRÍTICO · AGENT-OPT-002 · `beco` · HEAD `60312c0caa173738f3a015095443185569b9ef5b`.

**Proposta preparada; aplicação ao aceite depende de aprovação humana. SCALE-006 continua não autorizado.** Foram diagnosticados o conflito de fases dos consumidores adversos, a quantização no limite e a falta de evidência temporal para atribuir a reprovação B1.3. Nenhuma matriz ou soak foi iniciado. Os resultados 005.2 permanecem aprovados, reprovados ou inconclusivos como registrados originalmente.

## Preservação e escopo executado

Foram conferidos, sem divergências, os **5.764 arquivos** de `pessoal-20261130-01` e os **5.574 arquivos** da homologação 005.2. Baseline `SCALE-005.2-LOCAL/60312c0c`, `attempt-02`, fontes históricos, manifestos e os quatro instrumentos aprovados foram preservados. As referências B1.4/B2 e os 291 fontes recuperados continuam intactos. Os 264 testes JVM17 e os 100 ciclos funcionais não foram repetidos.

Novos arquivos de ferramenta: `tools/server_quality/scale_methodology.py` e `test_scale_methodology.py`. O primeiro é um **modelo puro de proposta**, não importado pelos runners 005.2. Seus resultados sempre contêm `authorizedAcceptance=false`, inclusive quando um caso sintético é elegível sob a proposta. Não houve mudança em produção, protocolo, gameplay, assets, saves, launcher, persistência, ORG-03/D33, capacidade ou dependências.

Evidência nova: [metodologia-20261201-01](../../.task-checkpoints/ALPHA-SCALE-005-3/metodologia-20261201-01/). `preservation-before.json`, `existing-evidence-analysis.json`, `micro-analysis.json` e `proposal.json` distinguem fatos históricos, diagnóstico experimental e decisões ainda não aprovadas.

## Diagnóstico dos consumidores

No simulador SCALE, P deixa de ler após o bootstrap; R descarta aplicação/recibos de páginas ao iniciar `play`. BOW produz carga durante o aquecimento. A recuperação usa `ScaleEventStream.RECOVERY_NANOS=5_000_000_000`, contado desde o início da recuperação/dívida, não desde o começo da coleta. Portanto, um aquecimento de 10 s já adverso pode consumir integralmente o prazo de 5 s.

Nas três réplicas N/P do `attempt-02`, a coleta começou com uma observação viva e um DEADLINE já registrado. As capturas por assento foram **(600,0), (0,600), (600,0)**, sem captura simultânea dos dois. Somar esses dados preenche ambos os assentos com consumidores saudáveis distintos; não fornece amostras do consumidor P. A falta de cobertura continua inconclusiva. Em P/P/THUNDER, o burst começa na coleta, mas P já está sem leitura antes dela: isso não demonstra aquecimento saudável.

Os perfis têm semânticas diferentes por frente:

| Frente | P/R | L e expectativa para N/L ou L/L |
|---|---|---|
| SCALE/app9 | Dívida/recuperação pode terminar individualmente em DEADLINE; P não lê, R lê sem aplicar/confirmar. | L amostra a apresentação a 2 Hz, mantendo leitura, aplicação e recibos rápidos. A perda de L é inesperada. |
| B1.5/app7 | Estado legado, sem ACK de apresentação. Não importar o DEADLINE app9. | L limita leitura de cortes completos a 2 Hz. |
| B1.5/app8 | Saturação pode produzir cortes de ledger `ACK_INELIGIBLE`; o harness atual exige duas sessões durante a carga. | L lê/aplica/confirma cortes elegíveis a aproximadamente 2 Hz; observar ledger e pressão sem assumir a política app9. |

O modelo implementado recusa aplicações 6/7/8 para sua regra de isolamento app9. A adaptação legada precisa preservar os contratos próprios; não foi aplicada nesta etapa.

## Proposta de fases — ainda não aplicada

Preservar **C=2, owner 30 Hz, capturas 10/15/30 Hz, 10 s de aquecimento e 60 s de coleta**, sem aumentar recuperação, retenção ou filas.

| Fase | Procedimento e critério proposto |
|---|---|
| Aquecimento saudável | Todos leem, aplicam e confirmam normalmente durante 10 s. Registrar perfil-alvo e perfil efetivo N, identidades e dívida/in-flight observados. Falta de comprovação bloqueia a rodada. |
| Ativação | Após registrar `measurementStart`, liberar uma barreira comum no gerador e registrar a mudança efetiva em cada cliente. P pausa leitura/aplicação/ACK; R mantém leitura e pausa aplicação/ACK. A emissão de pressão é coordenada com essa barreira. |
| Pressão viva | Registrar a primeira dívida D de cada adverso. Avaliar o intervalo com todos os adversos em dívida e ambos os participantes ativos: da última dessas dívidas até a primeira perda. Sem fato/dívida observável, não há prova de pressão. |
| Isolamento | Observar causa e identidade da perda. O vencimento continua D+5 s, sem renovação ou margem acrescida. HISTORY, orçamento terminal, falha global ou perda saudável não substituem o isolamento esperado. A resolução/latência da observação deve ser reportada, sem impor silenciosamente “5 s + um tick”. |
| Continuidade | Após a perda adversa, provar progresso de N/L, comandos e aplicações/recibos pertinentes. Essa fase não substitui a pressão viva. Em P/P não há consumidor saudável: continuidade é não aplicável, não “aprovada por zero”. |
| Quiescência | Após fechar os clientes, manter a JVM viva por pelo menos 5 s e conferir contadores, identidades de threads e descritores de socket contra a base estabilizada. Evidência desconhecida não equivale a conjunto vazio. |

Manter owner/lag avaliados também na janela global de 60 s, separando os resultados das fases. Captura, codec e soma durante pressão exigem participantes ativos. Somar capturas somente do **mesmo ciclo do owner**, com dois participantes distintos. Fases de ingresso, aquecimento, pressão, pós-perda e quiescência não são intercambiáveis.

A chave SCALE é autoridade, contexto/geração do stream, participante e geração do destino, acrescida de perfil efetivo, fase, réplica e versão do instrumento. Reconexão abre identidade/episódio novo. Assento é apenas anotação diagnóstica. No legado, usar identidade da conexão/participação e aplicação disponíveis no contrato, sem inventar campos wire app9.

A barreira deve ter comprovantes e skew medido. `System.nanoTime` de JVMs diferentes não deve ser tratado como relógio comum sem correlação. Aproveitar o canal de supervisão existente para registrar marcadores e intervalos de correspondência entre relógios; não criar opcode. Uma amostra cuja fase não possa ser determinada permanece inconclusiva. O modelo usa um domínio monotônico já normalizado; ainda não implementa esse sincronizador real.

### Cobertura e unidade de validação propostas

**Mínimos propostos: 20 observações para p95 e 100 para p99**, por métrica, perfil efetivo, fase e réplica. São mínimos para evitar o percentil degenerar no máximo, não garantia de confiança estatística. Codec conta lotes efetivamente medidos; soma de captura conta ciclos com os dois peers. Ausência produz `None/inconclusivo`, nunca zero. Falha individual permanece bloqueadora; três episódios do mesmo processo não são três réplicas independentes.

No intervalo nominal de dívida de 5 s, há aproximadamente **50/75/150 oportunidades** de captura a 10/15/30 Hz, antes de perdas de amostra e jitter. Uma única exposição não garante p99 coberto a 10/15 Hz. Duas alternativas precisam de decisão:

1. **Exposição única:** manter p99 adverso inconclusivo onde faltar cobertura, sem dispensar o critério. p95, funcionalidade e isolamento podem ter evidência própria; não produzem aceite global.
2. **Episódios seriais dentro dos mesmos 60 s:** planejar, por exemplo, três/dois/um episódios a 10/15/30 Hz, sempre com C=2, novo contexto e aquecimento saudável antes de cada ativação. Se ingresso, quiescência e cobertura não couberem no orçamento, a réplica fica inconclusiva; não alongar a coleta automaticamente. Preservar métricas e falhas de cada episódio. Somente após aprovação explícita, amostras de **adversos do mesmo perfil e fase** poderiam formar a unidade de cobertura por processo; jamais amostras de N. Permanecem três réplicas independentes por variante/célula, cada uma em uma JVM distinta.

A segunda alternativa muda a unidade de validação e pode não ser viável em todas as células; está proposta, não implementada. Não autoriza transferir um percentil aprovado de aquecimento saudável para pressão adversa. N/L e L/L app9 continuam casos saudáveis quanto a entrega; no B1.5 são pressão de leitura e exigem análise própria.

## Precisão do histograma e custo

O bucket antigo que produziu **0,524288 ms** representa `[458752,524288)` ns. O limite de 500000 ns está dentro dele: não é possível concluir o valor físico do p95. A reprovação conservadora 005.2 é preservada; não foi convertida em aprovação. Sem amostras cruas, não é possível subdividir retrospectivamente esse bucket.

Foi testado um formato experimental de **253 buckets**, com cortes exatos nos limites absolutos. Para um limite inclusivo `≤L`, existe borda `L+1` em nanossegundos inteiros; para owner estrito `<L`, existe borda `L`. Isso permite classificar o intervalo inteiro sem arredondar percentis. O formato contém versão e bordas próprias; não pode ser misturado ao histograma antigo. Ele não resolve automaticamente ambiguidades do orçamento relativo, cujo limiar depende da referência.

Microbenchmark isolado, **Java17 real**, sem servidor ou TCP: três processos, seis pares por processo, 500 mil atualizações por variante/par, ordem alternada e aquecimento. As duas variantes usam os mesmos dados e tipos `AtomicLongArray`, `LongAdder` e `AtomicLong`.

| Medida | Resultado observado |
|---|---:|
| Mediana de atualização, classificador antigo | 9,38 ns |
| Mediana, classificador alinhado | 26,65 ns |
| Mediana da diferença pareada | +17,33 ns |
| Payload dos contadores por histograma | 2.024 bytes novo / 2.048 antigo |
| Bordas compartilhadas adicionais | 2.024 bytes, sem contar headers de objetos |

A classificação nova tem busca limitada a cerca de oito comparações e armazenamento fixo. Esses números medem custo isolado, sem contenção real ou leitores concorrentes; não provam overhead no owner/TCP e não podem ser descontados de medições históricas.

Se a instrumentação for aprovada para uso real, aplicar o **mesmo observador/versão/configuração** a cópias de ensaio de referência e candidato, com proveniência e custo end-to-end verificados. A referência congelada original não será editada nem substituída silenciosamente por uma cópia instrumentada.

## Referência B1.3: fatos e causalidade

Foram reanalisados os dados existentes, sem reexecutar B1.3 ou apagar a reprovação:

| Processo | Captura peer 1 p99 (ms) | Captura peer 2 p99 (ms) | CPU total da JVM na amostragem (s) |
|---|---:|---:|---:|
| reference-b13-app7-1 | **1,0943** | 0,7130 | 6,59 |
| reference-b13-app7-2 | 0,6350 | 0,4181 | 6,51 |
| reference-b13-app7-3 | 0,6754 | 0,4860 | 6,83 |

O primeiro processo contém **nove capturas do peer 1 acima de 1 ms**, máximo 1,6506 ms, em 600 amostras. A variação entre processos foi observada; três processos não demonstram incapacidade universal nem consistência de atendimento da referência.

| Hipótese | O que a evidência permite afirmar |
|---|---|
| Trabalho efetivo | O intervalo de parede de captura foi medido. Sem CPU por captura, não é possível separar trabalho on-CPU de pausas/espera. |
| Preempção | Não há CPU/schedstat do owner delimitado por captura; causa não identificável. |
| GC | No processo 1, notificações em aproximadamente 7,020 e 48,736 s da coleta reportam pausas de 3 e 6 ms. Os demais também tiveram GC. A notificação não é o início da pausa e falta timestamp por captura; não demonstra coincidência causal. |
| JIT | Não foram coletados eventos de compilação alinhados à captura. Logs de carregamento de classes não são eventos JIT. |
| Instrumentação | O callback que armazena a duração é chamado após o cálculo do intervalo de captura. Isso exclui seu armazenamento como custo direto daquele intervalo, mas não exclui interferência indireta de clocks, GC, sampler, classes ou contenção. Não há medição histórica sem instrumento para quantificá-la. |
| Variação entre processos | p99 distintos na mesma variante são um fato descritivo; não identificam o mecanismo. CPU total do processo inclui outras threads. |

O CSV de fases contém `phase,value,overflow`; o de ticks, `tickNs,lagNs`. Não contêm timestamp, ciclo comum ou CPU por captura. Atribuir o nono pico a um GC ou interpolar seu instante pela cadência seria fabricar alinhamento. O protótipo de histograma não foi usado na execução histórica e não explica sua reprovação.

O menor recorte futuro para causalidade seria uma reprodução diagnóstica curta com buffers finitos de início/fim de captura, CPU da thread e ciclo/identidade, ancorados aos intervalos reais de GC e compilação. O custo desse observador deve ser medido, com instrumentação equivalente e execução separada do aceite. Não foi executado nesta etapa, pois os dados existentes já estabelecem a limitação e o observador real ainda não foi aprovado/implementado.

## Testes, revisão e reaproveitamento

**36 testes unitários passaram: 22 novos e os 14 do oráculo 005.2.** Os novos cobrem os oito casos solicitados: adverso perdido antes da coleta; ativação dentro dela; assentos invertidos; cobertura insuficiente; isolamento esperado; perda saudável inesperada; quantização nos limites; agregado que esconderia falha individual. Cobrem ainda reconexão, dois contextos do mesmo participante, relógios/campos desconhecidos, soma de ciclos diferentes e falsas réplicas seriais. Os testes de propriedades usam gerador determinístico da biblioteca padrão: 240 conjuntos, dois quantis e cinco limites, totalizando 2.400 comparações contra a ordem estatística exata. Não houve instalação de framework; não há shrinking automático.

A revisão independente delimitada encontrou e corrigiu dois problemas do modelo: contextos distintos do mesmo participante não podem compor C=2; quiescência desconhecida não pode ser interpretada como ausência de threads/sockets. Nenhum resultado favorável do modelo concede aceite real.

Reaproveitamento e repetições necessárias:

- **N/N e N/L a 10 Hz aprovados na 005.2:** continuam válidos no instrumento e condições originais, que não mudaram nesta etapa. Não foram repetidos nem migrados ao novo formato.
- **Quantização N/P antiga:** o histograma sem raw não pode ser refinado. Após aprovar fases e observador, repetir somente os recortes afetados, com referência/candidato equivalentes; não repetir a matriz inteira por consequência.
- **B1.3:** os dados crus já permitem confirmar sua reprovação exata. Uma repetição posterior aprovada não a apaga. Novas capturas instrumentadas serviriam à investigação de causalidade, com destino e rótulo próprios.
- **Novo observador real:** o microbenchmark não prova equivalência das condições. Antes de usar dados antigos e novos na mesma comparação, executar um recorte de equivalência end-to-end delimitado; se equivalência não for demonstrada, repetir os pares afetados, sem misturar versões.

## Decisões que exigem aprovação humana

1. **Fases e aplicabilidade:** aprovar ou ajustar o aquecimento saudável, barreira, pressão viva, pós-perda e critérios de isolamento/observabilidade, mantendo todos os limites e o prazo absoluto de 5 s.
2. **Cobertura:** aprovar ou ajustar mínimos 20/100 e decidir entre exposição única inconclusiva onde faltar amostra e episódios seriais como nova unidade de cobertura por processo. O pooling serial não está autorizado nem implementado.
3. **Instrumento comum:** aprovar o formato alinhado e o recorte de equivalência antes de instrumentar novas cópias de ensaio. Não há autorização implícita para modificar a baseline congelada.
4. **Política B1.3, separadamente:** a recomendação atual é manter o gate absoluto e investigar com observações alinhadas. Se a referência não demonstrar atendimento consistente, uma alternativa para decisão seria mantê-la apenas como caracterização/comparação histórica, aplicando os limites absolutos ao candidato. Isso muda a aplicabilidade do gate da referência e **não será feito automaticamente**, mesmo sem elevar o limite de 1 ms.

O próximo passo proposto é decidir esse pacote metodológico, mantendo a política B1.3 atual até decisão separada. Soaks permanecem bloqueados por cobertura e referência. Não houve infraestrutura externa, instalação, commit, push, reset ou clean.

Comandos executados da raiz:

```powershell
python -B .task-checkpoints/ALPHA-SCALE-005-3/prepare-evidence.py
wsl -d Ubuntu -- bash .task-checkpoints/ALPHA-SCALE-005-3/metodologia-20261201-01/run-micro.sh
python -B .task-checkpoints/ALPHA-SCALE-005-3/metodologia-20261201-01/analyze-existing.py
python -B -m unittest discover -s tools/server_quality -p 'test_scale*.py' -v
```

Os scripts de preparação/microbenchmark recusam destinos já utilizados; comandos de reprodução exigem novo destino. Evidências, fontes do microbenchmark e hashes estão no checkpoint novo. A reversão consiste em retirar apenas o modelo/testes novos e este relatório, preservando os checkpoints e todos os arquivos aprovados anteriormente.
