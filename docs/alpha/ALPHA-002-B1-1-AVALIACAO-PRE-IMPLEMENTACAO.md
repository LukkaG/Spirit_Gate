# ALPHA-002-B1.1 — Avaliação pré-implementação do engine e ciclo de vida

22/11/2026 — America/Sao_Paulo. **SOMENTE AVALIAÇÃO DOCUMENTAL. IMPLEMENTAÇÃO NÃO INICIADA NEM AUTORIZADA.**

## 1. Resumo executivo e autorização

O pedido atual aprova as recomendações do [adendo B1.0](ALPHA-002-B1-ADENDO-FECHAMENTO.md) como **baseline técnico de ensaio**, incluindo alternativa I G/K/P, identidade efêmera, resultado único e preservação de 6/7. Essa aprovação supera o estado anterior de “aguardando decisão” dos documentos, sem reescrevê-los; não demonstra desempenho nem autoriza código, testes ou ativação. Nesta rodada é permitida exclusivamente a criação deste MD. Não executar o [rascunho anterior](ALPHA-002-B1-PROMPT-IMPLEMENTACAO-RASCUNHO.md), B1.2–B1.5, B2, B3 ou C.

**Síntese técnica:** os pontos físicos de início e fim existem e permitem observação localizada. O engine não tem identidade de apresentação nem resultado cancelado interno transferível. `cancel()` também é usado no sucesso; `session(...)` pode invalidar a execução antes de um cast acabar recusado; `work` pode ficar fora de `pending`; e o prazo físico pode expirar antes de uma morte processada pelo encontro impedir a resolução normal. O desenho abaixo separa esses casos sem mover o corpo ou mudar o laço de dano.

**Gate recomendado: NÃO APTO para autorizar o patch B1.1 neste momento.** Há desenho viável para núcleo opt-in e testes com stub, sem implementar owner. Porém precisa de decisão explícita sobre a falha da entrega interna ao observador: callback inesperadamente recusado/falho não pode apagar terminal nem passar a interromper combate. A solução mínima recomendada e a alternativa estão na seção 8. Isso é uma lacuna operacional específica desta interface, não reabertura da direção C ou dos parâmetros B1.0. Não existe impossibilidade estática demonstrada de separar NORMAL de limpeza; tampouco se encontrou necessidade de mudar wire, UI ou IA.

Classificação usada em todo o documento:

- **V — VERIFICADO EM CÓDIGO:** leitura estática dos métodos indicados no HEAD abaixo; não significa execução.
- **P — PROPOSTO PARA IMPLEMENTAÇÃO FUTURA:** contrato, assinatura conceitual, sequência ou teste ainda inexistente; exige revisão/autorização.
- **H — REPORTADO HISTORICAMENTE:** declaração de relatório anterior, não reproduzida nesta rodada.
- **N — NÃO TESTADO:** não há prova executada do novo comportamento, tamanho, desempenho ou interleaving.

As tabelas de desenho/testes são P/N mesmo quando fundamentadas numa referência V. Caminhos/linhas referem-se ao checkout; IDs L e F são referências deste relatório, não novas TASKs.

## 2. Baseline revalidado, governança e fontes

| Item | Evidência de leitura |
| --- | --- |
| Raiz | `C:/Users/lucas/Documents/GitHub/Projeto-K` |
| Branch / HEAD | `beco` / `11f4cbe5cc4586e0ea2744f97951c671941f2491`, conferidos por Git; coincidem com a referência anterior |
| Estado inicial | `git status --short`:14 MDs não rastreados listados abaixo; nenhum diff rastreado; `git diff --stat` e `git diff --check` sem saída |
| Destino permitido | `docs/alpha` existente; o nome deste entregável não existia. Nenhum diretório adicional necessário |
| Preservação | SHA-256 dos18 arquivos alpha preexistentes capturados em memória, sem arquivo auxiliar/checkpoint; Git não cobre a integridade de ignorados |
| Monitor | `logs/README.md` e `logs/monitor/status.json` consultados; status antigo, pendentes/falhas vazios; não prova processo ativo ou ausência de erros atuais; nenhum atendimento externo |
| Governança | `AGENTS.md`, skill `.agents/skills/spiritgate-server-engineer/SKILL.md` e Plano Diretor `.task-checkpoints/CORUJAO-IX/TASK-223/user-directive.txt`, seções2,7,9,13–15. O pedido atual restringe testes/checkpoints históricos à futura autorização |

Alterações anteriores a preservar integralmente, todas sob `docs/alpha/`:

```text
ALPHA-002-B-GATE-COMPATIBILIDADE.md
ALPHA-002-B-GATE-CONTRATO-PROPOSTO.md
ALPHA-002-B-GATE-RELATORIO-DECISAO.md
ALPHA-002-B-GATE-TESTES-PLANEJADOS.md
ALPHA-002-B-INTEGRACAO.md
ALPHA-002-B-VISUAL-RELATORIO.md
ALPHA-002-B-VISUAL-TESTES.md
ALPHA-002-B1-ADENDO-FECHAMENTO.md
ALPHA-002-B1-COMPATIBILIDADE-E-LIMITES.md
ALPHA-002-B1-CONTRATO-DETALHADO-PROPOSTO.md
ALPHA-002-B1-PLANO-SERVIDOR-PROTOCOLO.md
ALPHA-002-B1-PLANO-TESTES.md
ALPHA-002-B1-PROMPT-IMPLEMENTACAO-RASCUNHO.md
ALPHA-002-B1-RELATORIO-PARA-APROVACAO.md
```

Os quatro documentos A são documentos anteriores rastreados e também foram preservados. Fontes documentais consultadas nesta sessão: adendo B1.0; seis B1; quatro B-GATE; contrato visual A e três A-SERVER; três documentos B de diagnóstico. Precedência: pedido atual→código vigente→baseline de ensaio aprovado→planos históricos. A proposta histórica de retirada/92ticks não se aplica. O Plano Diretor originalmente cita intangibilidade/materialização como pontos de auditoria, não como obrigação de restaurar a física defeituosa superada pela frente A.

Referências estáticas usadas a seguir. Prefixo J=`server/src/main/java/com/projetok/`; R=`server/src/test/java/com/projetok/rpg/`; M=`server/src/test/java/com/projetok/multiplayer/`.

| Ref. | Arquivo / classe / método / linhas e conclusão V |
| --- | --- |
| F1 | `J/rpg/RpgSkillEngine.java:119–218`, cast: validações, `session` antes de skillReady/cooldown, débito em 182, ready em 183, exclusão de emit genérico para CIRCULAR_DASH em 185, criação/enqueue de LightningField em 218; retorna true em 252 |
| F2 | Mesmo arquivo `:675–692`, LightningField: token instalado em 679, marcador legado em 683; advance verifica owns, duração e resolved; laço em 688; cancel+emit em 689; cancel só limpa token |
| F3 | Mesmo arquivo `:294–307`, tick: remove incompatíveis antes de copiar pending; work local em 300, predicado301–302, guarda last em 303; retorno false de advance não reencaminha; ramo inválido não chama cancel |
| F4 | Mesmo arquivo `:330–343/:698–703`, remove/clear/session: removem sessão/pending/eventos; remove/clear cancelam somente pending; session pode chamar remove por troca de mundo/domínio/região; não há registro de lifecycle independente |
| F5 | Mesmo arquivo `:87–104/:288–290/:410–418/:784–786`: Session possui ready, mundo/domínio/região, não geração; Pending possui last/player/world/skill/região; clock global separado; emit tem buffer16 e sequência própria |
| F6 | `J/rpg/RpgWorld.java:105–128`, FixedLightning/skillBeginLightning/skillEndLightning/skillOwnsLightning/skillFixedExecution: token por referência, região/domínio/deadline; fixed usa ticks<until e owns deliberadamente não usa prazo; End só limpa token correspondente |
| F7 | Mesmo arquivo `:236–243/:529–551/:630–645/:650–664`, receiveDamage/skillReady/skillSpend/skillTick/tick: imunidade finita, custo em décimos, relógio local, HP0 limpa controles mas não destrói fixedLightning; movimento consulta janela antes de ticks++; skillClearControls não limpa o token |
| F8 | `J/rpg/SharedRpgEncounter.java:42–62/:96–115`, join/leave/hit/stepRegion: até dois participantes, área suprime IA em 107; dano da IA em 114; hit/recompensas não chamam engine.remove/clear nem reentram em cast |
| F9 | `J/multiplayer/RpgSessionWorld.java:127/:159–188/:196–213/:230–245/:299–325/:357–372`, engine default, admissão, installRevision, skill, domínio/leave/viagem/respawn, step: ações normais bloqueadas na janela; installRevision chama clear antes de trocar mundo; ordem mundo→encontro→engine; freeze retorna antes dos passos |
| F10 | `J/rpg/RpgWorld.java:161–165/:337–357`, chooseDomain/enterEditorRegion/travel/returnHome: APIs diretas podem mudar região/domínio sem o gate de input da sessão; editor muda região sem remove imediato; retorno exige HP0 |
| F11 | `J/multiplayer/LocalSimulationServer.java:34–39/:114–116`, owner/closePeer/close: comandos/saídas processados antes de world.step; RuntimeException do ciclo grava failure, fecha servidor e reporta erro; fechamento global não chama skills.clear diretamente em RpgSessionWorld.closed (`:155`) |
| F12 | `J/rpg/RpgSkillCatalog.java:148–149`, definição thunder_5; `J/domain/entity/Position.java:3`, Position é record imutável: valores físicos atuais e centro podem ser copiados sem objeto mutável de mundo no DTO |
| F13 | `R/Alpha002LightningTest.java:20–48/:112–168`: fixture/advance, quatro impactos, lifecycle parametrizado, token substituído e sobreposição; `M/Alpha002LightningSessionTest.java:33–60` e `M/Alpha002LightningTcpTest.java:52–110`: testes existentes de sessão/TCP, somente lidos |
| F14 | `R/RpgSkillEngineTest.java:19–88/:380–441/:534–548/:649–689`: fixture,40 skills, ledger, físicas/markers, rejeição/lifecycle, LOS; `R/Task225MaterializationTest.java:34–145/:183–210`: câmara e cleanup; `:148–176` contém método que chama Files.createDirectories e Files.writeString |
| F15 | `J/multiplayer/Protocol.java:61/:72–127`, Actor e codec; `SkillProtocol.java:22–78`, Event/State e codecs: nenhum campo de execução/resultado novo. `RpgSkillEngine.java:28–64` TimingRead/readTiming possui identidade de personagem para outro contrato; **não reutilizar** como identidade de apresentação |

**H/N:** `ALPHA-002-A-SERVER-TESTES.md`, seção “Resultado final”, registra242 JUnit históricos; nenhuma reexecução aqui. Presença/leitura de F13/F14 não comprova lifecycle B1.1. B1-PLANO-SERVIDOR-PROTOCOLO, linha B1.1 (`:77`) e B1.2 (`:78`), delimita engine versus owner; B1-CONTRATO `:11–39/:59–63` define identidades/transições/clocks. Nenhum documento histórico é uma ordem ativa de implementação.

## 3. Mapa exaustivo do lifecycle no checkout

### 3.1 Início, transições e descarte

Todas as sequências de tratamento nesta tabela são **P/N**; a coluna “caminho” descreve o código V. “Antes de perder dados” refere-se ao registro/transferência internos futuros, não a emitir terminal no wire legado. Motivos exatos de leave/revisão nem sempre chegam ao engine: `remove(int)`/`clear()` não recebem causa. Preferir categoria pública genérica correta a causa inventada.

| ID / gatilho real e caminho V | Localização e instante P | Resultado esperado P | Duplicidade, legado e risco / teste futuro |
| --- | --- | --- | --- |
| L01 Cast recusado antes de session, F1:120–125 | Nenhuma execução nova | Nenhuma ATIVA/número observado | Não consumir ID por slot/mundo/mapa/nível inválido; T01-recusa |
| L02 session incompatível durante cast/basicArrow, F4:698–703/F1:126/F5; basicArrow:279 | Execução antiga em pending, possivelmente token do mundo antigo; cancelar antes de remove e recriar Session | CANCELADA da antiga; nova ATIVA somente se novo cast chegar ao fim | O novo cast pode depois falhar em energia/cooldown/skillReady. Sua recusa não desfaz cancelamento real da antiga. Sem terminal legado; T13-session |
| L03 Recusa em skillReady/cooldown/mira/alvo/movimento/custo, F1:131–182 | Ainda sem LightningField nova | Nenhuma ATIVA nova | Session já pode existir por126; isso não é execução aceita. T01-recusa/T25 |
| L04 Cast thunder_5 aceito, F1:182–218/F2:677–683 | Constructor instala token, emite início e depois pending.add; registrar somente após instalação/enqueue reais | INEXISTENTE→ATIVA, uma chave | Não usar emit como trigger; não mudar custo/ready. Falha antes de conclusão nunca publica ATIVA. T01 |
| L05 Tick válido antes do prazo, F3:303–306/F2:686–687 | work→pending, mesma execução | Mantém estado, sample local avança | last evita advance duplicado no mesmo tick; sem transição extra. T01 |
| L06 Término normal, F2:688–689 | Em work; após laço e resolved=true, antes de limpar token | NORMAL uma vez | cancel de cleanup não sobrescreve; marcador legado normal preservado, sem evento cancel adicional. T02 |
| L07 Perda/substituição do token, F2:686/F6:116–124 | Pending/work ainda pode conter campo velho; registrar ao primeiro ponto de reconciliação antes de descartá-lo | CANCELADA/token inválido | End(this) não limpa token novo. API direta de mundo é usada em fixture, não comando público de novo cast. T10 |
| L08 Mundo ausente/trocado no mapa, F3:295–298 | Primeira varredura ainda encontra pending | CANCELADA antes de remove; clock terminal do mundo antigo | Não herdar cooldown/identidade da Session recriada. Sem terminal legado. T12-parcial/T13 |
| L09 HP0, F3:297–298/F7:240–241 | Token pode continuar armazenado, mas fixed/owns falsos; remove antes de work | CANCELADA, nunca NORMAL só por prazo | Morte durante janela normalmente impedida; HP0 antecipado usa fixture. Morte em T+32 pelo encontro é possível, ver3.3. T03/T13 |
| L10 Região/domínio mudou, F3:298/F10 | Pending ainda original; mundo já incompatível | CANCELADA com região/domínio original preservado e sample do mundo ligado | Não atribuir nova identidade ao resultado velho. Via sessão normal há gate; API direta/editor/fixture têm outro alcance. T13 |
| L11 remove(int), F4:330–336, inclusive leave F9:299 | Pending e token; futuro registro vivo deve alcançar também item destacado em work | CANCELADA se ainda ATIVA, antes de apagar dados | Remove apaga eventos, não deve apagar transferência. Chamadas repetidas são no-op terminal. T03/T13 |
| L12 clear(), F4:340–343, installRevision F9:188 | Cada execução viva antes da limpeza global | CANCELADA por limpeza global, salvo NORMAL já fixado | Retenção futura do owner não é limpa pelo engine; troca de contexto é B1.2. STUN/ROOT: preservar a limpeza global preexistente, não generalizá-la ao cancel individual. T13 |
| L13 Domínio via gameplay F9:234–239 | Gate bloqueia jogador na janela; se chooseDomain realmente aceitar, remove segue após mudança | CANCELADA somente se houver execução antiga | Não inventar que troca de domínio é input permitido durante janela. Engine não conhece intenção que chegou depois da mutação. T13 fixture/session |
| L14 TRAVEL/RESPAWN aceitos, F9:314–325 | remove após ação; snapshot antigo da execução conserva centro/escopo | CANCELADA se não terminal | Janela bloqueia request normal; respawn exige morte. Novo worldTick não pode ser inferido por Event.tick. T13 |
| L15 Visita administrativa de região F9:302–308/F10:337–344 | Não chama remove na hora; engine percebe incompatibilidade no próximo tick | CANCELADA ao detectar; não fingir instante exato da mutação | Se freeze impedir tick, captura completa futura deve esperar reconciliação ou declarar indisponível; não implementar hook de editor aqui. T13, dependência B1.2 |
| L16 Predicado de work falso, F3:301–302 | Entrada já fora de pending; hoje simplesmente sai do laço | CANCELADA antes de abandonar a referência | Observar remove(pending) não basta. Propor ramo específico de LightningField + registro vivo, sem advance artificial. Alcance real do interleaving em3.2. T13-work |
| L17 advance retorna false por token inválido, F2:686 | Em work; remove do agendamento pelo retorno | CANCELADA exatamente uma vez | Cancel antecipado já registrado não reabre nem gera terminal duplicado. T10/T13 |
| L18 Mesmo tick/limpeza repetidos F3:303/F6:120 | Pode estar em pending, token ou referência antiga de fixture | Mesmo resultado, nenhuma nova versão/ID/dano | Depois de terminal, avanço atrasado retorna sem dano; não refazer emit normal. T02/T10/T13 |
| L19 Token novo com campo antigo ainda pending, F6:116/F13:143 | Registro atual deve terminalizar antigo sem atingir novo; campo antigo continua até reconciliação | CANCELADA antiga; nova execução real exige aceitação e chave próprias | Token Object de fixture não é segunda execução legitimamente aceita. O teste legado prova isolamento de token, não segunda ATIVA. T10 |
| L20 Exceção durante impactos, F2:688/F7:630–633/F11:39 | work pode desaparecer ao desenrolar stack; resolved ainda false se laço não concluiu | **Nenhum NORMAL fictício** | Política atual encerra autoridade por RuntimeException. Não continuar engine para repetir impactos parciais nem converter em cancelamento “limpo”. Falha encerra garantia do contexto; T02-exceção |
| L21 Exceção de construção/enqueue/evento legado, F1/F2 | Pode ocorrer após custo/ready/token, antes de cast retornar | Nenhuma ATIVA nova publicada antes de sucesso estrutural | Não introduzir rollback de dano/energia nem capturar OOM genericamente. Falha de autoridade existente, número reservado não reusado se escapou. T01-falha pré-anúncio |
| L22 Fechamento/queda do servidor, F11:116/F9:155 | Não há clear explícito obrigatório do engine no close atual | Garantia termina com autoridade/contexto; não prometer callback terminal em shutdown arbitrário | Não adicionar destruição de engine por thread do socket ou redesenhar close. Cleanup de owner/contextos é B1.2+. T13 limita-se a clear/remove explícitos |

**V/P:** não há outros escritores de fixedLightning no código principal além de Begin/End (F6); skillClearControls, morte, viagem e respawn não apagam esse campo diretamente. Também não há caminho thunder_5 para `skillReappear()`; o Dash de outra técnica usa-o em `RpgSkillEngine.java:669`. Consultas `state`, `events`, `readTiming` não são transições. Dormência do mundo/freeze não confirma término. Esses fatos delimitam a exaustividade da tabela ao código inspecionado, sem alegar controle de mutações via reflexão, erro de memória ou uso concorrente fora do contrato.

### 3.2 Work: risco contratual versus caminho efetivamente demonstrado

**V:** tick primeiro remove sessões incompatíveis, só então faz `work=new ArrayList<>(pending); pending.clear()`. O mapa passado por `RpgSessionWorld.skillPlayers()` é uma cópia local; chamadas legítimas de gameplay/leave/revisão ocorrem na mesma thread, fora de advance. Os Pending e SharedRpgEncounter.hit lidos não chamam remove/clear/cast de forma reentrante. Não se encontrou gatilho normal atual que troque esse mapa ou invoque remove entre a cópia e o teste de um LightningField dentro do mesmo tick. **N:** não foi reproduzida perda em produção; não descrever a guarda de301 como bug observado.

**P:** ainda é obrigatório cobrir o descarte existente e qualquer remove/clear com referência destacada. A interface de observação futura não pode tornar callback reentrante e criar a interleaving que hoje não foi encontrada. Recomenda-se um pequeno registro **somente das LightningField vivas**, independente de pending/work, e um ramo de cancelamento específico antes de descartar LightningField cujo predicado de work falhou. Não reordenar as outras 39 skills, não chamar advance para “resolver” uma entrada inválida, não trocar o mapa de Session. O registro também serve à consulta de estado ativo e é removido só após transferência terminal bem-sucedida, conforme política de falha a decidir.

Uma entrada já terminal pode continuar referenciada em work/pending até o laço terminar: guarda de resultado terminal deve tornar sua execução posterior inerte. Substituir um registro por player exige primeiro resolver a chave anterior e remover por comparação de instância/chave, nunca `remove(player)` cego depois de registrar a nova. Instância/token são guardas internas; não viram identidade wire.

**P — alternativa localizada:** guardar a lista work como referência de processamento temporária e fazer remove/clear consultarem pending+work com deduplicação. Isso evita registro separado, mas expõe o processamento genérico de todas as skills, precisa proteger iteração e dificulta consulta ativa fora de tick. O registro específico de LightningField é recomendado pelo escopo e pela consulta necessária; tamanho normal limitado às execuções dos dois participantes, sem histórico. Falhas de transferência não podem transformar esse registro num journal crescente (seções 4.5/8).

### 3.3 Expiração física antes de NORMAL: interleavings reais e sintéticas

**V — possível no fluxo normal:** em T+32 o mundo incrementa skillTick; fixedExecution passa a falso. SharedRpgEncounter pode então agir e causar HP0. O engine encontra HP0 na varredura inicial e chama remove antes de advance. Resultado futuro correto: CANCELADA na amostra T+32, zero impactos dessa execução; prazo decorrido não substitui laço concluído. Essa possibilidade segue F6–F9, sem medição. O teste determinístico proposto usa inimigo ofensivo com dano/HP preparados para a borda; deve registrar se o golpe foi produzido pela IA real ou diretamente injetado.

**V/P — outras situações:** remove/clear chamado diretamente após avanço do mundo e antes do engine também exige CANCELADA, mesmo com ator vivo e sample≥deadline. A API permite essa sequência em fixture; comandos de rede não se intercalam arbitrariamente no meio do passo owner. No fluxo normal válido, sem morte/invalidação, `owns` permanece verdadeiro em T+32 e advance resolve normalmente. Não antecipar NORMAL ao expirar fixed nem prolongar imunidade até advance.

**P — esclarecimento documental:** a frase do contrato B1 `:63` “engine completa os quatro impactos” descreve a execução ainda válida no terminal; sua máquina de estados `:33` e a invalidação por HP0 no código contemplam a exceção acima. Não transformar essa frase em obrigação de dano após morte. Se o responsável a interpretar como garantia incondicional, isso é **BLOQUEIO MATERIAL**: seria necessário decidir uma mudança de gameplay fora da B1.1; a recomendação é preservar a invalidação atual, não alterar o dano.

## 4. Especificação técnica mínima futura e fronteira B1.2

Tudo nesta seção é **P/N**. Nomes são conceituais, não reservados; não há patch aplicável ou classe nova criada.

### 4.1 Identidade e contadores

| Informação / fonte futura | Contrato mínimo B1.1 | Lifetime / limite / responsabilidade posterior |
| --- | --- | --- |
| authorityEpoch128, participantId32, participantGeneration64 | Receber binding explícito para o player/mundo esperado por uma porta interna opt-in; validar player e vínculo do mundo. Nunca sintetizar valores no construtor default | Autoridade e ciclo de participação são B1.2. Binding imutável identifica geração, não conta/salva/reconecta. Stub fornece constantes distintas nos testes |
| executionId64 positivo | Incrementar somente para uma execução thunder_5 realmente aceita/instalada; contador associado ao binding da geração, fora de Session.ready e fora dos objetos apagados por remove/clear | Binding pode conter contador privado do engine, mantido por referência pelo provedor futuro entre remove/clear da mesma geração. B1.2 descarta binding só ao abandonar geração/autoridade; não restaurá-lo por RevisionCandidate |
| Transição local | Versão1=ATIVA, versão2=terminal; estado terminal não muda. Essa versão finita ordena a própria execução | Não é fronteira global da autoridade. Evita apresentar um contador local como global ou usar Event.sequence |
| transitionFrontier global64 | Porta de observação entrega fatos síncronos na ordem do owner; **B1.2** atribui fronteira global no recebimento, inclusive entre engine/gerações | B1.1 não aloca cutId/contextEpoch/roster. O DTO de engine contém versão local; B1.2 conserva startTransition/terminalTransition no seu registro. Contador global não pode regressar em clear/revisão |

Não derivar chave de hash, domínio, nome, IP, UUID de save, TimingRead.identity, generation da vítima, Event.sequence ou Object.hashCode. A referência RpgWorld serve apenas para validar o binding no processo e não entra no DTO exportável. O owner futuro é responsável por fornecer geração nova quando ator/mundo/respawn exige; B1.1 não implementa esse lifecycle de participação. A versão local e a futura fronteira global são conceitos distintos, coerentes com a responsabilidade engine/owner do baseline.

**P — recusas e reserva numérica:** obter/reservar número apenas no ramo thunder_5 após validações existentes e sucesso de skillSpend, sem consultar provedor em todo cast recusado. Preparação opcional não pode impedir o cast físico. Número ainda não divulgado cuja instalação falhar não representa execução observada; não emitir ATIVA. Se um número tiver sido reservado e qualquer possibilidade de referência externa existir, queimá-lo, permitindo lacuna; nunca reciclar para “consertar” o contador. Posição recomendada da atribuição definitiva: depois da criação/token/marcador/enqueue legados concluídos e antes de publicar ATIVA e retornar true. Não alterar o retorno legado por falha do canal de observação; a política do canal está na seção 8.

**P — exaustão:** verificar antes do incremento; nenhum wrap/sentinela0 como chave válida. Esgotado executionId, não observar novos casts desse binding, marcar disponibilidade explícita inválida e continuar combate/custos/cooldown. Terminais de chaves já iniciadas continuam possíveis, pois usam versão2 sem consumir novo executionId. Retomar observação exige nova identidade legitimamente emitida pelo futuro owner, nunca incremento artificial de geração pelo engine. Fronteira global esgotada exige política de B1.2 que conserve capacidade de terminar anúncios já feitos (por exemplo reservar crédito terminal ao atribuir início), sem bloquear casts; não implementar contador global ou reset de observador nesta B1.1.

**P — limite de memória:** o engine não mantém mapa histórico de todas as gerações. O provedor possui no máximo os bindings necessários ao lifecycle corrente, e o campo vivo conserva seu binding antigo até terminal. Não guardar counters em `sessions` porque remove/clear a recriam. Não usar um Map eterno por geração para evitar reuso. No default desabilitado não há provedor, IDs ou registry de observação crescente; física/eventos atuais continuam.

### 4.2 DTOs de leitura e terminal

| DTO conceitual | Dados mínimos de engine B1.1 | Não produzido aqui |
| --- | --- | --- |
| ExecutionIdentity | authority, participant, generation, execution, copiados do binding/contador | Identidade persistente, prova de posse ou geração de vítima |
| ActiveExecutionView | Chave, skill implícita/constante thunder_5, centro Position/xy imutável, região/domínio originais, start/deadline/sample de skillTick, estado ATIVA, versão local1 | cutId, frontier global, hash, roster, cobertura FULL, recibos por observador |
| ExecutionTerminal | Mesma chave/escopo original, resultado NORMAL ou CANCELADA, terminalWorldTick, motivo público enumerado mínimo, versão2 | ACK, entrega ao cliente, lista de vítimas, credenciais ou texto de exceção |
| ExecutionObservationRead | Disponibilidade DISABLED/READY/NEEDS_RECONCILIATION/FAILED, cópias imutáveis dos ativos elegíveis | Não usar lista vazia sozinha para afirmar FULL ou ausência física |

Sample vem de `field.world.skillTick()` no instante da leitura no owner, não do clock global. TerminalWorldTick é o tick local **de resolução/detecção** no mundo ligado à execução; quando a API não observa a mutação no instante em que ela ocorre, não inventar tick exato retrospectivo. Centro/região/domínio de início permanecem no campo para cancelamento após viagem. Não guardar referência a world/Enemy/Socket no DTO.

Consulta proposta é pura: não termina execução, não avança simulação e não consulta eventos. Se prazo/token/mundo já não permitem ativo mas engine ainda não reconciliou, retornar NEEDS_RECONCILIATION, sem anunciar ATIVA inválida nem fabricar NORMAL/CANCELADA. O estado interno ainda não resolvido não é uma entrada de ativo válida no corte. B1.2 capturará depois do passo/invalidações finais; durante freeze com mutação administrativa pendente deve reconciliar lifecycle sem avançar física ou declarar indisponível. Essa integração não cabe em B1.1 e não é resolvida devolvendo FULL vazio.

### 4.3 Sequências exatas recomendadas

**Início:** manter F1 inteiro em sua ordem; construir LightningField com centro/start do mundo, instalar token e preservar emit do marcador; adicionar pending. Só depois confirmar binding e número observado, associar registro vivo e publicar ATIVA uma vez. Nenhum evento extra no buffer legado. Se uma referência antiga for encontrada no registro, ela deve ser terminalizada/transferida por sua própria chave antes de substituição; não limpar token novo. A futura observação é opt-in e não torna o constructor atual dependente de admissão/roster inexistente.

**NORMAL:** em advance, preservar verificação `skillOwnsLightning(this)` e duração; preservar o laço exatamente no ramo `!resolved`; só após todas as aplicações retornarem normalmente, `resolved` é verdadeiro e se fixa NORMAL na chave, com versão2 e tick local. Transferir resultado antes de remover registro/identidade. Fazer limpeza de token por referência e emit normal atual uma vez. `cancel()` posterior consulta resultado terminal e realiza apenas limpeza idempotente; não publica CANCELADA nem outra versão. O estado terminal impede avanço atrasado de repetir dano/emit. Laço completo sem vítimas ou com morte da vítima no primeiro hit ainda é NORMAL; não exigir quatro HITs.

**CANCELADA:** reconhecer invalidação por caminhos L02/L07–19 e transferir resultado antes de destruir referências. Se já terminal, preservar resultado. Se token novo ocupou o mundo, `skillEndLightning(this)` protege o novo; terminal velho não apaga registro novo. Nunca emitir marcador legado de sucesso para representar cancelamento; app7 continua com seu limite atual. `remove(int)`/`clear()` preservam assinatura/callers; motivo genérico REMOCAO/LIMPEZA/INCOMPATIBILIDADE/TOKEN_INVALIDO é suficiente quando causa específica não está disponível. Não inferir “logout” por HP ou “morte” por token perdido.

**Exceção de combate:** F2 não usa try/catch no laço, resolved só muda no fim; F11 encerra servidor por RuntimeException. Preservar essa política de autoridade: não declarar NORMAL fictício, não reexecutar impactos parciais, não prometer um terminal de sucesso na queda. Não transformar exceção em resultado CANCELADA que sugira ausência de dano parcial. O contexto não sobrevive à queda; não adicionar retry de combate. Falha de entrega do observador é outra categoria e não deve ser usada para provocar essa exceção de combate (seção 8).

**Relógio:** start/deadline/sample/terminal são da mesma RpgWorld; deadline−start=32. Engine.clock e Event.tick continuam globais/legados; não subtraí-los para obter idade. Freeze conserva idade; repetição de tick não altera versão; parede, timeout, ACK/repaint não definem resultado. Depois do engine, T+32 traz terminal normal ou cancelado conforme validade real, nunca ATIVA; antes dele não antecipar sucesso para compensar a IA.

### 4.4 Interface interna mínima e ownership

Assinaturas abaixo são **conceituais**, não Java aplicável:

| Operação conceitual | Dono e contrato |
| --- | --- |
| Construir engine default | Mantém construtor e chamadas atuais; observação desabilitada, sem identidade fictícia |
| Construir engine com porta de lifecycle | Opt-in interno explícito, porta instalada antes do primeiro cast observado; não trocar porta com execução ativa |
| Porta.lookupBinding(player, world) | Mesmo owner; devolve binding da autoridade/geração esperadas ou indisponibilidade explícita, nunca cria conta/participação |
| Engine.readActiveExecutions() | Mesmo owner; cópia imutável + status de disponibilidade; sem leitura por writer/reader/EDT |
| Porta.acceptTransition(immutableFact) | Mesma thread, entrega total, sem reentrância, espera, I/O ou callback de gameplay; transferência só concluída com aceitação inequívoca |

Interfaces/records podem ficar aninhados no engine para evitar arquivo sem benefício. Acesso de futura B1.2 (`com.projetok.multiplayer`) exigirá tipos acessíveis entre pacotes; se necessário, adição explícita de construtor/tipos internos acessíveis, com Javadoc, preservando todas as assinaturas públicas existentes e o default. Não alterar Cast/Event/State nem mensagens wire para passar IDs. O pedido proíbe mudar API pública por surpresa: essa extensão aditiva interna deve constar nominalmente da autorização futura; se só houver autorização para membros privados, usar stub no pacote rpg e adiar exposição entre pacotes, sem editar owner.

Objetos mutáveis do registry/contador pertencem ao engine na thread proprietária. Binding de identidade é imutável e contador tem um único escritor. Owner futuro preserva a referência ao binding/contador quando Session do engine some; stub de teste faz o mesmo. Não introduzir sincronização com sockets nem bloqueio de tick. Consumidor recebe DTO imutável, sem poder usar o token para limpar mundo. Não usar o `CharacterReadContext`/TimingRead existente como atalho para lifecycle, captura ou autenticação.

### 4.5 Duas alternativas de transferência

| Aspecto | A — Callback síncrono controlado, recomendado | B — Consulta/extração limitada |
| --- | --- | --- |
| Entrega de terminal | Antes de remove/clear/work perder a chave, owner recebe fato imutável na mesma chamada | Precisa outbox independente de Session/pending; simples consulta dos vivos perde terminais apagados |
| Ordenação | Ordem do owner; B1.2 atribui frontier global ao aceitar fato | Requer sequência local e drenagem ordenada; B1.2 ainda precisa ordenar com outras fontes |
| Reentrância | Deve ser proibida por contrato e testada; nunca chamar engine/world a partir do callback | Pull fora de advance reduz reentrância, mas exige frequência/handshake de drain |
| Limite de memória | Sem journal no caminho saudável; owner assume retenção imediatamente | Outbox finita pode encher com casts sem drenagem; bloquear cast é proibido e descartar terminal também |
| remove/clear/work | O ponto único de fechamento cobre os três; registry não apaga antes de transferir | Todos precisam preservar outbox, inclusive clear; não basta aumentar buffer16 |
| Falha do receptor | Precisa política explícita de aceitação/falha; pré-condição “não lança” sozinha não é prova de entrega | Precisa backpressure/fail-safe e manutenção dos devidos; converge para retenção do owner |
| Fronteira de escopo | Menor para B1.1 com stub; adapter/retention reais só B1.2 | Outbox+ACK interno+limites cria responsabilidade nova no engine; maior risco de antecipar B1.2 |

Recomendação A fundamenta o desenho, **sem assumir callback infalível por decreto**. Não criar journal permanente nem usar events16. Para habilitação futura, o owner precisa assumir retenção do fato antes de retornar aceitação. Instrumentação B1.1 isolada pode usar stub coletor limitado às execuções do caso, sem simular socket/observador real. Se a garantia depender de callback que pode falhar e não há política aprovada para isso, o gate permanece fechado (seção 8).

### 4.6 Dependência explícita de B1.2

O código atual cria `new RpgSkillEngine()` em RpgSessionWorld:127; não possui provedor das identidades B1.0 nem sink de lifecycle. A B1.1 futura pode ser demonstrada isoladamente com stub de autoridade/geração, mas **não habilitada no servidor atual com chaves completas reais** sem B1.2. Isso não justifica inventar epoch/geração no engine nem editar RpgSessionWorld nesta etapa.

B1.2 fornecerá binding/lifetime, frontier global, invalidações administrativas/revisão/respawn, captura pós-lifecycle e retenção por observador; B1.3 negociará wire; B1.4 fará publicação/ACK. B1.1 não mantém dívida por observador, não recebe ACK, não escreve socket/disco, não cria roster/corte G/K/P. A recuperação de observador tardio/buffer16/sessão efêmera só passa a ser possível quando essas frentes consumirem a fonte de verdade; não é funcionalidade B1.1 entregue por DTO.

## 5. Contratos e invariantes a preservar

| Invariante | Evidência V / limite da proposta P/N |
| --- | --- |
| Corpo sólido/fixo, posição, seleção e colisão | F2/F6/F7/F13/F14; nenhum deslocamento em LightningField; lifecycle observa centro, não substitui física ou callbacks de seleção |
| Janela `[T, T+32)`,30 ticks/s | F6/F7/F9/F12; em 32 fixed/controle expiram; não prolongar até delivery do terminal |
| Quatro aplicações concentradas no terminal | F2:688/F7:630/F8:45; preservar tangência/LOS/elegibilidade/ledger; sem quatro janelas de8ticks e sem HIT obrigatório se vítima morre |
| Raio110/energia40/cooldown270/base14 | F12; preservar custo em décimos e ready de F1/F7; sem reset de recursos por observação |
| Sem skillReappear/retirada/teleporte/92ticks | F2 versus Dash:669; A prevalece; lifecycle não move ator ou remove sessão de rede |
| STUN/ROOT e áreas simultâneas | F6/F8; cancel individual remove só próprio token/contribuição; clear global mantém limpeza global histórica; não refatorar status/IA |
| Outras 39 skills/offline/Coop | Nenhuma mudança em cálculo, ordem ou tratamento de Pending não-LightningField; engine default preservado; não reescrever Session/Coop |
| Apps6/7 e dados existentes | F15; nenhuma alteração de Actor/Event/SkillProtocol/Protocol nem novo tipo/opcode; eventos legados conservados inclusive cancelamento sem notificação |
| Segurança e privacidade | Chave efêmera e resultado não são credenciais/posse/recuperação/dano local; DTO sem saveUUID/IP/vítimas/ficha; não integrar ORG-03/D33/193–196 |
| Apresentação/distribuição | LocalClient, NetworkSkillPresentation, RemoteTimeline, HUD, sprites, animações, launcher, updates intocados; B2/B3/C separados |

## 6. Arquivos e hunks futuros pretendidos, sem alteração realizada

Nenhum hunk abaixo foi escrito. Escopo candidato pequeno em `RpgSkillEngine.java`, preferindo tipos aninhados; RpgWorld **não precisa mudar pelo desenho normal**, pois já oferece skillTick/owns/end. Se a implementação exigir nova consulta, justificar antes de autorizar esse arquivo. Toda função/contrato novo ou substancialmente modificado precisará de comentários/Javadoc úteis em português.

| Hunk conceitual / arquivo-método | Tipo/razão futura | Risco / rollback localizado |
| --- | --- | --- |
| H1 `RpgSkillEngine`, tipos/constructor próximo a110 | Porta/binding/DTOs/resultado internos, overload opt-in preservando default | API aditiva entre pacotes precisa autorização nominal; retirar só tipos/overload novos após remover seus usos/testes; preservar TimingRead |
| H2 mesmo arquivo, estado próximo a87–104 | Registry só LightningField vivo, contador por binding fora de Session.ready, disponibilidade explícita | Vazamento/reuso em clear; remover registro e hunks consumidores em conjunto; sem tocar mapas sessions/dots originais |
| H3 cast:218 e LightningField:677–684 | Registrar ATIVA apenas depois de token/enqueue/aceitação legados; binding/ID só no sucesso | Publicar antes de aceitar ou interromper cast por falha visual; retirar observação preservando criação, spend, ready, emit |
| H4 LightningField.advance/cancel:685–692 | Resultado único, NORMAL pós-laço, cancel real, guarda contra avanço/cleanup atrasado, transferência antes de descartar | Quatro danos repetidos ou NORMAL sobrescrito; retirar observação/guardas novas preservando resolved, laço, ordem, token e emit originais |
| H5 tick:294–307 | Observação de invalidação inicial e ramo LightningField inválido em work; não reordenar outras tarefas | Alterar comportamento das 39 skills/reentrância; reverter só hook/ramo específico, manter cópia pending/work e last |
| H6 remove/clear/session:330–343/698–703 | Fechar registro vivo mesmo fora de pending; idempotência por chave/instância | clear apagar terminal não transferido ou remover geração nova; retirar hooks novos mantendo cancel/limpezas físicas e eventos atuais |
| H7 consulta nova de ativos no engine | View imutável + status, sample local e ausência de side effect | Declarar lista vazia como completude ou resolver por parede; remover apenas nova consulta/tipos associados |
| H8 classe interna de lifecycle separada em `com.projetok.rpg` | Somente se tipos aninhados ficarem impraticáveis; nome/caminho não reservado | Evitar fragmentar diff sem necessidade; autorização deve nomear arquivo exato. Preferência inicial: nenhum arquivo principal adicional |
| H9 RpgWorld | Nenhum hunk necessário previsto. Consulta temporal/token adicional só se justificativa demonstrada | Não modificar FixedLightning/física para facilitar observação; reverter apenas consulta aditiva, nunca A |
| H10 teste candidato `R/Alpha002B1ExecutionStateTest.java` | Fixture/stub novo e matriz7; nome não reservado. Atualizar teste antigo apenas se alguma expectativa legítima realmente mudar | Não relaxar física/eventos legados para fazer passar; remover/reverter somente testes novos/expectativas aprovadas após conferir trabalho posterior |

**Somente leitura / fora do patch B1.1:** SharedRpgEncounter, RpgSessionWorld, SessionSimulation, LocalSimulationServer, Protocol, SkillProtocol, GameplayProtocol, LocalClient, RevisionCoordinator, NetworkSkillPresentation, RemoteTimeline, launcher, POMs, configs, assets, saves, banco e documentos preexistentes. Se falhar entrega por exigir mudança nesses módulos, registrar BLOQUEIO DE ESCOPO; alternativa é manter núcleo default desabilitado e stub de teste, sem antecipar adapter real.

**Rollback futuro P:** encerrar somente ensaio autorizado; revisar diff contra baseline futuro e mudanças alheias; desfazer H1–H7/H10 pelos hunks do pacote em ordem de dependência, preservando A/TimingRead/eventos e quaisquer alterações posteriores. Sem peers novos negociados nesta B1.1; não substituir binário com sessão viva, usar reset/clean/stash ou rollback de save/banco. Evidências novas só nos destinos da futura ordem. O nome de nenhum arquivo novo além deste MD está reservado nesta rodada.

## 7. Matriz de testes futuros — P/N, não executar

Fixture comum proposta: geometria/mundos sintéticos equivalentes a F13, SharedRpgEncounter real em memória, até dois participantes, ticks manuais na ordem mundo→encontro→engine; stub explícito de binding/observador, sem rede, GUI, disco ou dados pessoais. Leitor do stub deve registrar fatos/callback e estado de token **no instante** da entrega, não apenas depois de remove, para provar precedência. Seeds/HP/posição/enum/motivo fixos; nomes abaixo são propostos, sem classe criada. Limite futuro por caso≤5s de parede, ticks finitos, sem sleeps para ordenar; desempenho não medido por esse timeout.

| ID / nome proposto | Fixture e passos determinísticos | Asserções para aprovação / falha P0 | Limite da prova |
| --- | --- | --- | --- |
| T01 `acceptedCastPublishesOneInstalledExecution` | Binding A/geração1; cast real; consultar em0/7/8/15/16/23/24/31; avançar32/33 | ATIVA só após token/pending instalados; chave única, centro constante, start/sample/deadline mesma base, duração32; terminal em 32 se ainda válido; nenhuma ATIVA elegível após32. P0: início antes da aceitação ou ativo expirado | Sem corte/roster/consumidor ou quatro projeções |
| T01 `rejectedCastDoesNotPublishOrAllocateObservedExecution` | Variar slot, mundo/mapa, nível, HP, miraNaN, energia, cooldown; comparar sequência de sucesso anterior/posterior; cenário sem binding/default | Zero ATIVA/terminal nova nas recusas; energia/ready/eventos como antes; nenhum ID observado reservado para recusa; default sem identidade fictícia. P0: cast físico rejeitado por falta de ID | session pode legitimamente cancelar antiga antes da recusa; testar separado emT13 |
| T01 `clockDivergenceAndFreezeDoNotResolveExecution` | Engine.clock500, worldTick0; cast; repetir consultas/tick sem world.tick; depois avançar normalmente | start0/deadline32, Event.tick500 não usado para idade; versão estável durante pausa. P0: resolver pelo global/parede | Freeze do coordenador real e captura lifecycle são B1.2/T17 |
| T02 `normalIsCommittedAfterImpactsBeforeCleanup` | Alvo resistente1000;31ticks sem dano;32 com quatro aplicações; coletor verifica dano/resolved no callback terminal; repetir engine.tick/cleanup | Dano total esperado pela ficha, uma resolução, NORMAL versão2 após laço e antes de limpar token; nenhum CANCELADA adicional; um marcador legado terminal. P0: sucesso antecipado/dano repetido | Inspecionar guarda/contagem via fixture focalizada se necessário; não inferir quatro chamadas apenas do total de dano |
| T02 `normalDoesNotRequireFourHitEvents` | Alvo que morre no primeiro impacto e caso sem vítimas; restante controlado | Laço concluído gera NORMAL mesmo com menos4HIT/zeroHIT;uma recompensa por vítima/geração; repetir tick não muda ledger. P0: exigir HIT para decidir resultado | Não prova entrega do evento ao peer |
| T02 `impactFailureNeverPublishesNormalOrRetries` | Fixture que provoca RuntimeException no caminho de skillDamage/sharedKill, por estado sintético inválido documentado; interceptar no chamador do engine | Exceção original propaga, nenhum NORMAL antes de completar laço, sem retry automático no engine; não chamar tick novamente para “recuperar”. P0: engolir falha ou declarar sucesso | Se não houver seam seguro, caso fica pendente; não introduzir interface de dano genérica/alterarprodução para injetar. Política de servidor lida emF11, não TCPexecutado |
| T03 `livingCancellationIsUniqueAtOneFifteenThirtyOne` | Parametrizar offsets1/15/31; remove real com HP>0; variante token trocado/API direta de mundo | CANCELADA única antes de limpeza, mesma chave/clock, sem HIT tardio até>33;ATOR vivo e posição igual. P0: NORMAL/silêncio na fonte interna | Remove é chamada de engine/fixture, não comando público, TCPouACK |
| T10 `oldTokenAndTerminalCannotAffectReplacement` | Base F13:143; instalar token novo sintético enquanto campo velho pending; cancelar/avançar velho. Segundo caso: execução velha terminal, novo binding legítimo de fixture e cast real em mundo elegível | Token novo permanece; resultado/registro/chave da antiga não limpam nova; callbacks duplicados não mudam terminal. P0: limpeza cruzada | Token Object da primeira variante não prova novo cast aceito; não burlar cooldown de produção nem inventar admissão |
| T11 `overlapCancellationPreservesRemainingControl` | Dois lançadores reaper/thunder com área sobreposta; cancelar um no5, terminar outro32;STUN/ROOT independentes definidos | Cada chave um resultado; inimigo ainda controlado pela outra até seu prazo; controles independentes intactos no cancel individual; nenhum dano da cancelada. P0: remoção cruzada | Não homologa oito projeções;clearglobal mantém limpeza preexistente |
| T12 parcial `identitySeparatesSuppliedGenerations` | Mesmo participantId sob binding(epochA, gen1), depois gen2 ou epochB; dois casts reais em mundos elegíveis; reuse do binding original após remove/clear sem reiniciar contador | Chaves distintas; ID monotônico na mesma geração mesmo após Session recriada; antiga não reabre. P0: reciclar executionId ou usar UUID/hash como autoridade | Epoch/geração fornecidas artificialmente; não prova admissão/reconnect/restart/roster reais |
| T12 parcial `counterExhaustionDisablesObservationOnly` | Contador do binding perto de Long.MAX_VALUE por fixture autorizada; executar último número e próximo cast elegível; pausar/terminar execução já identificada | Sem wrap/reuso; físico/custo/cooldown seguem; terminais já devidos podem ser transferidos; status indisponível impede falso vazio. P0: bloquear cast ou perder terminal antigo | Geração nova/globalfrontier e fail-safe do peer são B1.2; mecanismo de falha de transferência depende da seção 8 |
| T13 `lifecycleInvalidationCoversAllRealEnginePaths` | Parametrizar mapa ausente/trocado, HP0 injetado, domínio viaAPI, viagem direta, remove/clear repetidos; variante session() muda mundo/domínio e cast seguinte recusado | CANCELADA antiga antes da perda da chave; region/domain originais, tick do mundo original; zero transferência de token/imunidade; zero ATIVA nova nas recusas. P0: reset de resultado/contador | Janela bloqueia inputs normais; gatilhos injetados não são permissão do jogador;leave/revisão reais ficam nas regressões já lidas/futuroowner |
| T13 `invalidWorkEntryIsClosedBeforeDiscard` | Map de fixture controlado passa a validação inicial e devolve incompatibilidade no acesso do predicado work; sem threads/sleeps; documentar Map não convencional | Executa o ramo real de descarte301–302; CANCELADA única, token limpo somente por identidade, nenhum advance/dano;registro não fica órfão. P0: sumiço sem resultado | Prova defensiva da guarda, não existência de race normal de owner; não afirmar reprodução deprodução |
| T13 `removeAndClearFindDetachedLiveField` | Fixture com reflexão estrita move referência LF de pending para lista local, imitando posse por work; chamar remove/clear; depois exercitar referência antiga por seam de teste | Registry acha e terminaliza independente de pending;chave transferida antes de apagar;reexecução antiga inerte. P0: dívida/token órfãos | Não cria reentrância de callback de produção nem prova concorrênciaTCP;preferir seam mínimo sem API pública de cancelamento |
| T13 `deathAtDeadlineDoesNotBecomeNormal` | Avançar mundo31→32;encontro ataca antes do engine, HP preparado;engine em seguida. Variante remove vivo no mesmo intervalo porfixture | Imunidade/controle já falsos;CANCELADA em 32 se HP0/removido antes de resolver, zero impactos thunder_5;NORMAL somente no controle vivo/válido. P0: dano após invalidação ou imunidade prolongada | Distinguir IAreal de receiveDamage direto dafixture;sem relógio de parede |
| T13 `callbackCannotReenterOrLoseTerminal` | Stub de aceitação inspeciona snapshots;stub adverso tenta reentrada/recusa/lança na entrega de ATIVA e terminal; política a aprovar seção 8 | Sem reentrância gameplay, sem NORMAL sobrescrito/terminal perdido, sem crescimento ilimitado ou interrupção de combate por falha visual;status explícito. Qualquer perda é P0 | Teste bloqueado na política de falha; não alegar que callback total foi demonstrado só por assinatura |
| T25 `legacyPhysicsResourcesAndEventsRemainEquivalent` | Default versus observação saudável nos mesmos mundos/ações; bases F13/F14, catálogo40 skills; casos de borda/LOS/colisão/custo e ledger/quests | Mesmos valores/eventos legados/energia40/cooldown270/base14/raio110, corpo/controles só por 32 ticks, sem skillReappear/recompensa duplicada;outras 39 skills não observadas. P0: qualquer regressãoA | Não é prova golden bytes completa nem GUI/offline/Coopmanual; não executar suíte irrestrita |

T04/T05/T06 poderão receber apoio de consulta ativa e terminal independente de events16, mas retenção/recuperação/TCP pertence B1.2–4. T07–09, cortes/ACK/ledger; T14–24, owner/wire/privacidade/reconciliação; T26–32, visual/capacidade/físico não são aprovação B1.1. Partes físicas pertinentes de T24/T16 estão cobertas pelas asserções locais acima, sem renumerar a matriz original. Não contar essas linhas como resultados JUnit.

### Execução futura, somente após ordem expressa

Revalidar Java17/POM/cacheoffline e efeitos transitivos das classes/helpers; não instalar dependência. Usar cópia isolada, home/logs/docs/saves sintéticos e destino novo expressamente autorizado. Testes devem preservar golden bytes/assets/evidências anteriores. Registrar comandos exatos/XML/logs/contagens disjuntas quando realmente executados; não há comando de execução ativo neste documento.

Seleção inicial candidata: nova classe de engine, `Alpha002LightningTest`, `RpgSkillEngineTest`, catálogo e regressões de colisão/ledger/quests pertinentes após revisão transitiva. `Alpha002LightningSessionTest` pode ser regressão preexistente em memória se autorizada; `Alpha002LightningTcpTest` foi lida para mapear contrato, não é necessária para provar a interface interna nem deve ser incluída automaticamente numa autorização sem TCP.

**V/P — efeito colateral encontrado:** `Task225MaterializationTest.measuresCompleteSearchAndWritesBoundedReproductionEvidence` (`:148–176`) escreve `docs/skills-preview-task225/a04-measurements.txt` e chama skillReappear para medir outro contrato. Portanto **não selecionar a classe inteira** por nome na B1.1. Usar somente métodos puros explicitamente autorizados e suportados pelo runner, ou reproduzir a câmara/asserções necessárias numa fixture nova sem I/O. Não modificar esse teste histórico só para neutralizar escrita. Excluir NetworkSkillPresentationTest, exportadoresPNG/galerias, ORG-03, D33,193–196. Ausência de Files.write nas classes lidas não certifica dependências transitivas; revisão futura permanece obrigatória.

## 8. Riscos, decisões humanas e bloqueios

| Ponto | Diagnóstico / recomendação P | Decisão ou limite |
| --- | --- | --- |
| Falha/recusa do receptor interno — P0 | Callback síncrono é menor no caminho saudável, mas “não lança” não fornece recuperação se falhar depois de uma ATIVA ter sido aceita. Propagar falha poderia fechar servidor porF11; ignorar poderia apagar terminal. Ambas contrariariam o objetivo de isolar apresentação | **PRECISA DE DECISÃO antes do patch**: aprovar a política limitada abaixo ou alternativa equivalente. Não implementar catch genérico/log/valor fictício |
| Política mínima de falha recomendada | Um registro de transferência por execução já observada, reservado junto à ATIVA, capaz de conservar seu único terminal fora de pending/work até aceitação. Falha trava novos anúncios daquele canal, não combate; futuros casts ficam sem observação e disponibilidade FAILED. Consultável para retry controlado pelo futuro owner, sem descartar nem acumular eventos novos. Identidade de transição torna retry idempotente | Pequena retenção **de transferência interna**, não ledger de observador/ACK. Deve ser aprovada como alcance B1.1 e ter capacidade/lifetime explícitos: no caminho normal até dois campos de participantes; falha não pode liberar registro para nova chave enquanto terminal devido não for entregue. B1.2 precisará consumir FAILED antes de capturar FULL. Não criar esse armazenamento nesta rodada |
| Alternativa de falha | Porta concreta total, com aceitação sem exceção por construção e capacidade pré-reservada no owner, sem retry/outbox no engine | Evita retenção adicional B1.1, mas a prova de capacidade/aceitação depende de B1.2. Aceitável só autorizar primeiro núcleo/stub sem prometer garantia real enquanto adapter não existir. Responsável decide o recorte |
| Reentrância | Callbacks não podem chamar cast/tick/remove/clear/world; não expor contexto mutável no DTO. Guardas de entrada devem recusar reentrada da observação sem mutar combate e marcar falha do canal | Contrato de erro da porta precisa cobrir a tentativa; não usar exceção lançada do callback como mecanismo de “proteção” que interrompe cast. TesteT13 precisa da política aprovada |
| Identidade/contador versus owner ausente | Binding explícito com contador fora de Session; stub em rpg é viável. Nenhuma referência de save/token/mapa substitui geração | **Dependência de integração, não impedimento do núcleo isolado.** Produção/B1.2 bloqueados; ordem futura deve reconhecer default inativo e autorizar tipos internos acessíveis |
| Fronteira global/exaustão | B1.1 entrega versão local1/2;owner atribui frontier global. Reuso/overflow nunca permitido; terminais antigos sobrevivem à desabilitação de novos anúncios | P0 posterior B1.2: capacidade terminal do contador global, retention e reset. Não fingir fronteira global implementada em B1.1 |
| work e registro vivo | Ramo de descarte existe;race normal não demonstrada. Registro específico+fechamento único cobrem referências fora de pending | Escolha recomendada em3.2 precisa constar do patch autorizado;prova futura comfixtures explícitas. Se exigir framework genérico, parar e rever escopo |
| Deadline/morte | CANCELADA é correto se invalidada antes da resolução, mesmo em 32;NORMAL apenas pós-laço | Se o responsável exigir quatro danos depois de HP0, registrar BLOQUEIO MATERIAL de gameplay;não alterar sobB1.1 |
| Exceção de impactos | Política atual encerra autoridade;sem resultado fictício/retry | Sem mudança recomendada;Erro/OOM não é falha visual recuperável nem cenário de ACK. Nenhuma garantia após queda |
| Defaults/bytecompatibilidade | Tipos de lifecycle aditivos internos, sem editar wire ou owner;eventos antigos iguais | Se depender de Actor/Event novos, admissão/roster/UI ou protocolo, **BLOQUEIO DE ESCOPO**;alternativa é manter núcleo/stub desabilitado |
| Testes e efeitos colaterais | Método materialization escreve evidência;runner/cache/seleção ainda precisam checagem autorizada | Destinos, arquivos/testes permitidos e rollback devem vir na ordem futura;sem artefato adicional agora |

**P — orçamento da transferência proposta:** reservar no máximo uma identidade/estado terminal por campo observado, antes de expor ATIVA interna ao receptor; não liberar por timeout nem ao limpar Session. Falha de aceitação de ATIVA também precisa conservar sua chave até provar que o receptor não a assumiu; retorno incerto não autoriza reuso. Ao saturar esses registros por falha, novos casts físicos continuam sem anúncio e consultas retornam FAILED, sem “lista completa vazia”. Esse é o mínimo para não esconder a lacuna de entrega. Se ele for considerado antecipação indevida de retenção B1.2, escolher a alternativa de porta total com prova posterior e reduzir expressamente o aceite isolado; não criar implementação parcial que afirme garantia integral.

Nenhuma decisão acima já está tomada por este relatório. Aprovação de baseline B1.0 não foi interpretada como aceite automático da política nova de falha de callback, do acesso entre pacotes ou do armazenamento de transferência. Esses pontos devem ser respondidos na revisão. A autorização geral de teste da skill não supera a proibição atual; não há pedido de instalação ou execução escondido.

## 9. Gate de aprovação da eventual B1.1

| Critério solicitado | Classificação documental | Justificativa estática / prova futura |
| --- | --- | --- |
|1.Início/terminal reais sem alterar combate | **Pronto para autorização** do desenho | F1/F2 identificam pontos apósenqueue/pós-laço;T01/T02 aindaN |
|2.NORMAL versus CANCELADA único | **Pronto para autorização** do desenho | Estado terminal separado de limpeza/token, F2/F6;T02/T03/T10 |
|3.Todos os descartes pending/work/remove/clear | **Pronto para autorização** do desenho localizado | MatrizL01–22, registro específico e ramo inválido;alcance real versusfixture explicitado;T13 aindaN |
|4.Identidade sem geração fictícia e interface mínima | **Precisa de decisão** sobre extensão aditiva interna na ordem futura | Stub viável;binding/contador/lifetime proposto, sem owner real;escopo entre pacotes não autorizado como código |
|5.Observação/transferência sem perda nem retenção infinita | **Bloqueado** pela política de falha a decidir | Callback total versusregistro limitado, seção 8;T13-falha não possui aceite fechado |
|6.Clocks/token/físicaA | **Pronto para autorização** do desenho | F6–F10;T01/T10/T11/T13-borda;nenhuma regressão foi testada |
|7.Testes, arquivos, riscos, rollback | **Pronto para autorização** da proposta;execução depende da ordem | Seções6–8, seleção sem exportador;destinos/ferramentas/cache ainda não autorizados |
|8.Nenhuma pré-condição escondida | **Precisa de decisão** dos limites concretos da execução | Decidir interface/falha, permitidos/destinos/testes;B1.2 e demais não incluídos |

**Recomendação final de gate: NÃO APTO.** O bloqueio técnico de desenho é a entrega interna em falha/recusa do receptor, ainda sem política aprovada. A ausência do owner real é dependência conhecida solucionável por stub para ensaio isolado, não motivo para implementar B1.2 por antecipação. A revisão pode tornar o núcleo apto ao escolher um dos recortes explícitos da seção 8 e autorizar nominalmente interface/diffs/testes/destinos/rollback. Não é necessário repetir B1.0 ou iniciar wire/GUI para resolver essa revisão.

Uma futura ordem deverá indicar os arquivos exatos permitidos (preferencialmente engine e nova classe focalizada de teste; RpgWorld só se necessário), o alcance de aceitação do núcleo inativo, a política de callback/transferência escolhida, a seleção de métodos/classes sem exportadores, os caminhos novos de evidências/cópia isolada e o plano de reversão. Até lá, não há implementação B1.1 nem autorização automática B1.2 se testes futuros passarem.

## 10. Verificação da entrega e encerramento

**Arquivo criado:** exclusivamente `docs/alpha/ALPHA-002-B1-1-AVALIACAO-PRE-IMPLEMENTACAO.md`. Nenhuma alteração em fonte Java, testes, POM, protocolo, manifests, assets, saves, banco, configs, checkpoints antigos, documentos preexistentes ou ignorados. Nenhum segundo documento/JSON/ADR/prompt ativo criado.

**Comandos de leitura utilizados:** `git branch --show-current`, `git rev-parse HEAD`, `git status --short`, `git diff --stat`, `git diff --check`; `Get-Content -Encoding UTF8` de fontes/documentos/attachment; `rg -n` para chamadores de cast/tick/remove/clear, instalação/limpeza de token, predicados de lifecycle e escritas de testes; `Test-Path`/`Get-ChildItem` para existência/inventário; `Get-FileHash -Algorithm SHA256` para preservação dos MDs alpha em memória. Uma chamada de leitura exibiu trechos truncados no retorno agregado; os pontos relevantes foram lidos em seleções menores. Isso não foi execução de teste nem gerou arquivo auxiliar.

**ZERO runtime, ZERO testes executados, ZERO código de produção/teste escrito e ZERO publicação.** Não houve Java/Maven/JUnit, TCP, servidor, GUI, benchmark, scripts de qualidade, download, instalação, imagens, build, commit, push, tag, troca de branch, reset, clean, stash ou rebase. H:242 JUnitA permanece resultado histórico;N:B1.1 não testada. Status/diff não certificam ignorados nem estado de processos externos; não houve inventário criptográfico integral do workspace.

**Conferência documental final:** os 18 MDs alpha preexistentes permaneceram iguais por SHA-256; somente este arquivo foi acrescentado. Branch e HEAD permaneceram os do baseline; Git continuou sem diff rastreado ou apontamento de whitespace. O status contém 15 MDs não rastreados: os 14 anteriores e esta avaliação. Conferência textual sem links locais ausentes, colunas de tabela divergentes, espaços finais ou caractere Unicode de substituição. Isso verifica a entrega documental, não runtime, testes ou desempenho.

Reversão desta entrega documental: após revisar mudanças posteriores, retirar individualmente apenas este MD se desejado; preservar os 18 documentos alpha anteriores e todo o restante. **PARAR após a documentação. A autorização vigente não permite implementação B1.1.**
