# ALPHA-002-B1.4: transporte e ACK

Data: 23/11/2026. Checkout: branch `beco`, HEAD `11f4cbe`, com alterações
locais preservadas. Este relatório atualiza o estado operacional descrito
na entrega B1.3; não altera seus registros históricos.

## Resultado local

A aplicação 8 dispõe de negociação, publicação de cortes e ACK no servidor,
habilitada exclusivamente pelo opt-in explícito já existente no construtor
de teste de `RpgSessionWorld`. Os construtores de produção continuam com o
núcleo desligado por padrão. Sem suporte integral, a aplicação 8 recebe
recusa tipada antes da admissão. Com suporte, recebe Welcome, Proof,
bootstrap de conteúdo e, depois de RESUME, cortes completos G/K/P.

A autorização explícita do usuário para B1.2 e etapas subsequentes cobre
esta execução. As restrições históricas de avaliação presentes na política
geral não substituem essa autorização específica. Não houve instalação,
commit, push, release ou publicação nesta etapa.

## Implementação

| Arquivo em `server/src/main/java/com/projetok/multiplayer/` | Alteração |
| --- | --- |
| `PresentationChannel.java` (novo) | Lote pendente substituível, claim atômico, conclusão de escrita, ledger de até 32 descritores, inbox de 4 ACKs, janela deslizante de 30 ACK/s e recuperação após drenagem. |
| `LocalSimulationServer.java` | Integração owner/reader/writer, Proof após Welcome, ACK fora da fila de comandos, suspensão no BEGIN e cadência independente do tick congelado. |
| `PresentationOwner.java` | Referências por descritor, exposição confirmada, descarte de reservas nunca expostas, ACK de terminais exatos e renovação de contexto visual drenado. |
| `SessionSimulation.java` | Métodos opcionais de negociação, escrita, descarte, confirmação, pressão e recuperação, com defaults sem suporte. |
| `RpgSessionWorld.java` | Delega operações ao owner; aplicação 8 herda explicitamente as capacidades de skills. |
| `Protocol.java` | Helper enumera somente aplicações 7/8 para skills; formatos legados preservados. |
| `PresentationSnapshot.java`, `PresentationCutCodec.java` | Motivo LEDGER serializado como razão 2, sem ampliar schema ou limites. |

O writer reivindica um DTO imutável e escreve todos os seus fragmentos antes
de iniciar outro lote. Só a conclusão bem-sucedida de write/flush permite ao
owner marcar o descritor como publicado. ACK antecipado aguarda essa prova;
falha de escrita não confirma entrega. Claim, substituição e conclusão usam
um único estado atômico, evitando uma janela em que um lote em voo pareça
ausente. Controles podem passar entre lotes.

O owner não faz operações de socket, disco ou espera pelo writer. Reader
deposita ACKs numa caixa separada e limitada; writer não acessa o mundo,
slots ou ledger. O teto global existente de mensagens continua incluindo
ACKs. Excesso visual descarta somente o ACK entrante e incrementa contador.

ACK precisa corresponder à autoridade, ao contexto, ao corte e à fronteira
de um descritor exato publicado naquela conexão. Só libera os terminais
contidos nele. ACK de ATIVA não libera o resultado futuro. A poda de
descritores anteriores solta referências, mantendo a dívida de execuções
efetivamente expostas. Substituição anterior ao claim pode retirar uma
reserva exclusivamente pertencente ao lote nunca exposto.

Ledger cheio produz DEGRADED/LEDGER/ACK_INELIGIBLE, preservando dívidas.
Retomada exige ACK publicado válido, ausência de slots devidos e writer
ocioso comprovado atomicamente. Recibo pendente não é descartado para
forçar reset. O novo contexto exige RESET_BASELINE. Essa recuperação é
visual: não reinicia gameplay nem reativa um engine FAILED. Falha do
receptor permanece DEGRADED/ENGINE_FAILED, mesmo após drenar o ledger.

## Testes e evidências

```powershell
python -B tools/server_quality/run_quality.py --mode test --offline --tests PresentationChannelTest,PresentationTransportTest,PresentationProtocolTest,Alpha002B12OwnerCaptureTest,Alpha002B1ExecutionStateTest,Alpha002LightningTest,Alpha002LightningSessionTest,RpgSkillEngineTest,RpgSkillCatalogTest,ProtocolTest,ProtocolBoundaryTest,SkillProtocolTest,ServerHandshakeDeadlineTest,LocalServerTest,NetworkRobustnessTest,RpgReconnectIsolationTest --output .task-checkpoints/ALPHA-002-B14-20261123/final-02
```

Resultado final: **408 testes, zero falhas, zero erros, zero ignorados**.
Java 17, Maven offline, cópia isolada, personagens e conteúdo em memória.

Os 11 novos testes de componente verificam ACK antecipado nas duas ordens,
write que falha, duplicatas, identidades inválidas, troca de contexto em voo,
claim/substituição com latches, retenção terminal, saturação de 32 descritores,
inbox e taxa separadamente. Também verificam ausência de recuperação sem
ACK, preservação de recibo pendente e impossibilidade de recuperar um engine
FAILED, com término físico e cooldown preservados.

Os dois novos testes TCP verificam Welcome/Proof/bootstrap, sequência
ATIVA/NORMAL da mesma execução, liberação do recibo por ACK e continuidade
dos frames G/K do peer 7 durante coexistência com peer 8. O congelamento
real causado pelo bootstrap de um segundo peer conserva tick físico e
continua produzindo cortes com identificadores crescentes.

Os 18 frames canônicos 6/7 capturados antes da implementação foram
serializados novamente e comparados byte a byte: todos idênticos.
O inventário anterior de 663 arquivos confirma apenas as alterações de
produção listadas acima, nenhum arquivo removido e preservação do engine
B1.1 nesta etapa. Testes novos estão em `server/src/test/java/com/projetok/multiplayer/`.

Evidências em `.task-checkpoints/ALPHA-002-B14-20261123/`: cópias/hash em
`before/`; resultado final em `final-02/summary.json`, `test.log`, XMLs,
`legacy-6-7.hex` e `preservation.json`. Rodadas intermediárias não são
somadas: `component-01` falhou na compilação de fixture por acesso a método
restrito; corrigido sem ampliar a API do engine. `component-02` passou 398;
`tcp-01` passou 9. `final-focus` encontrou nome incorreto de accessor num
assert novo; corrigido para a assinatura real. `final-01` passou 408; a
revisão subsequente corrigiu um assert que exigia coerência G/K inexistente
no transporte legado. O teste agora verifica avanço de cada fluxo, sem
impor um contrato novo ao peer 7. `final-02` valida esse ajuste.

Revisão independente `sg_reviewer`, somente leitura, não encontrou P0/P1
reproduzível. Revisão WIO dos testes retornou KEEP e recomendou comprovar
o fluxo legado durante coexistência; a recomendação foi implementada e
validada na rodada final. Foram aplicadas as referências de nível de teste,
oráculos, doubles e fixtures. Revisões não substituem execução de testes.

`git diff --check` passou. PMD 7.29.0 analisou os oito arquivos de produção
com o ruleset existente, gerando `pmd-b14.xml`: 136 alertas, zero erros de
análise/configuração, processo com saída não zero por alertas. Não foi
declarado lint limpo. A triagem incluiu mapas restritos ao owner, identidade
de referências usada no CAS, limpeza explícita com null, uso de threads
fora de ambiente J2EE e recursos do transporte/codec. Não foram aplicadas
correções automáticas ou supressões gerais para eliminar os alertas.

## Limitações e reversão

Esta entrega comprova componentes e TCP loopback, sem consumidor de
produção ou renderização novos. Não comprova socket fisicamente congestionado,
campanha prolongada de desempenho/heap, rede Radmin, duas máquinas ou
launcher nativo. Métricas existentes de fila de saída legada não representam
o novo mailbox; a campanha B1.5 deve medir esse canal diretamente.

B1.5 permanece pendente de execução da campanha e entrega das evidências
quantitativas do contrato. B2/B3 e homologação física C também permanecem
pendentes; o êxito desta rodada não comprova esses estágios. O núcleo
continua desligado por padrão e nenhum cliente, renderer, asset, save ou
persistência foi modificado.

Reversão: após encerrar os peers do ensaio, retirar somente os hunks B1.4,
`PresentationChannel.java` e os dois testes novos, comparando com `before/`
e preservando alterações posteriores. Não usar reset/clean global nem
substituir binários com sockets ativos. Próxima etapa autorizada: B1.5.
