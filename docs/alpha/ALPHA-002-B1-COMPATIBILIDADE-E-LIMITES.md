# ALPHA-002-B1 — Compatibilidade e limites

20/11/2026 — **Layout e políticas CANDIDATOS, NÃO RESERVADOS; não implementados.** Fontes e baseline: [plano/E1–E18](ALPHA-002-B1-PLANO-SERVIDOR-PROTOCOLO.md). Semântica: [contrato](ALPHA-002-B1-CONTRATO-DETALHADO-PROPOSTO.md). NÃO EXECUTADO: codec, parser, serialização de prova, testes ou medição. Cálculos abaixo são análise estática, não bytes gerados.

## Negociação e discriminação candidatas

VERIFICADO AGORA: `server/src/main/java/com/projetok/multiplayer/Protocol.java:7` separa envelope VERSION=1 das aplicações; `:8` a `:17` enumera 2–7; `:74` codifica Hello.application como int32, apesar de validação 0..65535. `:95` encerra tipos conhecidos em 22. Busca estática em multiplayer não encontrou definições APPLICATION adicionais nem cases/writeByte 23–26. Isso não reserva números nem prova ausência em binários externos/branches não lidas; rechecagem obrigatória B1.0.

| Decisão | Candidato A, NÃO RESERVADO | Alternativa e gate |
| --- | --- | --- |
| Aplicação inteira | Nome provisório PRESENTATION_APPLICATION; valor candidato 8 | Outro livre aprovado (por exemplo 9); não declarar herança por comparação numérica ≥7. |
| Tipos novos | 23 ContractProof, 24 CutPart, 25 PresentationAck, 26 ContractRefusal | Faixa diferente livre após revisar catálogo completo; enum/schema explícitos, não ordinais implícitos. |
| Schema | Inteiro uint16 candidato 1, restrito à aplicação nova | Outro schema negociado; não modificar envelope V1, Hello, Welcome ou tipos antigos. |
| Habilitação | Opt-in injetado pelo harness de teste, suporte integral do backend | Flag de produção/GUI requer revisão B1/B2 própria; não adicionar agora. |

Helpers de aplicação precisam incluir explicitamente gameplay, character, content e skills da nova aplicação. Revisar todos os checks exatos 7 em `RpgSessionWorld.java:198`, `:217`, `:255`, `:258`, `:267`, `:339`, `:352`, `:365`, `:367`, além de `LocalSimulationServer.java:88`/`:96`. Não mudar semântica 6/7 ou retirar execução das outras técnicas por omissão de um gate. SessionSimulation default opt-in false impede negociar em Coop/backend parcial.

## Bootstrap e fallback

PROPOSTO: Hello novo → verificação de app/suporte integral antes de enfileirar admissão → CharacterCreate pelo fluxo existente → admissão no owner → Welcome legado → ContractProof exclusivo da aplicação nova → sincronização de conteúdo READY/ACTIVE/RESUME existente → primeiro lote G/K/P completo e validado. Welcome sozinho não habilita ocultação. O harness verifica schema/limites antes de ACK; B2 só poderá ocultar depois de todos os gates e baseline FULL.

Proof candidato: envelope2 + schema2 + authority16 + context8 + aplicação4 + MAX_FRAME2 + seis campos uint8 (máscara das três seções, participantes, slots, ledger, Hz, flags de contrato) = 40 bytes de body, prefixo4 = 44 no fio. Valores têm de coincidir com contrato fechado; não é capabilities genérica. Contexto pode mudar durante conteúdo; primeiro lote deve trazer contexto atual e reset válido. Refusal novo pré-admissão candidato: envelope2 + schema2 + aplicação4 + motivo enumerado1 =9 body/13 fio, somente para pedido da aplicação nova. Não o enviar a 6/7.

Servidor baseline recusa app desconhecida com `Protocol.Error("Protocolo incompativel")` antes de join (`LocalSimulationServer.java:88`); isso permite um caso específico de recusa inequívoca pré-Welcome, para esse binário conhecido. Erro genérico, EOF, timeout ou mensagem incompatível não provam servidor antigo. Falha depois de Welcome/Proof pode ter participação admitida: fechar tentativa, aguardar teardown confirmado quando possível e exigir decisão de reconexão, sem retry paralelo. Nunca reenviar Hello no socket admitido.

Fallback proposto: desativado por padrão. Somente após recusa inequívoca pré-admissão, socket encerrado e autorização explícita do usuário/contrato, abrir socket novo em 7 ou 6, identificando capacidade reduzida. Não converter recibos nem prometer continuidade de recursos. Não usar nome/IP para detectar se personagem anterior ainda existe. O prazo total de negociação de dois segundos (`LocalSimulationServer.java:81`, NegotiationInput) permanece; conteúdo/ACK não renovam esse prazo. Novo proof pós-Welcome precisa timeout de bootstrap próprio aprovado, sem alterar admissão legada.

## Matriz em duas direções

S6 significa servidor que oferece aplicação 6 mas não 7; S7 é o baseline 1–7. Não se pressupõe detecção automática de qual existe.

| Servidor | C6 antigo | C7 antigo | Cnovo pedindo aplicação nova | Cnovo em modo legado explícito |
| --- | --- | --- | --- | --- |
| S6 antigo | Wire/gameplay atual | Recusa pré-admissão se 7 não suportada | Recusa conhecida ou falha ambígua; nenhum dado novo aceito | 6 após política de nova conexão; sem skills equivalentes |
| S7 baseline | Mesmo 6, sem canal de skills | Mesmo 7, cancelamento visual ainda limitado | Recusa pré-admissão baseline; fallback só conforme regra | 7 com limitação declarada; 6 sem skills |
| Snovo opt-in | Bytes/tipos/semântica 6 iguais | Bytes/tipos/semântica 7 iguais, inclusive marcadores thunder_5 | Proof + conteúdo + G/K/P + ACK; renderer futuro fora da B1 | 6/7 iguais, sem extensão implícita |
| Snovo com opt-in desligado | 6 normal | 7 normal | Recusa pré-admissão, sem criar sessão | Entrada legada explicitamente escolhida |

Peers mistos em Snovo compartilham combate/posição/controle autoritativos, mas recebem somente seu wire. C6 vê corpo e combate, C7 pode ter ocultação atrasada pelo fusível antigo, Cnovo terá garantia só após B2. Novo servidor não corrige binários antigos. Ensaiar pares novo+6, novo+7, novo+novo em rodadas distintas; não admitir três peers para provar a matriz.

Golden bytes futuros: antes do patch registrar Hello/Welcome, CharacterCreate, State/SessionState/CombatState, RevisionCommand/Content, Gameplay State/Attributes/Energy, Skill Request/State e erros com fixtures canônicas; comparar byte a byte depois. Incluir parsing estrito de bytes extras, UTF, nested depth e nenhum tipo23–26 no stream6/7. Guardar fixtures somente na futura execução autorizada. Limite8 de atores e Actor permanecem intactos.

## Layout candidato de lote e remontagem

VERIFICADO AGORA: `Protocol.java:97` limita **body** a4096; prefixo int32 está fora do limite, total máximo4100 no fio. Frames aninhados atuais têm seus próprios prefixos/envelopes (`:81`, `:82`, `:90`). Encapsular cegamente um Gameplay State máximo dentro de outro frame pode ultrapassar4096. Não aumentar MAX_FRAME nem truncar campos/listas.

PROPOSTA para avaliação: um único tipo CutPart com seções G, K, P. G é novo layout plano dos valores do Gameplay State; não aninha frames antigos. K preserva os campos do Skill State, sem seu envelope externo; P é nova. Só aplicação nova usa esses layouts. O writer entrega todos os fragmentos de um lote antes de reivindicar outro. Cada fragmento tem o cabeçalho comum abaixo; ordem G0,G1 se necessário,K0,P0. Seções pequenas não se dividem. Todos os inteiros big-endian como DataOutputStream; float32 IEEE finito. Não há segundo canal obrigatório de eventos novos.

| Campo no body de CutPart | Bytes no pior caso | Regra candidata |
| --- | ---: | --- |
| Envelope VERSION/tipo | 1+1=2 | V1 e tipo candidato24 |
| schema | 2 | Exatamente aprovado |
| authorityEpoch | 16 | Dois long opacos; não ID de conta |
| contextEpoch | 8 | Positivo, contexto da conexão |
| cutId | 8 | Positivo, ordem de captura |
| globalTick | 8 | 0..limite vigente do mundo |
| transitionFrontier | 8 | Não regressivo no contexto |
| hash binário | 32 | Conversão exata do SHA-256 hex64 validado; não texto extra |
| regionLength + region ASCII | 1+31=32 | 1..31 bytes e chave válida; regiões aceitas continuam as realmente suportadas (hoje forest/village em CombatState) |
| flags | 1 | FULL/DEGRADED, frozen, ACK_INELIGIBLE e RESET_BASELINE; combinações/bits desconhecidos recusados |
| motivo público | 1 | Enum fechado (nenhum, pressão, ledger, contexto); nunca exception text |
| sectionKind | 1 | G/K/P, máscara esperada G+K+P definida em Proof |
| fragmentIndex | 1 | 0..count−1 |
| fragmentCount da seção | 1 | G≤2; K=P=1 |
| sectionTotalLength | 2 | G≤5297; K≤1201; P≤839, validar antes de reservar |
| fragmentLength | 2 | 0..3971, deve coincidir com tamanho restante |
| **Cabeçalho máximo** | **125** | Região31 é teto conservador, não tamanho de forest |
| Dados do fragmento | **≤3971** | 4096−125; com região curta ainda usar3971 para simplicidade |
| **Body / prefixo / total máximo** | **4096 / 4 / 4100** | Não confundir tamanho do lote com frame |

Parser só aloca depois de verificar size≤4096, schema/tipo, contagens, somas e limites da seção. Comprimento uint16 não autoriza alocar65535. Deve haver uma única montagem pendente por conexão, no máximo7337 bytes lógicos mais cabeçalhos/objetos limitados; até quatro fragmentos. Fragmento duplicado idêntico é no-op; divergente invalida lote. Corte/contexto/região/hash/tick/fronteira/flags divergentes entre partes invalidam lote inteiro. Corte mais novo descarta montagem incompleta e causa fail-safe; corte velho/regressivo não substitui aplicado; mesmo tick/corte maior válido para lifecycle. Timeout de montagem candidato500 ms, avaliado B2/harness, nunca prova fim nem autoriza ACK parcial. TCP parcial usa timeout de transporte; tamanho falsificado/EOF falha sem lista vazia.

G pode ser aplicado como estado físico somente se seção G inteira e validada; apresentação depende sempre do conjunto G+K+P. Para ACK, aplicar atomicamente todos os componentes na mesma transação de reconciliação. Em B1 só o harness testa isso. B2 terá de revisar reader/EDT atuais que publicam campos separadamente (`LocalClient.java:134`); não implementá-lo agora.

## Cálculo byte a byte das seções

Teto conservador dos valores serializáveis atuais, incluindo extremos não necessariamente coexistentes em gameplay real. Fonte: `Protocol.java:61`, `:77`, `:81`, `:82`, `:130`; `GameplayProtocol.java:32`, `:50`, `:65`; `SkillProtocol.java:57`, `:69`. A prova futura precisa serializar fixtures e conferir comprimentos reais, não aceitar só esta aritmética.

G: hash e tick ficam no cabeçalho. Contagens uint8. Nomes usam o text UTF-8 estrito do Protocol (prefixo1 + ≤240 bytes), além da validação de nome existente; o teto240 é conservador frente ao regex de 24 unidades UTF-16. IDs de raça/cosméticos são ASCII com prefixo1 e≤31; as raças atuais cabem (CharacterRaces.java:10), exigir validação no novo codec. Nenhum dado privado é acrescentado além da ficha que já pertence ao destinatário.

| Parte G | Conta detalhada | Teto bytes |
| --- | --- | ---: |
| Atores | count1 +8×(id4 +nome(1+240) +xy8 +hp/max8 +stamina4 +coins4 +boss1 +facing8 +flags1) | 2233 |
| Aparências | count1 +2×(id4 +3×texto(1+31)) | 201 |
| Combate | count1 +16×(seq8 +tick8 +kind(1+16) +player4 +enemy4 +generation8 +amount4) | 849 |
| Quests | count1 +8×(id(1+31) +state(1+11) +progress4 +required4) | 417 |
| Inventário próprio | count1 +20×(chave modified-UTF(2+34) +quantidade1) | 741 |
| Equipamento próprio | count1 +4×(slot(2+9) +item(2+31)) | 177 |
| Progressão própria | xp8 +level4 +nextXp8 +attack4 +defense4 +domain(2+31) | 61 |
| Abilities próprias | 4×int32 | 16 |
| Aviso próprio | modified-UTF length2 +≤600 bytes (≤200 unidades UTF-16) | 602 |
| **G total** | 2233+201+849+417+741+177+61+16+602 | **5297** |

Não substituir modified-UTF por UTF-8 silenciosamente nos campos derivados de writeSheet. Os textos novos de cabeçalho são ASCII; hash é binário. Rejeitar chaves não ASCII, enum desconhecido, NUL/controles em IDs, bytes extras, contagens excessivas, números fora dos limites e float NaN/infinito. Aviso preserva validação modified-UTF/tamanho e não é motivo de erro interno novo.

K: hash modified-UTF(2+64)=66 +tick8 +count1 +16×[sequence8+tick8+player4+skill(2+31)+from/dest16]=1104 +5cooldowns×4=20 +sentry1+checkpoint1 = **1201**. Na nova aplicação excluir eventos thunder_5 antes de montar; usar o teto16 de qualquer modo. Os cooldowns são somente do peer, não broadcast. Hash/tick repetidos precisam coincidir com cabeçalho.

| Parte P | Layout candidato | Bytes |
| --- | --- | ---: |
| Três contagens | rosterCount1 +activeCount1 +receiptCount1 | 3 |
| Roster | 2×(Actor.id4 +participantId4 +generation8) | 32 |
| Ativos | 2×(participant4 +generation8 +execution8 +centerXY8 +start8 +deadline8 +sample8 +startTransition8) | 120 |
| Recibos | 18×(participant4 +generation8 +execution8 +outcome1 +reason1 +terminalWorldTick8 +transition8) | 684 |
| **P total** | 3+32+120+684 | **839** |

Skill thunder_5 é implícita no schema P; não repetir string nem token Java. Autoridade/contexto são compartilhados no cabeçalho, participantes terminais conservam geração completa mesmo fora do roster. Lista zero explícita em FULL; DEGRADED não certifica vazio. Ordenar roster por Actor.id, ativos/recibos por chave; rejeitar duplicatas e chave ativa+terminal. Fronteira comum cobre start/terminal; recibo transitório não divulga centro/vítimas.

P com seu cabeçalho máximo e prefixo:125+839+4=**968 bytes**; abaixo do orçamento candidato2304, sem aumentar frame. G divide-se em3971+1326: dois frames com overhead2×(125+4), **5555 bytes**. K:1201+125+4=**1330**. Lote máximo:5555+1330+968=**7853 bytes no fio**, quatro frames. Total lógico:5297+1201+839=**7337**. Não cabe em um frame e não se afirma que cabe. Fragmentação/reagrupamento faz parte do novo contrato sujeito a aprovação, jamais de6/7.

PresentationAck: envelope2 +schema2 +authority16 +context8 +cut8 +frontier8 =**44 body/48 fio**. Nenhum actorId/sequence de gameplay. Checar descritor exato da conexão. Receipt ACK não é autenticação: um cliente malicioso só pode abdicar da própria apresentação, não liberar dívida de outro socket ou mudar combate.

## Limites de recursos, filas e degradação

Todos os limites novos são **CANDIDATOS**, não medidos/aprovados. Dois participantes e filas antigas são **VERIFICADO AGORA** em `LocalSimulationServer.java:10`, `:13`, `:77`; preservá-los.

| Recurso | Dono/acesso | Limite/lifetime proposto | Saturação/limpeza/rollback |
| --- | --- | --- | --- |
| Execuções vivas | Engine no owner | Até duas thunder_5, sem mudar capacidade | Terminal único e transferência imediata; sem log global ilimitado |
| Contexto/roster | Owner | Até dois participantes, geração por instância | Invalidação explícita em região/revisão/respawn/reconnect; cleanup por conexão |
| Slots de recibo/reserva | Owner por observador | Total18, limiar16 para novos FULL; vida até terminal ACK/context close | Parar novos anúncios antes de exceder; ativos reservados têm espaço para terminar; cast continua |
| Publicados elegíveis | Owner com confirmação writer | Até32 descritores por observador, incluindo reservas pendente/em voo; referências de até18 slots cada | Reservar antes de enqueue; só concluir publicação após write; cheio → DEGRADED ACK_INELIGIBLE; conservar dívidas e aceitar ACKs anteriores |
| Outgoing | Owner→writer | Um lote pendente +um em voo por peer | Troca atômica do lote inteiro; não misturar partes; reservas conservadas se writer já reivindicou |
| Conclusão de write | Writer→owner | Caixa1 por peer; writer aguarda consumo antes de próximo lote novo | Owner não espera; sinal não é comando de gameplay. Falha fecha contexto pela política de transporte |
| ACK inbox | Reader→owner | Quatro/peer; consumo≤4/peer/ciclo;≤30 ACK/s candidato | Se cheia, soltar só ACK entrante e contar; repetir do cliente. Dívida não some. Não ocupar fila64 |
| Comandos/controles antigos | Reader/owner/writer | 64 /4, invariantes existentes | Não inserir fluxo visual nessa capacidade; ACK separado, teto global120 mensagens/s preservado |
| Montagem no harness/B2 | Reader/consumidor | Uma;≤7337 bytes lógicos, quatro partes; timeout500ms candidato | Incompleto/falha → corpo visível e sem ACK; nunca FULL vazio |

Um descritor guarda chaves completas ou referências imutáveis com identidade, não apenas índice reutilizável do slot (evitar ABA). Teto teórico32×18 referências por peer é finito, mas tamanho Java/GC precisa medição; não chamar isso de orçamento em bytes de heap aprovado. Cleanup de leave do lançador mantém seus recibos para observadores vivos; desconexão do observador abandona só os dele. Revisão não restaura registradores de epoch/contadores antigos. Nenhum owner faz I/O, DNS, disco, socket ou logging volumoso. Diagnóstico agregado por motivo/contador é candidato, destino/logs futuros precisam autorização.

## Performance e privacidade

Cadência candidata10/15/30 Hz, combate nominal30 Hz (33,33ms), sem escolher perfil final. Teto wire do layout: por peer 78.530/117.795/235.590 bytes/s; dois peers157.060/235.590/471.180 bytes/s, excluídos TCP/IP, conteúdo, comandos, Ping e ACKs. São multiplicações de tetos, não tráfego medido. Até30 ACK/s×48=1440 bytes/s por peer fora desses totais. Em ledger32 sem ACK pode degradar em aproximadamente1,07s a30Hz; RTT/EDT lento precisa ensaio, não SLA presumido.

Captura O(atores≤8 +eventos≤16 +slots≤18) por observador, sem varrer histórico ilimitado. Serialização no writer a partir de DTO limitado; validação estrutural/estimativa de tamanho no owner antes de enqueue, sem formatar strings/logs grandes. p95/p99, heap estável, máximo custo extra de captura e throughput são decisões abertas; aprovar tolerâncias antes de B1.5. 250ms de frescor é B2/físico, não relógio de combate nem validade absoluta sob atraso.

P só divulga estado visual da região e IDs efêmeros. G/K conservam ficha/cooldowns **do destinatário**, não dados alheios acrescentados. Campos públicos antigos em Actor (inclusive coins) não são redesenhados nesta B1; não anunciar remoção de exposição legada que não foi feita. Nenhum UUID de save, nome adicional, IP, credencial, vitima paralisada ou exception text novo. Sem TLS/autenticação/persistência novos; threat model deste canal não prova segurança contra observador ativo da rede. Revisão dessas frentes exige escopo próprio, sem transformá-las em pré-requisito de recuperação de personagem nesta B1.

## Opt-in, rollback e bloqueios

B1 futura só harness isolado; suporte só com engine/corte/retention/ACK integrais. Antes de rollback, desabilitar admissão nova e encerrar peers de ensaio; reverter somente hunks B1 aprovados. Renegociar socket novo após troca de binário; não downgrade in-place. Preservar A/6/7, saves e publicação. Não iniciar B2/B3/C.

P0 abertos para aprovação: layout novo plano+fragmentos e proof; discriminadores; slots16+2/ledger32/inbox4; comportamento degradado/retomada; política de ACK/limites; fallback; tolerâncias e timeouts. Cálculo cabe no frame, mas sua serialização real e interleavings ainda não foram testados. O contrato continua bloqueado para implementação até aprovação B1.0.
