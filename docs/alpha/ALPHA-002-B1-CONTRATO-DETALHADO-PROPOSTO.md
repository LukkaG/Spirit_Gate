# ALPHA-002-B1 — Contrato detalhado proposto

20/11/2026 — **PROPOSTO; CANDIDATO, NÃO RESERVADO. Nenhuma implementação autorizada.** Baseline e E1–E18: [plano](ALPHA-002-B1-PLANO-SERVIDOR-PROTOCOLO.md). Formato e números dependem de B1.0. NÃO EXECUTADO: código, testes, builds, runtime ou assets.

## Necessidade e alcance da garantia

VERIFICADO AGORA: `RpgSkillEngine.java:692` cancela sem evento; `:330` e `:340` removem histórico; `:86` limita eventos a 16. `SkillProtocol.java:22` não fornece execução nem geração. Duas histórias indistinguíveis no legado: início seguido de cancelamento silencioso com ator vivo; início ainda ativo cujo evento saiu do buffer. Deadline local (alternativa A) não distingue essas histórias. Evento terminal adicional (B) também pode nunca ser enfileirado antes do descarte. Só ativos completos provam inatividade, mas não sua causa. C acrescenta identidade, contexto e recibo retido de cada execução anunciada.

Garantia candidata: no mesmo contexto vivo, cada execução anunciada a um observador conserva resultado NORMAL/CANCELADA até ACK válido, mesmo perdidos os 16 eventos legados. Não promete fim instantâneo sob atraso arbitrário, histórico de execução nunca anunciada, continuidade após abandonar contexto, restart, autenticação ou save. Ativo/recibo é estado público visual, sem autoridade de combate.

## Identificadores e responsabilidade

Larguras abaixo são escolhas candidatas para o layout dos limites. Inteiros de 64 bits são positivos assinados, sem wrap; comparação por ordem, não subtração suscetível a overflow. Exaustão exige encerrar/resetar canal explicitamente antes de reutilização, sem interromper casts. Nenhum ID é credencial.

| Campo candidato | Fonte / criação / validade | Retenção, invalidação, risco e prova futura |
| --- | --- | --- |
| authorityEpoch, 128 bits | Instância de autoridade, aleatório novo ao construir servidor; antes de aceitar conexões | Só memória até encerramento. Novo processo nunca reutiliza deliberadamente; unicidade probabilística, não prova matemática. Não reutilizar UUID de personagem/token. T12 simula épocas distintas com contadores iguais. |
| contextEpoch, 64 bits | Owner aloca contador novo no escopo da autoridade por contexto de observador; reconexão, região, instalação/restauração de revisão ou reset explícito | Não deriva do hash. Novo contexto invalida lotes/ACK antigos. Fechamento libera apenas dívidas daquele observador. T14/T19; contador não volta ao restaurar RevisionCandidate. |
| participantId, 32 bits | Owner atribui na admissão; pode correlacionar ao atual Actor.id por tabela efêmera explícita | Roster associa Actor.id e geração. Sem nome/IP/UUID persistente. ID reaproveitado exige geração nova. T12/T23. |
| participantGeneration, 64 bits | Owner, nova admissão, novo mundo/ator e respawn; avanço antes da primeira captura da nova instância | Não é geração da vítima. Pode permanecer ao viajar sem trocar ator, mas contexto observador muda; troca de mundo sempre avança. Terminal velho retido conserva sua geração. T10/T12–14. |
| executionId, 64 bits | Engine recebe identidade da geração e incrementa por cast aceito de thunder_5 depois das validações | Chave K=(authority,participant,generation,execution). Nunca Event.sequence ou referência Java. Reservar número antes de expor ATIVA; falha anterior não anuncia. Libera objeto vivo no terminal; dívida passa ao owner. T02/T10. |
| cutId, 64 bits | Owner incrementa por captura dentro do contexto, mesmo tick sem avanço | Um corte identifica G/K/P imutáveis; lacunas por substituição são válidas. ACK só de corte publicado, não de intervalo numérico presumido. T07–09/T18. |
| transitionFrontier, 64 bits | Engine/owner serializam toda criação e terminal observado numa ordem global da autoridade | Captura contém todos os fatos até essa fronteira no escopo. Não regride em rollback de conteúdo; contexto delimita comparação. T07/T14. |

Proposta de fonte: engine mantém somente execução viva e terminal ainda não transferido; callback síncrono ao registro do owner, na mesma thread, transfere transições antes da remoção. Não manter log global permanente. Owner projeta aos observadores já inscritos e reservas em voo; sem observador/reserva, terminal pode ser descartado após captura da transição. `remove/clear` do engine não limpa o registro de dívidas do transporte. Cleanup do servidor libera todos os objetos após parar conexões; não persiste epochs.

## Máquina de estados e limpeza

| Transição | Instante e precondição | Consequência e teste |
| --- | --- | --- |
| INEXISTENTE → ATIVA | Cast validado; início no skillTick do mundo, chave atribuída e token instalado | Registrar centro/início/deadline, incremento de fronteira; não depender de emit. T01/T04. |
| ATIVA → ENCERRADA_NORMALMENTE | `LightningField.advance` depois de completar o laço autoritativo de quatro aplicações e guarda resolved | Registrar NORMAL antes de descartar execução; depois limpeza idempotente do token e marcador legado preservado. T02. |
| ATIVA → CANCELADA | Token não pertence mais à execução, incompatibilidade, remove/clear, morte, leave ou substituição, antes de destruir dados | Categoria pública mínima; sem impacto tardio. T03/T10/T13. |
| Terminal → mesmo terminal | Cancel/cleanup repetidos ou transição reobservada | Sem dano, nova fronteira ou dívida duplicada. T02/T10/T18. |
| Terminal → outro resultado/ATIVA | Proibida para K | Nova execução exige nova chave. Contradição interna bloqueia canal e diagnóstico limitado; não inventar resultado. |

VERIFICADO AGORA: `RpgSkillEngine.java:688` faz laço; `:689` chama cancel e emit. Portanto a futura limpeza precisa de resultado explícito anterior: cancel após NORMAL não o substitui. `RpgWorld.java:120` já compara token para limpar; preservar isso. No terminal sem vítimas ou com morte no primeiro golpe, NORMAL significa laço autoritativo concluído, não quatro eventos HIT.

`tick` em `RpgSkillEngine.java:300` move pending para work temporário. A instrumentação futura deve cobrir também descarte de trabalho dessa lista por predicado falso; observar apenas remove(pending) não é suficiente. Instrumentar a execução antes de descartá-la, sem chamar advance extra nem alterar combate. Se o laço de dano lançar exceção antes de concluir, não publicar NORMAL fictício: aplicar a política de falha preexistente do servidor; nenhuma promessa de recibo sobrevive à queda da autoridade.

Leave de um lançador: cancelar, transferir recibos dos observadores restantes e retirar ator físico. Dívida não exige sessão fantasma. Leave do observador: abandonar só sua retenção. Mudança global de revisão: registrar cancelamentos ainda identificáveis, encerrar contextos e suas garantias; novo baseline no contexto novo não transporta efeitos antigos. Isso não promete entrega de terminal em contexto abandonado.

## Corte completo e escopo

PROPOSTO: no owner, processar departures e comandos existentes, revisão/lifecycle, passo mundo → encontro → engine e invalidações finais; só então capturar. Revisão congelada ainda pode mudar contexto/roster/terminais sem avançar tick. A cadência de captura usa contagem de invocações do owner, independente de tick congelado, sem avançar simulação artificialmente.

Cada lote contém três seções vinculadas pela mesma chave de corte:

- G: gameplay físico, combate, aparências, quests e ficha privada já existente do destinatário, capturados nesse corte. Os oito atores continuam limite global do snapshot; roster de participantes tem até dois e exclui mobs/NPCs.
- K: recargas e eventos legados das demais skills do destinatário, sem thunder_5 no caminho novo. Não mudar eventos enviados a app 7. K não é fonte de verdade de thunder_5.
- P: roster completo (Actor.id, participante, geração), lista completa de ativos de thunder_5 da região ou cobertura DEGRADED explícita, e todos os terminais ainda devidos nesse contexto. Zero ativos em FULL significa nenhum ativo no corte; em DEGRADED significa desconhecido, não fim.

Cabeçalho comum: schema, autoridade/contexto, hash/região, cutId, tick global, fronteira, cobertura, motivo e flag frozen. P ativo contém K, centro físico, início/deadline/amostra no relógio da execução e transição de início. P terminal contém K, NORMAL/CANCELADA, tick efetivo no relógio daquela execução e transição terminal; motivo público enumerado, sem texto de exceção. Terminais podem citar participante fora do roster atual. Nenhuma lista de vítimas, cooldown alheio ou autenticação em P.

Reset explícito usa flag RESET_BASELINE no próprio lote novo, sem mensagem extra na fila controls4. Na mesma autoridade/contextEpoch só avança; mudar hash sem reset não basta. Consumidor invalida apresentação/montagem anterior ao observar cabeçalho válido de epoch maior com RESET_BASELINE, mas só aplica baseline/ACK depois do lote completo e do gate de conteúdo RESUME. Repetir flag até ACK do primeiro baseline. Lotes antigos em voo podem terminar antes do novo no TCP, mas nunca são reaplicados depois da adoção da epoch maior; autoridade diferente exige novo bootstrap/socket. Ao mudar região/revisão, contexto velho é explicitamente abandonado; a retomada por pressão no mesmo contexto, ao contrário, exige drenagem prévia. Cadência independente do tick congelado aplica-se somente ao canal novo; o agendamento legado permanece preservado.

Asserções de captura: FULL contém todos os ativos elegíveis da região com geração correspondente ao roster/G, nenhuma execução ativa com amostra ≥deadline, nenhuma chave ativa e terminal simultaneamente, fronteira ≥transições incluídas. Se não puder assegurar completude, publicar DEGRADED sem usar ausência como prova. Um resultado antigo e ativo novo podem coexistir com chaves distintas.

## Relógios

VERIFICADO AGORA: `RpgSkillEngine.java:288` clock global; `LightningField:678` usa skillTick do mundo; `RpgSessionWorld.java:362` avança mundos e `:366` atualiza engine. PROPOSTO: transmitir globalTick só para correlação G/K/P; startWorldTick, deadlineWorldTick e sampleWorldTick para cada execução. Calcular progresso exclusivamente sample−start, duração deadline−start=32; não subtrair Event.tick. Terminal inclui amostra terminal própria, mesmo ator já removido.

Em T+32, o mundo já retirou imunidade/controle; encontro pode agir; engine completa os quatro impactos; corte pós-step inclui terminal e não ATIVA. Freeze preserva todas as amostras; cutId pode avançar para lifecycle, mas não cria progresso. Flag frozen impede que B2 trate heartbeat novo como avanço de execução. Nem tempo de parede, Pong, cooldown ou ausência de evento confirma resultado. Frescor de 250 ms permanece candidato B2; duplicata não renova frescor, e recebimento recente não prova idade absoluta sob latência arbitrária.

## Anúncio, reservas e retenção limitada

PROPOSTO, NÃO APROVADO: 16 terminais de trabalho + capacidade total 18 slots por observador, com reserva para até dois ativos já expostos/em voo. Cada slot contém chave e estado RESERVED_ACTIVE ou TERMINAL_DUE; uma execução só ocupa um slot nesse observador. Execuções nascidas e encerradas entre capturas, nunca anunciadas nem em voo, não geram dívida retrospectiva.

Antes de colocar lote FULL na fila, owner reserva slot para cada ativo novo. Slot não é liberado por ACK de ATIVA: só ao terminar e receber ACK que contenha seu terminal, ou abandono explícito do contexto. Conversão de ativo reservado em terminal usa o mesmo slot, mesmo que o writer ainda não terminou de enviar o início. Assim terminações não precisam de alocação nova. Compartilhar referências imutáveis entre cortes; não copiar ledger de combate.

Substituição de lote não reivindicado pelo writer libera somente reservas exclusivas desse lote que comprovadamente nunca ficaram em voo/publicadas. Claim e troca de outgoing usam operação atômica; se houver dúvida, conservar reserva. Writer nunca libera dívida nem consulta world. Reserva pode ser conservadora para bytes parcialmente enviados; custo limitado, cleanup na desconexão. Terminal ocorrido durante write continua no slot; término de write só promove registro de publicação, não apaga o terminal.

Admitir um novo FULL exige terminais pendentes <16, total de slots após reservar todos os novos ativos ≤18 e espaço no ledger de publicados. Se falhar, entrar DEGRADED antes de anunciar qualquer ativo novo. No máximo dois ativos reservados preexistentes podem terminar; total ≤18. Novos casts continuam normais e não recebem reserva/apresentação apta a ocultar. Não cortar lista FULL para caber.

Se degrada por pressão, não cria novos anúncios, mantém terminais e reservas já devidos e continua enviando G/K e P degradado com recibos enquanto existir espaço de ledger. Caso ledger cheio, cortes degradados continuam, mas sem novos anúncios/recibos nem elegibilidade de ACK; os recibos permanecem retidos e os últimos cortes elegíveis continuam confirmáveis. Sinal explícito de ACK_INELIGIBLE no cabeçalho, com bit definido no schema candidato. Nenhuma perda silenciosa. Um peer que não aplica/ACK nunca retoma: memória fica limitada, combate segue, eventual timeout de transporte segue política já existente, sem nova expulsão por motivo visual.

Retomada: receber ACK válido, liberar dívidas cobertas; publicar terminais restantes quando houver espaço; aguardar terminal/ACK de todas as reservas antigas, drenar lote em voo e limpar outgoing antigo; então reset explícito com nova contextEpoch e baseline FULL. Não apagar dívida por timeout para fingir drenagem. Novo baseline reserva novamente ativos correntes, sem replay dos encerrados durante degradação.

## Publicação, concorrência e ACK

Owner mantém estado mutável de contexto, slots e ledger; reader só valida formato e deposita ACK; writer só lê bytes/DTOs imutáveis. Um outgoing substituível + um lote em voo. O writer reivindica lote inteiro e escreve seus fragmentos contiguamente; controles são processados entre lotes, não no meio. Nenhum socket ou espera no owner. Antes do primeiro byte, o lote já tem reservas e slot de publicação candidato.

Capturado/enfileirado não significa publicado. Publicado ao peer = todos os frames do lote escritos/flush concluídos com sucesso no socket; não prova aplicação. Writer deposita conclusão em caixa separada de capacidade um; não inicia outro lote novo até owner consumir conclusão. ACK pode chegar antes dessa notificação: conservar em caixa separada e processar depois de promover o corte publicado; não rejeitar apenas por corrida de threads. Write incompleto não torna corte ACK-elegível; fechamento abandona contexto.

PROPOSTO: ledger de até 32 descritores por peer, incluindo contexto/corte/fronteira e referências exatas dos slots/chaves presentes. O teto inclui descritores reservados para lote pendente e em voo, além dos publicados. Reservar descritor no owner antes de enqueue; substituir lote nunca reivindicado pode reutilizar sua reserva, por troca atômica. Writer não decide elegibilidade consultando ledger mutável. Não presumir que todos os números menores foram enviados: cortes substituídos deixam lacunas. Reservado não é publicado nem ACK-elegível. Quando cheio, somente lotes explicitamente degradados não elegíveis até ACK drenar. ACK válido do corte C permite podar descritores publicados ≤C: aplicação é monotônica; dívidas presentes em C podem ser liberadas, outras continuam. Não há autorização para liberar terminais criados após C, mesmo execução aparecendo ATIVA em C.

ACK contém authority/context/cut/frontier, ligado ao socket de origem; não aceita peerId escolhido pelo remetente. Cliente/harness emite só após validar/remontar todas as seções e aplicar atomicamente o corte, inclusive terminais de DEGRADED elegível. ACK não confirma dano e não muda sequência de gameplay. ACK futuro, contexto errado, fronteira diferente, corte não publicado/substituído ou replay de outra geração não libera nada. Duplicata de ACK já validado é no-op pelo watermark do contexto; ACK velho sem descritor não libera. Diagnóstico agregado, sem dados pessoais.

PROPOSTA de fila: inbox ACK separada de 4 por peer, owner consome até 4/peer/ciclo depois das conclusões de write e antes da captura. Sem Runnable na fila 64. Se cheia, descartar somente a entrada ACK recém-chegada, contar ocorrência e aguardar retransmissão do cliente; jamais descartar recibo. Limite candidato 30 ACK/s por peer dentro do teto total existente 120 mensagens/s (`LocalSimulationServer.java:106`), abuso não injeta trabalho ilimitado. Testar perda/repetição; timeouts/retransmissão do harness candidatos em 250 ms, sem usar esse relógio em combate. Política/throughput dependem de aprovação.

## Sequências exemplificadas, não execução

| Caso | Sequência candidata |
| --- | --- |
| Normal | K1 aceita em mundo 100; corte 10 FULL amostra 101/start100/deadline132 reserva K1; writer publica; ACK10 não libera reserva ativa. Em 132 quatro impactos → NORMAL; corte20 contém recibo; ACK20 libera slot. |
| Cancelamento vivo | K1 anunciada; fixture invalida token em T+15; CANCELADA antes da limpeza; G mantém ator vivo na origem; P com recibo da chave; ACK só após aplicação. Nenhum novo comando público de cancelamento. |
| Observador atrasado | Evento inicial saiu dos 16; primeiro FULL em T+19 traz K1 ativa/amostra correta. Se terminal ocorre antes de write terminar, reserva conserva dívida; próximo corte repete resultado até ACK. |
| Terminal velho/cast novo | K1 CANCELADA e K2 ATIVA coexistem; resultado K1 não limpa token nem reserva K2. |
| Overflow | 16 slots terminais +2 reservas ativas: DEGRADED antes de novos anúncios; as duas reservas convertem para terminais, total18; casts seguintes não são interrompidos. ACKs drenam, novo contexto/baseline permite retomada. |
| Ledger cheio | 32 descritores sem ACK: G continua em cortes degradados ACK_INELIGIBLE, corpo deve ficar visível em B2. ACK de corte realmente publicado abre espaço; terminais retidos são publicados em corte elegível de drenagem. |
| Revisão H→J→H | installRevision/recover invalidam contextos e avançam gerações independentemente do hash; ACK de H antigo não vale no H restaurado. Não recuperar progresso/cooldown por este contrato. |

O [wire candidato](ALPHA-002-B1-COMPATIBILIDADE-E-LIMITES.md) transporta essas semânticas com remontagem explícita. Os exemplos não comprovam runtime. A seleção de provas e suas limitações está no [plano de testes](ALPHA-002-B1-PLANO-TESTES.md).
