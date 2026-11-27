# ALPHA-002-B1.1 — Implementação e evidências locais

22/11/2026 — America/Sao_Paulo.

## Autorização atual

O responsável autorizou nesta conversa: “pode seguir com o proximo passo,
e o b1.1 já esta autorizado a continuar!”. Essa ordem posterior supera a
restrição histórica de somente avaliação registrada no AGENTS, no plano e na
avaliação B1.1. Não autoriza B1.2–B1.5, B2, B3 ou C automaticamente.

A retomada utiliza as skills `spiritgate-autonomous-server` e
`spiritgate-multiplayer-verification`. Os documentos anteriores são preservados
como histórico. A implementação e os testes descritos abaixo estão entregues
localmente; o núcleo continua desativado na construção atual do servidor.

## Decisão específica aprovada

O responsável aprovou expressamente **FAIL-CLOSED DA OBSERVABILIDADE, SEM
INTERROMPER O GAMEPLAY**, superando a decisão pendente da seção 8 da avaliação.
RuntimeException do receptor é capturada exclusivamente na fronteira de
notificação. A primeira falha invalida permanentemente o canal nesta instância,
produz diagnóstico finito sem mensagem/stack privados e impede novos anúncios.
NORMAL/CANCELADA internos e limpeza física continuam independentes da entrega.

Não há retenção para entrega, retries, filas assíncronas, persistência,
reconexão ou reativação automática. **Não se garante recebimento do terminal
após falha.** Garantias de integração/recuperação do owner pertencem à B1.2,
que não foi iniciada. Falhas reais do cálculo autoritativo e Error da JVM
continuam propagando.

## Arquivos e comportamento implementados

- Produção: `server/src/main/java/com/projetok/rpg/RpgSkillEngine.java`, com
  tipos aninhados, lifecycle opt-in e default desativado; preservar assinaturas
  atuais e contratos físicos/legados.
- Teste novo:
  `server/src/test/java/com/projetok/rpg/Alpha002B1ExecutionStateTest.java`.
- Não editar RpgWorld, owner, wire, cliente, POM, assets ou saves por conveniência.
- Evidências novas em `.task-checkpoints/ALPHA-002-B1.1-20261122/`, dentro
  do workspace. Cada rodada deve usar subdiretório novo, sem sobrescrita.
- Reversão futura somente dos hunks e testes de B1.1, preservando ALPHA-002-A,
  a ativação da autonomia e os documentos Alpha preexistentes.

No engine, foram acrescentados construtor opt-in com receptor síncrono,
`ExecutionBinding`, `bindExecution`, DTOs imutáveis e `readLifecycle` com
DISABLED/READY/NEEDS_RECONCILIATION/FAILED. READY não certifica cobertura FULL
do mundo. A identidade é explícita, efêmera e independente do save; o contador
do binding sobrevive a remove/clear e falha sem wrap na exaustão.

O registro específico de LightningField observadas cobre referências fora de
pending/work; não é um histórico nem uma fila de entrega. Há no máximo dois
vínculos/execuções observados. O limite não bloqueia casts físicos. Substituir
o objeto-contador da geração corrente é recusado. A legitimidade das gerações
anteriores e a admissão real continuam responsabilidade do futuro owner.

ATIVA é anunciada depois do enqueue físico. NORMAL é fixada somente após o
laço autoritativo retornar; invalidações fixam CANCELADA uma única vez. A
notificação ocorre após fixar o resultado e a limpeza do token usa finally e
comparação por instância. Entradas mutantes do engine recusam reentrância do
callback antes de alterar estado; consultas puras permanecem disponíveis.
O receptor deve respeitar a thread proprietária e não mutar referências de
mundo capturadas externamente: esta interface não é um sandbox.

## Baseline TESTADO

Branch `beco`, HEAD `11f4cbe`. Preservadas as alterações preexistentes de
governança e os 15 documentos Alpha não rastreados. Java Temurin 17.0.20.1;
Maven 3.10.0. Não existe POM na raiz; o wrapper usa o POM próprio de qualidade.

```powershell
python -B tools/server_quality/run_quality.py --mode test --offline --tests Alpha002LightningTest,RpgSkillEngineTest,RpgSkillCatalogTest --output .task-checkpoints/ALPHA-002-B1.1-20261122/baseline
```

Resultado: **125 testes, zero falhas, zero erros, zero ignorados**, exit 0.
Evidência: `baseline/summary.json`, `baseline/test.log` e os três XMLs em
`baseline/test-reports/`, sob o diretório de evidências acima.

O wrapper foi inspecionado antes da execução. Fontes, build, recursos, home e
logs de teste ficam na cópia isolada; somente as três classes selecionadas
foram executadas. Revisão independente confirmou a seleção. Não foram
selecionados exportadores de imagens ou laboratórios de persistência.

## Validação final TESTADA

```powershell
python -B tools/server_quality/run_quality.py --mode test --offline --tests Alpha002B1ExecutionStateTest,Alpha002LightningTest,RpgSkillEngineTest,RpgSkillCatalogTest,Alpha002LightningSessionTest --output .task-checkpoints/ALPHA-002-B1.1-20261122/implementation-03
```

Resultado desta rodada: **217 testes, zero falhas, zero erros, zero ignorados**,
exit 0. Inclui compilação de produção/testes Java 17 na cópia isolada.

| Classe | Testes |
| --- | ---: |
| Alpha002B1ExecutionStateTest | 90 |
| Alpha002LightningTest | 13 |
| RpgSkillEngineTest | 104 |
| RpgSkillCatalogTest | 8 |
| Alpha002LightningSessionTest | 2 |

Os 90 casos novos cobrem exceção no início/normal/cancelamento, resultado
imutável e duplicatas, ausência de retry/reativação, privacidade e um único
diagnóstico, 24 combinações de reentrância, descartes e referências destacadas,
clocks local/global distintos, morte injetada no deadline, contadores e gerações,
dois participantes e isolamento dos tokens, recusa do terceiro vínculo,
invalidação seguida de cast recusado, falha real do ledger e Error não capturados,
e equivalência das outras 39 técnicas com receptor saudável versus default.

A fixture nova avança mundo e engine sem IA, conforme seu comentário; o caso
de morte na borda usa dano diretamente injetado. Não afirmar ataque real da IA
nesse teste. As regressões preexistentes complementam a física/controles.

As rodadas intermediárias foram preservadas, sem somar reexecuções ao total:
`implementation-01` executou 174 casos, com 3 falhas e 2 erros nas fixtures novas;
`implementation-02` falhou na compilação do teste por nome de lambda em conflito.
Foram corrigidos dano fora do limite, mundo sem encontro, troca de domínio
administrativa, referência de mob após viagem, expectativa sem avançar tick e
nome local. As asserções de combate não foram relaxadas. Os 125 testes antigos
passaram já na primeira rodada de implementação.

Evidências: `implementation-03/summary.json`, `test.log` e cinco XMLs em
`test-reports/`, sob o diretório de evidências. O log contém avisos esperados
de falhas sintéticas de receptores distintos; cada engine registra uma vez.

## Revisão e preservação VERIFICADAS

Revisão independente somente leitura realizada sobre engine e testes, incluindo
as correções incrementais. O único achado P1 foi uma fixture de dano inválido,
corrigida. Foram incorporadas as sugestões de cobertura de dois participantes,
cast recusado após invalidação e outras 39 técnicas. Parecer final sem novos
bloqueadores; a revisão não substitui os resultados JUnit acima.

`git diff --check` passou. Manifesto SHA-256 de 657 arquivos preexistentes em
`before/sha256.json`: somente RpgSkillEngine e este relatório foram alterados
nesta implementação. Preservados todos os demais fontes/testes, contratos de
protocolo, documentos Alpha, AGENTS e plano técnico no estado anterior à B1.1.
O teste novo é adicional. Essa afirmação não é inventário integral de assets,
saves ou todos os ignorados do workspace.

## Reversão localizada

Conferir mudanças posteriores antes de reverter. Retirar apenas os hunks do
lifecycle em RpgSkillEngine, restaurando o conteúdo correspondente da cópia
`before/RpgSkillEngine.java`, e retirar o teste novo. Preservar ALPHA-002-A,
as mudanças de governança anteriores e as evidências, sem reset/clean global.
Nenhum rollback de banco/save ou alteração de peers é necessário: o construtor
default permaneceu desativado e o owner não foi modificado.

## Limites da evidência

O resultado comprova o núcleo opt-in isolado e as regressões selecionadas,
incluindo sessão em memória. Não comprova entrega a cliente, ACK, owner real,
gerações reais de admissão, recuperação ou observabilidade confiável após falha.
Nenhum TCP, GUI, dois PCs/Radmin, benchmark ou launcher nativo executado.
Nenhuma instalação, publicação, commit ou push. Protocolo, owner, cliente,
renderer, assets, saves e persistência não foram modificados nesta tarefa.
O status antigo do monitor declara pendentes vazios, mas não comprova ausência
de erros atuais; os seis TXT foram inventariados sem atendimento fora do escopo.

Próximo passo apenas sugerido: definir o contrato B1.2 de ownership, geração e
tratamento de FAILED. Depende de nova autorização; não iniciar automaticamente.
