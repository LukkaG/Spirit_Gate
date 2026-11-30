# ALPHA-SCALE-004B: protocolo TCP e integração experimental

Encerramento em 30/11/2026. SERVER, CRÍTICO, AGENT-OPT-002. Branch `beco`, HEAD `a10335e0fd9b6294a13e278e0b39715176627fc8`. Checkout inicialmente modificado; trabalho anterior preservado.

**Implementado e testado em loopback, exclusivamente com dois participantes TCP SCALE.** Contrato final autorizado: aplicação9/schema1/**revisão2**, com contextos individuais e NOT_DESTINED. A revisão1 é recusada explicitamente. **Aceitação final: 518 testes, zero falhas, erros ou skips.** Não constitui homologação de capacidade ampliada, dois PCs/Radmin, GUI ou publicação.

## Contrato final e decisões autorizadas

O responsável aprovou a004A.1 e a implementação da004B; em30/11 aprovou contextos de observação individuais e, depois de avaliar os deltas deste relatório, a revisão2 e a emenda NOT_DESTINED. Os relatórios004A/004A.1 permanecem históricos, sem reescrita.

| Elemento | Contrato final implementado |
|---|---|
| H | Envelope1, opcode32..56, schema1, revisão2;6B, inteiros big-endian |
| I | Autoridade UUID compartilhada; contexto de observação individual:u64 e sua geração:u64;32B |
| Stream interno | Identidade própria, uma instância e sequência global por mundo; viagens não recriam mundo, motor ou retenção |
| D | Participante:u32/geração autoritativa:u64; não é autenticação de conta/save |
| OFFER |195B; flags no offset189=1, bit0 NOT_DESTINED obrigatório; demais bits recusados |
| Digest | SHA256(bytes2..37 concatenados com70..194); comparação exata, incluindo revisão/I/hash/orçamentos/flags |
| NOT_DESTINED | EVENT_PAGE kind3: prefixo29B com D do próprio destinatário e tick0, seguido de through:u64;37B |
| Cursor | Fato destinado exige próxima sequência; intervalo explícito excluído avança até through; salto sem marcação continua sendo lacuna |
| Recibos | Eventos, snapshot e terminal independentes; nenhum confirma o outro |
| RESUME | Mesma conexão e nonce atual, corte/fronteiras/digest exatos, bootstrap aplicado, replay e terminais elegíveis quitados |

NOT_DESTINED não contém ator de origem, região alheia, skill, coordenadas, vítima, dano ou execução. A classificação ocorre exclusivamente no owner autoritativo, com região do fato conservada na captura e região do consumidor imutável durante cada observação. A mudança de região não reclassifica fatos antigos. Registros destinados, inclusive obrigatórios, continuam no replay normal. A exclusão regional solicitada não acrescenta AOI por distância/células.

`count` conta registros wire, não sequências globais atravessadas por um intervalo. `pendingEvents=head-ack` no STATUS mantém a contagem de posições globais pendentes; não afirma que todas sejam fatos de gameplay destinados. Métricas de drenagem separam fatos destinados confirmados de sequências excluídas confirmadas.

Na viagem/respawn: parar novos comandos daquela observação, drenar seus canais e execuções elegíveis com o prazo restante, selar o head antigo, liberar token/mailbox/buffers antigos, executar a ação pelas validações atuais do mundo e abrir apenas o novo contexto individual. Fluxo na mesma conexão: OFFER → ACCEPT → WELCOME com nonce/baseline novos → bootstrap atômico → recibos → RESUME. Conteúdo já validado e com o mesmo hash é reutilizado; não é transferida dívida antiga. Uma ação recusada por colisão, alcance ou outra regra permanece recusada e reabre a observação na região efetiva. O ator e sua sequência de pedidos continuam, sem duplicar o mundo.

O stream segue compartilhado e os demais participantes continuam jogando durante a drenagem. Uma execução iniciada depois do head selado não vira obrigação do contexto antigo. Mensagens/ACKs antigos são descartados antes da mailbox; as closures também reconferem o contexto no despacho. Falha de recuperação encerra individualmente como IRRECOVERABLE/UNFULFILLED, sem ACK sintético. Diagnósticos finitos de perda permanecem distintos de recursos vivos.

## Gates

| Gate | Resultado e prova |
|---|---|
|1 Codec | Implementado. Controles32..56, oferta/aceite/digest, G/K/P, fragmentos, páginas de eventos/terminais, recibos, RECOVER/STATUS/RESUME/CLOSE, I/D/nonce. Golden literal independente de OFFER/recibo; fixtures anteriores reutilizadas; round-trip de todos os controles e tipos de fatos. Testes de truncamento, u32/overflow, comprimentos/contagens/índices, UTF-8 inválido, enums/flags/bools, NaN, duplicatas/divergência, mistura de cut/contexto/hash, cauda e revisão1. Limites conferidos antes dos buffers de montagem. |
|2 Consumidor | Headless independente, aplicado antes de qualquer recibo. G/K/P atômicos; cursor por sequência; ledger terminal independente; página terminal desconhecida espera comprovação pelo replay sem ACK; janela finita de duplicatas. Testes com33 términos/replay antigo, snapshot atrasado, terminal antes do evento, callback que falha/cruza prazo, CLOSED/GAP/IRRECOVERABLE e contexto descartado. |
|3 Transporte | Opt-in separado: `ScaleTcpServer.experimentalLoopback`, com `ScaleTcpClient`. Somente loopback/C=2, sem ativação no servidor/launcher legado. Writer próprio, watchdog de I/O separado e owner30Hz sem socket/write/espera de ACK. Mailbox8/dispatch4, inbox4/controles4, reservas de negociação/sessão, um pending e um inFlight de snapshot, uma página por canal, teardown idempotente. |
|4 TCP real | Dois clientes reais aplicando antes dos recibos; terceiro recusado; movimento/colisão, combate, Quatro Relâmpagos com quatro HITs terminais e terminal normal em ambos, morte/respawn do jogador, recibos, atraso/sem leitura/sem ACK, reentrada com identidade distinta, shutdown. Viagem individual, viagens opostas/retorno, privacidade regional, ACK antigo e falha de recuperação do viajante sem interromper o outro. |
|5 Instrumentação | Medidos owner/lag/captura/busca/página/codec/write/RTT/recibos, backlog, ledger compartilhado e dívidas por consumidor, heap/RSS/GC/alocações e bytes reais de aplicação. Servidor e gerador em JVMs distintas; ensaios de atraso0/100/250ms e microfixture de busca. Limitações abaixo. |

Prazos testados: negociação absoluta2s, bootstrap10s, montagem500ms, recuperação absoluta5s e watchdog candidato de escrita5s. O watchdog visita conexões a cada10ms; encerramento permite até100ms para a tentativa finita de controles, sem atrasar a remoção autoritativa. Teste com conteúdo sintético grande e receive-buffer pequeno comprovou escrita de socket efetivamente bloqueada, fechamento por watchdog e continuidade do outro participante.

READY/ACTIVE só são consumidos depois da conclusão das escritas de END/ACTIVATE; ACK de snapshot também respeita a conclusão da escrita correspondente. Não basta retirar um controle da fila para considerá-lo escrito. Bootstrap, montagem e recuperação não renovam por duplicata, fragmento, ACK parcial ou PONG.

Orçamentos C=2: sessões2; negociações2; até4 pares físicos de threads de transporte, liberados somente ao terminar ambas as workers; R512/81920B lógicos; L32 para ativos reservados+términos retidos. G4521/K97/P154/M4772B, payload de fragmento≤3971 e body≤4096. Cadência escolhida10Hz, owner30Hz. Caps estruturais não são tamanho de heap nem garantia de coexistência de todos os máximos no conteúdo real.

## Arquivos e compatibilidade

Fontes novos em `server/src/main/java/com/projetok/multiplayer/`:

- `ScaleProtocol`, `ScalePageCodec`, `ScaleCutCodec`, `ScaleAssembly`: wire/validação/montagem.
- `ScaleConsumer`, `ScaleDeliveryMapper`: aplicação e classificação regional antes do writer.
- `ScaleTcpServer`, `ScaleTcpClient`, `ScaleMetrics`: transporte experimental e medição.

Alterações localizadas em seis fontes anteriores: `RpgSessionWorld` (conteúdo/captura privada SCALE e energia com relógio próprio), `SharedRpgEncounter` (gerações reais dos atores), `ScaleEventStream` (região, selagem, páginas terminais em voo e diagnóstico), `ScaleSessionLaboratory` (ponte owner/mailbox), `ScaleCommandMailbox` (descarte por contexto) e `ScaleReservations` (renegociação individual com o mesmo orçamento finito).

Nove fontes novos de teste/suporte: `ScaleProtocolTest`, `ScaleConsumerTest`, `ScaleRegionalStreamTest`, `ScaleContextReservationTest`, `ScaleTcpTest`, `ScaleTcpDeadlinesTest`, `ScaleTcpWorkloadTest`, `ScaleWorkloadMain` e `ScalePageSearchCostTest`.

Protocol, GameplayProtocol, SkillProtocol, PresentationProtocol, PresentationCutCodec, PresentationChannel, PresentationConsumer e LocalSimulationServer têm SHA256 idêntico à cópia inicial da004B. A regressão executou aplicações6/7/8 e golden/Netty/fuzz de regressão existentes. As novas entradas em RpgSessionWorld são exclusivas do laboratório; não ligam SCALE nos construtores operacionais. As alterações anteriores de RpgSkillEngine/CoopWorld/LocalSimulationServer e governança foram preservadas.

## Execução e evidências

Temurin17.0.20.1+1, Maven3.10.0, Windows10 amd64. Wrapper `tools/server_quality/run_quality.py` inspecionado, offline, cópias/homes/logs temporários sob o workspace, Java headless. Foram excluídos exportadores de imagens, NetworkSkillPresentationTest, saves, ORG-03/D33 e laboratórios de persistência193–196.

| Rodada | Testes | Falhas/erros/skips | Escopo |
|---|---:|---|---|
| final-regression |513|0/0/0| Regressão ampla anterior aos últimos guardas de bootstrap/status |
| final-state |38|0/0/0| Codec/consumidor/contextos/TCP/prazos e três processos de medição |
| final-codec-adversarial |11|0/0/0| Reforço de metadados/overflow/truncamento |
| final-metrics-ledger |17|0/0/0| Codec/região, quatro impactos, ledger compartilhado e medição separada |
| content-guard-before |1|1/0/0| Reproducer: cinco capturas indevidas com READY/ACTIVE prematuros |
| content-guard-after |13|0/0/0| Reproducer corrigido e regressão TCP/prazos |
| **final-acceptance** |**518**|**0/0/0**| **Estado final completo: regressão legada/laboratórios afetados e todos os testes novos, incluindo medição** |

As rodadas se sobrepõem e não são somadas. Perfis internos30/50 presentes na regressão anterior são laboratórios em memória, não conexões TCP promovidas nesta tarefa.

Comando final executado na raiz; para repetir, escolher outro `--output`, pois o wrapper recusa sobrescrita:

```powershell
$env:TEMP=(Resolve-Path .task-checkpoints/ALPHA-SCALE-004B/tmp).Path
$env:TMP=$env:TEMP
$env:JAVA_TOOL_OPTIONS='-Djava.awt.headless=true -Djava.io.tmpdir='+$env:TEMP
$sgTests=(Get-Content -Raw -Encoding utf8 .task-checkpoints/ALPHA-SCALE-004B/tests-acceptance.txt).Trim()
python -B tools/server_quality/run_quality.py --mode test --offline --tests $sgTests --output .task-checkpoints/ALPHA-SCALE-004B/final-acceptance
```

Evidências em `.task-checkpoints/ALPHA-SCALE-004B/`: summaries/XMLs/logs por rodada, `tests-acceptance.txt`, `metrics-acceptance.json`, `before/`, `manifest.json`, `delta.patch` e `lint/`. O manifesto delimita o delta desta tarefa frente ao checkout já modificado, incluindo hashes legados. Logs JVM nativos usam Cp1252; os JSONs de métricas foram extraídos pelos prefixos ASCII, sem alterar bytes nem a validação UTF-8 do protocolo.

## Métricas preliminares

Três JVMs servidor novas, uma por atraso, apenas C=2/loopback. Dois clientes Aetheri reais escolhem domínio e lançam leque+chuva, respeitando energia/cooldowns. Cada ensaio dura aproximadamente4,6s do processo servidor. São52 fatos únicos compartilhados,104 aplicações/104 confirmações pelos dois observadores e14 recibos de páginas; nenhuma confirmação substitui aplicação. Backlog e ledger terminam zerados.

A emulação atrasa o retorno de EVENT_RECEIPT/PONG em slots finitos e continua lendo/aplicando. Não é RTT de rede física/netem nem sliding window. Estado e terminais têm canais independentes.

| Métrica, ms | Atraso0 | Atraso100 | Atraso250 |
|---|---:|---:|---:|
| Owner média / máximo |1,512 /28,243|1,408 /28,340|1,483 /28,093|
| Scheduler lag máximo |15,206|16,065|15,857|
| Captura média / máximo |0,456 /16,965|0,394 /14,565|0,511 /20,575|
| Busca de página média / máximo |0,014 /1,732|0,016 /2,698|0,016 /2,835|
| Construção de página média / máximo |0,243 /2,625|0,221 /2,370|0,220 /2,360|
| Codec média / máximo |0,479 /4,158|0,506 /5,111|0,428 /4,213|
| Write média / máximo |0,097 /0,404|0,087 /0,270|0,094 /0,900|
| RTT PING/PONG médio |33,661|150,765|305,073|
| Oferta→recibo de evento, média / máximo |32,493 /52,229|152,073 /183,268|311,053 /342,067|

A latência do recibo inclui busca/construção, codec/write, aplicação/retorno e serviço pelo owner. Páginas esparsas e roteiro finito drenaram nos três ensaios; isso não mede taxa sustentável. Com uma página em voo, a espera por recibo reduz a drenagem disponível sob RTT. O limite ideal24 por ciclo não remove essa dependência. Terminais exigem recibos individuais: a quota4 controles/ciclo limita a≤120 recibos/s por consumidor antes da competição com outros controles; não foi demonstrada drenagem de720 terminais/s.

| Métrica de processo/volume | Atraso0 | Atraso100 | Atraso250 |
|---|---:|---:|---:|
| Bytes escritos servidor / frames completos lidos gerador |87100 /86326|87100 /87100|87100 /87100|
| Pico backlog global agregado |32|48|48|
| Heap servidor, MB decimal |12,230|12,254|12,207|
| RSS servidor, MB decimal |82,702|83,665|85,160|
| RSS processo gerador/JUnit, MB decimal |1102,938|1103,217|1106,887|
| Alocações owner / writers, MB |8,771 /9,531|8,798 /9,530|8,788 /9,537|
| Alocações thread do gerador, MB |7,760|7,813|7,787|
| CPU processo servidor / gerador, s |1,531 /0,125|1,234 /0,031|1,219 /0,031|
| GC servidor, coleções / ms acumulados |1 /2|1 /3|1 /2|

RSS vem de Get-Process por PID e não foi substituído por heap. O gerador compartilha JVM com a suíte/Jazzer e seu histórico de alocações; seu RSS não representa mínimo de um cliente. Alocações de owner/writers não abrangem todas as threads do servidor. Bytes escritos são contados no SocketOutputStream após chamadas concluídas, incluindo prefixo e excluindo TCP/IP; frames completos lidos são medidos separadamente. Diferenças na coleta incluem bytes em voo/buffer; escrita parcial que falha não tem contagem exata garantida.

No ensaio específico de Quatro Relâmpagos, o ledger compartilhado atingiu1 slot/32; as dívidas dos consumidores atingiram2, uma por observador, e ambos terminaram em0. O workload de leque/chuva não gera esses terminais e não é ensaio de saturação do ledger.

Busca O(CR): microfixture C=2,1000 rodadas de aquecimento e5000 medidas, cursor no head. Para retenções0/52/512, médias por consumidor foram284/437/1285ns. Dados sintéticos medem somente busca/alocação de página, não emissão legal ou TCP; máximos variam com JIT/escalonamento. Em C=2, essas amostras não justificaram trocar a estrutura. Acesso por sequência seria um anel/indexação direta, validando a sequência completa por slot e geração para distinguir evicção; pode evitar a varredura até o head, mas não foi implementado nem validado para30/50.

Uma rodada anterior (`final-metrics-ledger`) registrou owner máximo35,175ms, acima de33,333ms. A aceitação final não repetiu esse pico; isso não prova resolução de uma causa nem teto determinístico. Séries curtas, instrumentadas e sem aquecimento controlado não homologam estabilidade, heap máximo, frescor250ms ou capacidade ampliada.

## Revisão, falhas e limites

O principal implementou/testou; um `sg_reviewer` read-only revisou pacotes delimitados conforme AGENT-OPT-002. Encontrou e foram corrigidos: comparação exata de hash/digest; limites privados; truncamento de campos; teto de seis atores; prazo pósdecode/callback; retomada com dívida terminal; replay fora da janela; snapshot atrasado; ponte de geração antes da mailbox; timeout em frame parcial; RESPAWN/contexto; obrigação posterior ao head selado; monitor de shutdown. A última conferência dos guardas de bootstrap e CLOSED/GAP não apontou novos P0/P1/P2. O revisor não executou testes. Sem dispensa de revisão ou mudança global de ferramentas/modelos.

Também corrigidos por inspeção/teste: snapshot/recibos aguardam escrita efetiva, validação consistente com um único contrato por frame durante troca de contexto, contadores sem wrap, energia SCALE sem teto legado de tick e preservação da versão local capturada, sem reparar dados inválidos.

PMD7.29, regras existentes:89 alertas nos seis fontes anteriores;269 nos15 fontes finais; exit4 em ambos, zero erros de análise/configuração. Incluem threads/volatile/sincronização deliberados, identidade de owner, buffers de memória e recursos com ownership transferido. Não se declara lint limpo nem se substitui confinamento ao owner por estruturas concorrentes para satisfazer heurísticas. Aplicadas inspeções de lógica, segurança, desempenho, texto e documentação; `git diff --check` sem erros. Registro de correções em `logs/analises/20261130-alpha-scale-004b.md`.

Falhas intermediárias preservadas: compilação de lambda em `codec-1`; aritmética da fixture terminal173 versus150B em `codec-2`; comparação incorreta entre tick global e local em `tcp-2`; viagens com chegada ocupada/fora do alcance em `tcp-2/3`; gerador que bloqueava a leitura do cliente saudável e fixture de morte inadequada em `tcp-4`; fixture com7 atores de conteúdo e RECOVER incoerente após suprimir ACK em `tcp-isolation-death-1`. Foram corrigidas as fixtures/gerador, sem alterar dano, cooldown, alcance ou colisão. O defeito real de READY/ACTIVE prematuros foi reproduzido antes do patch, como descrito acima. Um teste adversarial de totalSeção teve offset corrigido de115 (D) para107 (u32), reforçando prova de overflow; não foi apresentado o teste anterior como prova desse campo.

Sem GUI/HUD integrado ou homologado, dois PCs/Radmin, launcher nativo, soak/carga longa, perfis TCP acima de dois, alteração dinâmica/publicação de conteúdo ou autenticação/persistência de conta. C1.1 e C2 do plano Alpha continuam independentes; B1.5/C1.1 não foram contornados. Java17/Maven/TCP, owner30Hz, gameplay, offline/Coop, saves, assets, ORG-03/D33 e distribuição preservados. Sem instalação, serviço externo, Cloudflare/VPS, exposição pública, commit, push, reset ou clean. Monitor apenas consultado: status gravado sem pendências/falhas; não iniciado/configurado.

## Rollback localizado

Encerrar o servidor experimental e aguardar `terminated()`. Remover somente os nove fontes novos de produção e os nove testes/suportes listados acima, se não houver dependentes posteriores. Reverter apenas os hunks desta004B nos seis fontes anteriores comparando `before/` e `delta.patch`; arquivos anteriormente untracked, como ScaleEventStream/ScaleSessionLaboratory, já existiam e não devem ser apagados integralmente. Preservar alterações do checkout anteriores à004B e os contratos/evidências004A/004A.1. Reexecutar a regressão legada após reversão. Não há release, binário ou serviço externo publicado a reverter; não usar restauração global de HEAD/reset/clean.

Próximo passo sugerido, sem iniciar: perfil prolongado de estabilidade/owner/memória mantendo C=2 antes de qualquer decisão de promoção. A entrega atual não autoriza capacidade TCP ampliada.
