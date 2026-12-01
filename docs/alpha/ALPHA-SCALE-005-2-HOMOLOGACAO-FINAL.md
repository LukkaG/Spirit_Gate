# ALPHA-SCALE-005.2 — Homologação final

30/11–01/12/2026 · SERVER · CRÍTICO · AGENT-OPT-002 · branch `beco` · HEAD `60312c0caa173738f3a015095443185569b9ef5b`.

**NÃO APTO PARA SCALE-006 EXPERIMENTAL.** B1.5 reprovou uma execução individual de captura da referência. SCALE aprovou N/N e N/L a 10 Hz, mas N/P não forneceu a cobertura necessária de captura e codec. Os runners retornaram 2 e interromperam suas matrizes. A campanha prolongada não foi iniciada; memória e teardown físico continuam inconclusivos. Não há evidência suficiente para promoção.

## Baseline e preservação

A aprovação humana expressa de **SCALE-005.2-LOCAL/60312c0c** está registrada em [baseline-approval.json](../../.task-checkpoints/ALPHA-SCALE-005-2/homologacao-final-20261130-01/baseline-approval.json). Ela substitui metodologicamente a referência indisponível 005.1. Não comprova ausência de regressão perante 005.1 e não autoriza SCALE-006.

Foi mantido o diretório existente `pessoal-20261130-01/reconstructed/baseline-proposed-60312c0c`, sem alterar seus arquivos nem os manifestos anteriores. Foram conferidos os 5.764 hashes da evidência anterior. O registro adicional identifica revisão Git, archive dos fontes, 1.037 arquivos de referência, 1.037 do candidato, 14 do driver comum, recursos, bytecode major 61, JDK, dependências e parâmetros. As árvores congeladas foram novamente verificadas ao terminar as campanhas.

Ambiente: Ubuntu 26.04.1/WSL2, kernel `6.18.58.1-microsoft-standard-WSL2`, Temurin Linux **17.0.21.1+2**, Python **3.14.4**; Maven/cache anteriores preservados. O controle de scheduler com três processos e 5.400 amostras foi reaproveitado após conferir JDK, kernel, CPUs e fontes do harness; seu escopo é B1.5. SCALE conserva quatro processadores ativos configurados e métricas próprias.

Os 291 fontes B1.3 recuperados foram reutilizados com seus hashes históricos. A montagem isolada B1.5 contém os **49 recursos** do inventário, com hashes iguais entre referência e candidato. Os três PNGs adicionais permaneceram no checkout principal. Nenhum código de produção, asset, save, launcher, persistência ou ORG-03/D33 foi modificado. C=2, loopback, aplicação 9/schema 1/revisão 2, contextos individuais, NOT_DESTINED e compatibilidade 6/7/8 foram preservados.

## Ferramentas corrigidas e validação

Mudanças restritas a `tools/server_quality/run_scale005_2.py`, `run_presentation_calibration.py`, ao novo `scale_acceptance.py` e aos testes `test_scale_acceptance.py`:

- Gate absoluto reprovado ou inconclusivo bloqueia o aceite e retorna não zero; controles de repetibilidade são registrados separadamente. Soak exige matriz completa, sem células duplicadas, hashes correspondentes e gates recalculados.
- A referência usa somente driver comum e árvore congelada completa; não inclui o candidato como fallback. Árvores ausentes, vazias, incompletas, modificadas ou sem aprovação são recusadas.
- Logs `class+load` por PID validam a origem efetivamente carregada e os hashes das classes do projeto: dois processos por ensaio SCALE e uma JVM por execução B1.5. As classes obrigatórias do harness e servidor são exigidas.
- As frequências dos buckets compatíveis são somadas antes dos percentis agregados. Resultados individuais continuam obrigatórios. Snapshots concorrentes conservam a divergência entre contador exportado e soma dos buckets; os histogramas normalizados permanecem estritamente validados.
- B1.5 aceita fontes históricos recuperados e recursos comuns isolados, ambos conferidos por hash.

**14 testes do oráculo aprovados**, incluindo referência ausente/vazia/modificada, origem carregada incorreta, comparação reprovada, métrica ausente, histograma inválido, snapshot concorrente, agregação que esconderia falha individual e matriz duplicada/adulterada. Os três testes existentes do controlador B1.5 também passaram no Linux. A revisão independente aprovou os instrumentos antes das medições. Sintaxe e diff foram conferidos.

Após encerrar as coletas, foi acrescentada a propagação de falha ao rodapé do orquestrador local: a primeira execução desse wrapper encerrava com zero operacional, embora preservasse os retornos 2 dos runners e bloqueasse os soaks. O rodapé corrigido foi testado em seis casos, incluindo o estado real congelado, sem repetir campanhas. Essa mudança não altera instrumentos ou dados medidos. Os temporários dos testes foram fixados no workspace.

Uma tentativa parcial foi interrompida para acrescentar a verificação efetiva de origem ao B1.5. Seus dados foram preservados como diagnóstico sem aceite. A célula foi reiniciada integralmente em `attempt-02`, sem misturar réplicas. Essa foi a justificativa técnica da repetição. Não houve builds concorrentes, JFR ou profiler durante as coletas. A instrumentação adicional de carregamento de classes ficou registrada; sua influência não foi estimada separadamente.

## Resultados executados

Evidência da rodada válida: [attempt-02](../../.task-checkpoints/ALPHA-SCALE-005-2/homologacao-final-20261130-01/attempt-02/). Parâmetros preservados: três repetições independentes por variante/célula, ordem alternada, **10 s de aquecimento + 60 s de coleta**, owner 30 Hz. B1.5 usa aplicações 7/8 e seis DTOs sintéticos inertes além dos dois clientes reais; SCALE usa aplicação 9 e driver comum. São frentes distintas.

### B1.5/C1.1

Foram concluídas as nove JVMs da célula N/N a 10 Hz. Todas têm proveniência carregada registrada e recursos comuns iguais.

| Variante | Tick p99 agregado (ms) | Lag p99 agregado (ms) | Execuções individuais |
|---|---:|---:|---|
| B1.3/app7 | 1,316 | 0,232 | Duas passam; uma reprova captura |
| Candidato/app7 | 1,173 | 0,202 | Três passam |
| Candidato/app8 | 1,269 | 0,205 | Três passam |

Em `reference-b13-app7-1`, a captura do peer 1 teve **p99 1,0943 ms > 1 ms**, em 600 amostras; p95 0,4795 ms. Essa reprovação individual permanece mesmo com os demais resultados aprovados. Os gates relativos de tick contra B1.3 passaram nesta célula. O runner retornou **2**; as outras 17 células B1.5 não foram iniciadas. O resultado não fecha a matriz integral.

### SCALE

Foram concluídos **18 ensaios, correspondentes a nove pares e 36 JVMs verificadas**: N/N, N/L e N/P a 10 Hz. Os valores abaixo são bordas superiores dos buckets agregados, em ms; a aprovação exige também cada execução individual.

| Perfil | Owner p99 | Lag p99 | Captura p95/p99 assento 0 | Captura p95/p99 assento 1 | Soma p99 | Codec p99 assentos 0/1 | Resultado |
|---|---:|---:|---:|---:|---:|---:|---|
| N/N | 1,311 | 0,786 | 0,328 / 0,459 | 0,393 / 0,459 | 0,786 | 0,459 / 0,459 | Aprovado neste recorte |
| N/L | 1,573 | 1,049 | 0,328 / 0,524 | 0,393 / 0,524 | 0,918 | 0,459 / 0,459 | Aprovado neste recorte |
| N/P | 1,049 | 0,786 | 0,459 / 0,655 | 0,524 / 0,655 | Sem amostras | 0,524 / 0,524 | Não aprovado; cobertura incompleta |

Em N/P, cada réplica candidata sofreu o DEADLINE esperado ainda no aquecimento. Durante a coleta, somente o assento saudável teve amostras: contagens de captura **(600,0), (0,600), (600,0)**; soma de captura dos dois **zero em todas**. A atribuição dos assentos varia pela ordem de admissão. Portanto, somar os histogramas pode preencher ambos os assentos com observações de consumidores saudáveis diferentes; isso não comprova medição do consumidor P. O codec agregado tem valores, mas o gate individual é inconclusivo nas três réplicas e impede o aceite.

Uma repetição N/P também reprovou o gate conservador de captura: a borda superior de p95 foi 0,524288 ms, acima de 0,5 ms. A quantização não permite afirmar que o percentil físico excedeu o limite; essa é uma reprovação do oráculo conservador. Owner e agenda passaram nas três réplicas e no agregado; houve zero sequências de três ciclos acima do tick. O runner retornou **2**, interrompendo as outras 15 células SCALE.

## Classificação dos critérios

| Categoria | Parecer delimitado |
|---|---|
| Absolutos aprovados | Gates individuais e agregados SCALE N/N e N/L a 10 Hz; owner/agenda N/P a 10 Hz. Candidatos B1.5 app7/app8 passaram a célula N/N a 10 Hz. Sem aprovação global das matrizes. |
| Absolutos reprovados | Captura p99 da referência B1.3 na primeira execução. Gate conservador de captura N/P também não atendido; ressalva de quantização acima. |
| Inconclusivos/não executados | Captura dos dois peers e codec por peer em N/P; demais perfis/frequências; soaks críticos e saudável; memória pós-GC, heap retido e descritores/threads após cinco segundos de quiescência na JVM viva. |
| Controle de repetibilidade | Baseline contra si mesma, sem valor de comparação histórica. Owner: N/N três controles dentro do orçamento; N/L dois inconclusivos pelos buckets e um dentro; N/P três dentro. Captura/codec N/P têm a lacuna de cobertura descrita. |
| Comparação histórica indisponível | SCALE-005.1 continua indisponível. A substituição metodológica foi expressamente aprovada; nenhum resultado comprova ausência de regressão perante 005.1. |
| Relativos para alterações futuras | **+max(10%, 0,5 ms)** contra SCALE-005.2-LOCAL/60312c0c. Nenhuma alteração futura de produção foi ensaiada nesta rodada; comparação consigo mesma não aprova esse requisito. |

Os **100 ciclos anteriores** foram reaproveitados exclusivamente como evidência funcional: 200 participantes distintos, 200 terminais completos de quatro impactos e 200 recibos, com teardown lógico completo. A regressão JVM17 anterior de 264 testes também foi preservada, sem repetição. Não foram somados a testes novos. A prova dirigida anterior de escrita bloqueada/justiça permanece funcional; não substitui a campanha prolongada condicionada. Os oito pontos pós-GC anteriores continuam insuficientes para demonstrar estabilização e os limites de memória.

Como os diagnósticos não passaram, não foram iniciados os três soaks por perfil N/P e P/P, o saudável de 30 minutos nem os complementos físicos condicionados ao aceite. Os limites permanecem: owner p99 <33,333 ms; lag p99 ≤3,33 ms e nenhuma sequência de três ciclos atrasados; captura por peer p95 ≤0,5/p99 ≤1 ms, soma p99 ≤2 ms; codec p99 ≤2 ms; memória ≤1 MiB e ≤64 KiB/min em regime comparável; teardown físico/heap conforme contrato.

## Reprodução, evidências e continuidade

Comandos da raiz; scripts e destinos pertencem a esta rodada, sem sobrescrita de evidência:

```powershell
python -B .task-checkpoints/ALPHA-SCALE-005-2/freeze-approved.py
wsl -d Ubuntu -- bash .task-checkpoints/ALPHA-SCALE-005-2/homologacao-final-20261130-01/run-final-02.sh
python -B -m unittest discover -s tools/server_quality -p test_scale_acceptance.py -v
```

`freeze-approved.py` já foi executado e recusa destino existente; não é comando de atualização da baseline. `attempt-02/progress.json` e seus logs preservam os argv completos. A chamada SCALE contém `--provenance-manifest`, `--reference`, `--driver` e `--candidate`; B1.5 contém `--historical-sources`, `--shared-resources`, `--repetitions 3`, `--include-application8` e `--diagnostic-complete-pairs`. Relatórios individuais, histogramas, CSVs, GC/safepoints e origens carregadas estão preservados. `SHA256SUMS` e a verificação adicional selam os artefatos novos.

A menor continuidade proposta é um recorte diagnóstico para reconciliar a geração de pressão N/P com a janela contratual de medição, mantendo prazos, capacidade e limites; os dados atuais não autorizam preencher métricas faltantes ou aprovar a célula. A captura B1.3 também exige fechamento antes de retomar sua matriz. Não há evidência que autorize corrigir produção ou atribuir os desvios a GC, JIT ou preempção específicos.

Não houve instalação, infraestrutura externa, commit, push, reset ou clean. A reversão das ferramentas é limitada aos hunks acima e aos dois arquivos novos; baseline e evidências devem ser preservadas. O relatório pessoal anterior foi mantido. Nenhuma capacidade TCP foi promovida.
