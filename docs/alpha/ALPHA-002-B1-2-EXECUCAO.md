# ALPHA-002-B1.2 — Owner e captura coerente: checkpoint local

23/11/2026 — America/Sao_Paulo.

## Autorização e alcance deste checkpoint

O responsável autorizou iniciar B1.2 e seguir subsequentemente pelas outras
etapas. A continuidade está autorizada, sem necessidade de repetir aprovação
das mesmas microetapas. Isso supera o encerramento histórico da B1.1 antes
de B1.2; não revoga invariantes, decisões C/D ainda indefinidas ou proibições
de instalação, publicação, push/commit e operação destrutiva.

Este checkpoint entrega B1.2. **B1.3–B1.5, B2, B3 e C permanecem pendentes**;
a autorização não é evidência de execução. Não existe trabalho automático
em segundo plano iniciado por este documento.

## Resultado e arquivos

O owner passa a ter captura interna opt-in de G/K/P, identidades efêmeras,
gerações e contextos fora de Session/RevisionCandidate. Os construtores atuais
continuam com essa capacidade desativada. Não foi negociada aplicação nova.

| Arquivo | Alteração |
| --- | --- |
| `server/src/main/java/com/projetok/multiplayer/PresentationSnapshot.java` | DTO imutável de físico/recursos/lifecycle, roster, fronteiras e disponibilidade |
| `server/src/main/java/com/projetok/multiplayer/PresentationOwner.java` | Ownership, gerações/contextos, captura, reservas e retenção limitada |
| `server/src/main/java/com/projetok/multiplayer/RpgSessionWorld.java` | Construtor explícito de ensaio e integração de join/leave/step/revisão/respawn/revive/editor |
| `server/src/main/java/com/projetok/multiplayer/SessionSimulation.java` | Defaults sem suporte para outros backends; captura/reserva internas separadas |
| `server/src/main/java/com/projetok/rpg/RpgSkillEngine.java` | Liberação de vínculo por instância após terminalização, sem reset de contador ou FAILED |
| `server/src/test/java/com/projetok/multiplayer/Alpha002B12OwnerCaptureTest.java` | 13 casos determinísticos novos de owner/corte/capacidade |
| `server/src/test/java/com/projetok/rpg/Alpha002B1ExecutionStateTest.java` | Três casos adicionais de reentrância da liberação de vínculo |

### Identidade e lifecycle

- Autoridade efêmera, geração, contexto, corte e fronteira são alocados fora
  dos objetos restauráveis da revisão. O retorno ao mesmo hash/objeto recebe
  novas gerações e contextos. Não há persistência nem identidade de save usada
  como autoridade de apresentação.
- Leave terminaliza antes de liberar o binding; IDs crescentes de conexões
  novas não esgotam permanentemente as duas vagas de vínculos correntes.
- Respawn e revive de Luz recebem nova geração mesmo no mesmo RpgWorld.
  Terminais da geração antiga continuam devidos ao outro observador que já
  tinha reservado a execução.
- Revisão e visita administrativa cancelam a execução antiga antes de perder
  as referências necessárias. A transação de RevisionCoordinator foi preservada.
- Freeze permite corte novo sem avançar ticks do mundo nem chamar
  indiscriminadamente skills.tick. Estado que precisa de reconciliação não
  certifica FULL. Não há avanço físico provocado pela consulta.

### Captura, reserva e disponibilidade

G/K/P e roster são copiados na mesma thread e invocação. Apenas a ficha e as
recargas do destinatário são incluídas. A captura não publica, não confirma
write e não torna ACK elegível. A reserva é operação separada, imediatamente
antes da futura exposição; cortes invalidados por mutação ou contexto são
recusados por inteiro.

Cada observador tem até 18 slots. Um ativo reservado converte no mesmo slot
para terminal; não precisa de nova vaga. Com 16 ou mais terminais, novas
reservas FULL são recusadas e o canal entra em pressão, sem cortar listas,
apagar dívidas ou impedir casts. A prova de saturação chega a 17 terminais
com dois ativos previamente reservados. Não foi implementada drenagem/ACK:
é responsabilidade da B1.4, assim como liberar reservas de lotes substituídos
que comprovadamente nunca foram expostos.

FAILED do engine continua definitivo. Não se recria engine em revisão,
respawn ou reset para reativá-lo. Cortes ficam DEGRADED/ENGINE_FAILED; não
se fabrica terminal perdido nem FULL vazio. Obrigações conhecidas permanecem
até abandono explícito do contexto. Não há retry/recuperação automática.

Exaustão previsível da fronteira reserva crédito terminal ao aceitar ATIVA.
Bloquear novos anúncios não bloqueia o processamento de terminais já devidos.
Exaustão de corte/contexto/geração produz resultado interno UNAVAILABLE, com
cut zero e publishable=false: **não é um lote e não pode ser serializado pelo
futuro codec**. Essa representação não reutiliza um cutId publicável. Consultas
após exaustão não podem continuar removendo gameplay ou apagando cooldowns.

## Baseline e preservação

Branch `beco`, HEAD `11f4cbe`. Preservados o trabalho da B1.1, a ativação de
autonomia, os documentos Alpha e demais mudanças locais. Antes do patch,
foram capturados hashes de 655 arquivos de fontes/testes/documentos Alpha e
cópias dos arquivos críticos no diretório novo de evidências.

Diretório: `.task-checkpoints/ALPHA-002-B-CONTINUIDADE-20261123/`.

`preservation.json` confirma que, dentre os arquivos preexistentes inventariados,
somente engine, RpgSessionWorld, SessionSimulation e o teste B1.1 foram
modificados nesta etapa. Os arquivos novos estão enumerados acima.
Protocolo, transporte, cliente, renderer, assets, saves, persistência e a
transação de publicação não foram alterados. Os hashes não constituem
inventário integral de assets, dados pessoais ou todos os ignorados.

## Testes executados

Java 17, Maven/cache existentes, sem instalação ou download. Mesmo wrapper
isolado inspecionado na B1.1, com home/logs/build dentro da cópia e sem
exportadores de imagem ou laboratórios de persistência.

```powershell
python -B tools/server_quality/run_quality.py --mode test --offline --tests Alpha002B12OwnerCaptureTest,Alpha002B1ExecutionStateTest,Alpha002LightningTest,RpgSkillEngineTest,RpgSkillCatalogTest,Alpha002LightningSessionTest --output .task-checkpoints/ALPHA-002-B-CONTINUIDADE-20261123/b12-04
```

Rodada final: **233 testes, zero falhas, zero erros, zero ignorados**, exit 0.

| Classe | Casos |
| --- | ---: |
| Alpha002B12OwnerCaptureTest | 13 |
| Alpha002B1ExecutionStateTest | 93 |
| Alpha002LightningTest | 13 |
| RpgSkillEngineTest | 104 |
| RpgSkillCatalogTest | 8 |
| Alpha002LightningSessionTest | 2 |

Casos novos: equivalência do default, mesmo corte G/K/P, freeze, captura sem
reserva sem dívida retrospectiva, leave com outro observador, IDs novos,
restauração do mesmo hash, FAILED após revisão, thread estrangeira, respawn,
captura obsoleta, revive real, crédito terminal/exaustão e pressão sem bloquear
gameplay. O caso de geração esgotada verifica consultas repetidas sem apagar
cooldown/execução recém-aceita.

Rodadas intermediárias preservadas: b12-01 (225/zero), b12-02 e b12-03
(232/zero cada). Não somar reexecuções. A revisão encontrou bordas além da
cobertura inicial; foram corrigidas e receberam testes antes da rodada final.

Os 18 frames canônicos legados 6/7 foram serializados e decodificados antes
de qualquer patch no protocolo e comparados depois da B1.2: byte a byte
idênticos. Gerador/fixtures em `before/GoldenWire.java`,
`before/legacy-6-7.hex` e `b12-04/legacy-6-7.hex`. Cobrem Hello6/7,
Welcome, criação, físico, sessão, combate, gameplay, atributos, energia,
revisão/comando/conteúdo, pedido de mundo/gameplay/skill, estado skill e erro.
Não é prova exaustiva de todas as entradas possíveis ou de tráfego TCP.

Revisões independentes somente leitura acompanharam o patch e suas bordas.
Foram corrigidos: oferta física obsoleta, descarte de terminal na exaustão,
reutilização de cutId máximo e limpezas repetidas após esgotar gerações.
Parecer final sem P1 remanescente nos deltas revisados; não substitui execução.
`git diff --check` passou.

## Limites e sequência autorizada pendente

- B1.3: codec/fragmentação e negociação opt-in; rejeitar UNAVAILABLE/cut zero
  antes de produzir wire. Os 18 golden bytes já estão disponíveis.
- B1.4: claim/troca atômicos, caixa de conclusão de write, ledger32, inbox4,
  validação de ACK exato e publicação de recibos DEGRADED sem novos anúncios.
  Não usar reserve(FULL) como único gate do caminho de drenagem.
- B1.5: testes TCP/matriz e campanha quantitativa com evidência nova. Não
  substituir campanha/medição por contagem de JUnit ou janela256 de diagnósticos.
- B2/B3: consumidor de produção, frescor e efeitos ainda não alterados; usar
  recursos aprovados e tratar escolhas visuais/de produto ainda abertas.
- C: dois PCs/Radmin/launcher nativo dependem de ambiente e execução reais.

Não foram executados novos TCP, GUI, Radmin, benchmark, launcher ou publicação.
O status antigo do monitor foi consultado; não prova processo ativo nem ausência
de erros. Não houve atendimento dos logs históricos fora do escopo.

## Reversão localizada

Após conferir alterações posteriores, retirar somente os hunks de B1.2,
os dois tipos de apresentação novos, o teste de owner e os três casos de
release adicionados ao teste B1.1. Usar as cópias `before/` como referência,
preservando integralmente os hunks de B1.1 e as mudanças de governança.
Não usar reset/clean global, restaurar saves ou trocar binário com peer ativo.
