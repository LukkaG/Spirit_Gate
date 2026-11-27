# ALPHA-002-B1.3 — Codec e preparação da negociação

23/11/2026 — America/Sao_Paulo. Continuidade autorizada após B1.2.

## Entrega deste checkpoint

Implementados envelopes/schema 1 e layout plano G/K/P da aplicação 8:
Proof23, CutPart24, Ack25 e Refusal26. Envelope V1 e MAX_FRAME4096 preservados.
O transporte **recusa app8 antes da admissão**, com recusa própria da aplicação
nova: captura/codec não constituem suporte integral. Negociação com sucesso,
publisher, ledger, write-complete e tratamento de ACK permanecem na B1.4.
Nenhum cliente, renderer, asset, save, POM ou publicação foi alterado.

## Arquivos

- `server/src/main/java/com/projetok/multiplayer/PresentationProtocol.java`:
  mensagens novas, cabeçalho comum, parser e limites canônicos.
- `server/src/main/java/com/projetok/multiplayer/PresentationCutCodec.java`:
  serialização plana, validação cruzada G/K/P e uma montagem limitada.
- `server/src/main/java/com/projetok/multiplayer/Protocol.java`:
  novos tipos permitidos e dispatch23–26; layouts1–22 intactos.
- `server/src/main/java/com/projetok/multiplayer/LocalSimulationServer.java`:
  recusa explícita pré-admissão de8 enquanto o suporte integral estiver ausente.
- `server/src/test/java/com/projetok/multiplayer/PresentationProtocolTest.java`:
  141 testes novos, incluindo 128 casos gerados determinísticos de roundtrip.

## Contrato implementado

Proof44/Ack48/Refusal13 bytes no fio, respectivamente40/44/9 body. Fragmentos
têm payload≤3971 e body≤4096. G≤5297, K≤1201, P≤839; até4 fragmentos e7337
bytes lógicos. A prova dos tetos usa payloads sintéticos; não afirma que todos
os máximos conservadores coexistam em um estado real de gameplay.

G reutiliza os valores públicos atuais e o encoding existente de Sheet, sem
aninhamento de frames. K mantém os encodings atuais e exclui os marcadores
legados de thunder_5. P usa identidade efêmera/geração, clocks locais e
fronteira; recibos não inventam centro ou dados ausentes no schema terminal.

Counts/lengths/schema/flags/tipos/textos são limitados antes da alocação de
payloads declarados. Booleanos do canal novo são canônicos sem alterar o
parser legado. Roster e físico devem coincidir; ativo tem participante único,
geração atual, centro físico, idade válida e fronteira coberta. Não há chave
ativa e terminal simultaneamente. Recibos podem citar participante fora do
roster atual. UNAVAILABLE/cut0 é recusado antes de produzir bytes.

Montagem só retorna depois de G/K/P inteiros e coerentes. Duplicatas idênticas
não geram nova aplicação nem renovam prazo; divergentes são recusadas. Hash e
região não mudam no mesmo contexto, tick/fronteira não regridem e contexto
maior exige RESET_BASELINE e corte novo. O fence de autoridade/contexto/corte
observado sobrevive à perda/timeout do lote incompleto. Corte expirado não é
reativado por duplicatas; o primeiro baseline completo continua exigindo RESET.
O consumidor B2 ainda deve decidir frescor/renderização e a aplicação/ACK.

O timeout de montagem é o valor de ensaio500ms, injetável nos testes. Não é
homologação de SLA ou confirmação de NORMAL/CANCELADA por tempo de parede.

## Testes e evidências

```powershell
python -B tools/server_quality/run_quality.py --mode test --offline --tests PresentationProtocolTest,ProtocolTest,ProtocolBoundaryTest,SkillProtocolTest,ServerHandshakeDeadlineTest,Alpha002B12OwnerCaptureTest,Alpha002B1ExecutionStateTest,Alpha002LightningTest,RpgSkillEngineTest,RpgSkillCatalogTest,Alpha002LightningSessionTest --output .task-checkpoints/ALPHA-002-B-CONTINUIDADE-20261123/b13-05
```

Rodada final: **388 testes, zero falhas, zero erros, zero ignorados**, exit0.
Os141 casos novos verificam roundtrip sem perder G/K/P, idade local distinta
do tick global, teto/fragmentação, parser malformado/truncado, booleano estrito,
duplicatas, roster/centro incompatíveis, timeout/fences/reset e recusa TCP
loopback de8 sem admissão. Os restantes247 são regressões existentes,
incluindo B1.1/B1.2, física, catálogo, sessão, protocolo e deadline do handshake.

Foram usadas as referências WIO de oráculos e a skill property-based-testing
para orientar invariantes. Não foi adicionada biblioteca de testes. A amostra
gerada não é prova exaustiva do domínio nem campanha de fuzzing/shrinking.

Goldens6/7: os18 frames canônicos capturados antes do patch foram serializados
novamente e comparados byte a byte com sucesso. Evidências em `b13-05/`:
summary.json, test.log, XMLs, legacy-6-7.hex e preservation.json, sob
`.task-checkpoints/ALPHA-002-B-CONTINUIDADE-20261123/`.

Rodadas intermediárias preservadas, sem somar reexecuções: b13-01/02 falharam
na compilação de uma fixture por chamada incorreta de construtor; corrigida
usando a assinatura pública real. b13-03 passou386 e b13-04 passou387; depois
foram acrescentadas as provas de fence/RESET até a rodada final388.

Revisão independente somente leitura encontrou continuidade de contexto,
booleano K e unicidade de participante em ativos; todos receberam correções
e testes. Revisão adicional do fence após timeout encontrou a exigência de
RESET até o primeiro baseline completo, também corrigida e testada.
`git diff --check` passou. Não houve commit, push ou instalação de dependência
no runtime; a instalação das ferramentas do agente foi uma autorização separada,
registrada em `docs/agent/FERRAMENTAS-E-SKILLS-20261123.md`.

## Pendências e reversão

B1.4 continua autorizada e pendente: habilitação integral opt-in de8, admissão,
proof pós-Welcome, filas/claim atômicos, ledger32, inbox4, conclusão de write,
ACK exato e drenagem de recibos DEGRADED. Nenhum ACK recebido da rede libera
slots hoje; nenhum consumidor novo de produção está ativo. B1.5/campanha,
B2/B3 e homologação física C também permanecem pendentes.

Reversão: retirar somente os tipos/dispatch23–26, os dois arquivos de codec,
os testes novos e o ramo de recusa própria de8. Usar as cópias anteriores de
Protocol/LocalSimulationServer em `before/`, após conferir mudanças posteriores.
Preservar B1.1/B1.2, documentos/evidências e trabalho alheio; sem reset/clean
global ou troca de binário com peers vivos.
