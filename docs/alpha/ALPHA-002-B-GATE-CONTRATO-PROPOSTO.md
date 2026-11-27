# ALPHA-002-B-GATE — Contrato proposto para Quatro Relâmpagos

Data: 20/11/2026. Estado: **proposta para aprovação, sem implementação**. Baseline e evidências verificáveis: [relatório de decisão](ALPHA-002-B-GATE-RELATORIO-DECISAO.md). Negociação e impactos: [compatibilidade](ALPHA-002-B-GATE-COMPATIBILIDADE.md). Validação futura: [testes planejados](ALPHA-002-B-GATE-TESTES-PLANEJADOS.md).

## Objetivo e escolha

Recomenda-se C: contrato negociado com identidade de participação/geração/execução, ciclo de vida explícito e snapshot completo das execuções relevantes. A extensão é de apresentação; não concede autoridade de combate ao cliente. Não se escolhe nesta GATE número de aplicação, opcode, versão de schema ou nome definitivo de campo.

A menor forma recomendada de C usa **estado completo e recibos terminais repetidos até confirmação**, dispensando um segundo fluxo novo de eventos de início/terminal. O cliente pode produzir transições visuais a partir desses dados. Eventos legados das demais skills continuam com seu contrato. Um eventual evento novo pode reduzir latência, mas não é necessário para correção e nunca substitui estado recuperável.

O recibo terminal é necessário se for exigido distinguir fim normal de cancelamento após perder o evento: uma lista apenas de ativos prova inatividade no corte, mas não sua causa. Guardar somente o último resultado por jogador também perde o resultado de uma execução observada quando outra o sobrescreve. Essa diferença não pode ser escondida sob o termo “reconciliação”.

## Invariantes obrigatórias

1. Corpo físico fixo, vivo/presente conforme o mundo, com colisão normal. Preservar seleção, hitbox, posição no snapshot e minimapa. Nenhum dash envia intenção MOVE ou altera coordenada do ator.
2. Janela de imunidade e controle exclusivamente autoritativa: `[T,T+32)` no relógio da execução. No tick terminal a janela expirou. Quatro aplicações de dano permanecem concentradas no terminal, com seleção/ledger atuais. Quatro projeções visuais não são quatro instantes de dano.
3. Não chamar `skillReappear()` ao encerrar esta skill, retirar sessão, restaurar progresso ou redefinir cooldown. O término de apresentação não executa nenhuma dessas ações.
4. Execução antiga não pode ocultar ou encerrar execução de outra geração. Identidade pública de apresentação nunca é prova de posse, autenticação ou recuperação de personagem.
5. Ausência no histórico de eventos, posição, cooldown e silêncio não provam cancelamento. Ausência só prova inatividade em snapshot completo, fresco, de escopo e população explícitos.
6. Dados novos somente para conexão que negociou o contrato. Bytes e semântica das aplicações 6/7 permanecem preservados.
7. No estado inválido, incompleto ou velho, restaurar o corpo e suspender a apresentação dependente do contrato; registrar motivo. Isso não afirma que a imunidade autoritativa terminou.

## Identidades e dados conceituais

Todos os rótulos desta seção são provisórios; formato binário e larguras dependem de aprovação e prova de tamanho.

| Informação | Emissor/fonte | Regra necessária |
| --- | --- | --- |
| Época da autoridade | Instância do servidor | Identidade opaca não reutilizada após restart; distingue contadores reiniciados. Não persistir token de recuperação. |
| Época de contexto observado | Owner/coordenador | Muda em reconexão, transição de região, instalação/restauração de revisão ou reset explícito do canal visual. Hash igual não elimina a mudança de época. |
| Revisão e região | Owner | Hash real e região observada. Voltar a uma região/revisão anterior não revalida efeitos antigos. |
| Participante público | Coordenador | Referência efêmera ao ator admitido, associada a `Actor.id`; não publicar UUID de save/conta. |
| Geração do participante | Owner | Nova em substituição de ator/mundo ou nova admissão, mesmo com ID numérico igual. Domínio não é geração de ator; seu cancelamento usa a execução correta. |
| Identidade de execução | Engine, registrada pelo owner | Contador monotônico por geração, sem reutilização; chave completa inclui autoridade, participação e geração. Não reutilizar `Event.sequence`, geração de vítima ou objeto Java como identidade wire. |
| Identificador do corte/snapshot | Owner | Ordem estrita por contexto, inclusive se tick não avançou; identifica atomicamente roster, estado físico e apresentação. |
| Fronteira de transições | Engine/owner | Contador monotônico das mudanças do ciclo de vida incluídas no corte. Não é o contador legado de eventos. |
| Roster completo | Owner | IDs e gerações dos participantes observáveis no corte; distingue ator novo, ausente e morto, vinculado ao snapshot físico correspondente. |
| Conjunto completo de ativos | Engine → owner | Uma entrada por execução válida de `thunder_5` no escopo; inclui skill, chave, centro autoritativo, relógio, início, deadline e estado ATIVA. Lista vazia é explícita. |
| Recibos de encerramento | Engine → owner | Chave exata, resultado NORMAL/CANCELADA, tick efetivo, ordem de transição e motivo público mínimo. Repetir enquanto não confirmados. |
| Confirmação de reconciliação | Cliente → owner | Confirma apenas corte realmente enviado e aplicado, no contexto correto. Libera retenção visual; nunca afeta combate. |

Não é necessário publicar domínio, nome adicional, vítimas paralisadas, inventário, XP, cooldowns alheios, IP, segredos ou credenciais. Centro e skill são informação visual da região. Recargas privadas continuam no frame privado existente. Motivos públicos podem ser categorias limitadas como interrupção, saída ou substituição; não incluir detalhes internos/exception text.

## Fonte de verdade e transições

Fonte de verdade: a própria execução aceita e seu token no engine/mundo, consultados no owner. A extensão deve observar os caminhos reais, sem reconstruir ativo a partir do histórico. `skillFixedExecution()` sozinho também não basta: retorna falso na borda de prazo antes de `LightningField.advance()` registrar o resultado normal.

| Origem | Destino | Causa e requisito |
| --- | --- | --- |
| Inexistente | ATIVA | Cast aceito e token instalado; atribuir chave uma única vez. |
| ATIVA | ENCERRADA_NORMALMENTE | Terminal real processado; registrar resultado depois do laço autoritativo de impactos e antes de publicar o corte. |
| ATIVA | CANCELADA | Interrupção antecipada, token substituído, remove/clear, morte, saída, domínio/região/revisão incompatíveis; registrar antes de apagar o estado necessário. |
| Encerrada | Mesmo resultado | Repetição idempotente; não emitir novo dano/recibo lógico. |
| Encerrada | ATIVA ou outro resultado | Transição proibida para a mesma chave. Nova execução exige nova chave. |

Hoje o terminal normal chama `cancel()` como limpeza comum. A implementação futura precisa separar **resultado normal** de **limpeza de token**; instrumentar toda chamada de `cancel()` como CANCELADA classificaria o sucesso incorretamente. Não alterar a ordem/cálculo dos impactos para resolver essa distinção.

Substituição encerra a execução velha como CANCELADA/substituída, sem tocar no token novo. No mesmo corte podem coexistir recibo velho e ativo novo. `remove` e `clear` não podem apagar recibos ainda devidos a observadores. Saída do roster não precisa manter o ator físico para manter seu recibo visual. Troca de contexto pode invalidar toda a apresentação antiga sem transportar efeitos entre mundos; seu reset deve ser explícito, não inferido do hash.

## Relógio, deadline e quatro projeções

Há dois relógios no código: `RpgSkillEngine.clock`/`Event.tick` acompanham o coordenador; `LightningField.start`/deadline usam `RpgWorld.skillTick()`. Uma admissão tardia não deve pressupor valores absolutos iguais. O DTO candidato precisa transmitir uma base temporal inequívoca: início, deadline e amostra corrente no relógio da execução, junto do tick global do corte. Alternativa equivalente: normalização explícita pelo servidor com prova da relação entre relógios. Não expor apenas um deadline global calculado por suposição.

Progresso confirmado = amostra da execução − início, limitado a `[0,32]`. Duração = deadline − início = 32 no contrato atual. Janela ativa somente se amostra < deadline e resultado ATIVA. Pausa de simulação não consome ticks autoritativos. No terminal, mundo → encontro → engine continua a ordem atual: controle/imunidade expirados, possível ação da IA, quatro aplicações no engine. Um snapshot pós-step não pode declarar a execução ativa além do prazo.

Proposta visual, sujeita a aceite humano: quatro segmentos ordenados `[0,8)`, `[8,16)`, `[16,24)`, `[24,32)`. São posições de projeção relativas ao centro, não trajetória física e não escolha de vítimas. Observador que entra em 19 começa no terceiro segmento; não repete os anteriores. Queda de frames salta fases expiradas sem rajada. Movimento reduzido usa flashes estáticos limitados. Orientação/pivô e direções disponíveis pertencem à frente visual posterior; não se encomendou arte nesta GATE.

Após confirmação de terminal normal pode haver dissipação curta sem ocultação e sem hit local. Cancelamento restaura o corpo imediatamente na aplicação da confirmação e descarta projeções futuras. Não desenhar cortes terminais de sucesso por mero deadline local ou ausência do ativo.

## Corte completo, ordenação e publicação

1. O owner processa comandos/lifecycle/step existentes e captura um corte imutável. Roster e ativos representam a mesma revisão, região, geração, tick e fronteira de transições.
2. O corte declara escopo: todas as execuções de `thunder_5` dos participantes observáveis naquela região, e não apenas “eventos recebidos”. Também transporta recibos pendentes pertinentes àquele observador, mesmo para ator que acabou de sair do roster.
3. Publicar fisicamente gameplay e apresentação como um lote imutável substituível. Writer de socket só lê esse lote. Na nova aplicação, frames correlacionados carregam identificação de corte; cliente só confirma reconciliação quando tem o par correspondente. Não anexar a um gameplay velho um `volatile skillSnapshot` novo.
4. Cada frame continua limitado a 4096 bytes. Se o lote ocupar mais de um frame, o cliente recebe todos os componentes antes de tratar ausência como prova. Fragmento incompleto/overflow não significa conjunto vazio. Definir prazo de montagem e no máximo um lote pendente.
5. Cortes antigos, contexto divergente ou fronteira regressiva são recusados. Mesmo tick com identificador maior é válido para transição sem avanço de simulação; duplicata é idempotente. Ordens inválidas geram diagnóstico e apresentação conservadora.
6. Na nova aplicação, `thunder_5` legado não alimenta o caminho de ocultação: evita apresentação dupla e replay de início antigo. Demais skills conservam seus eventos. Servidor mantém os marcadores antigos para peers app 7.

TCP preserva ordem dos bytes entregues, mas não recupera snapshots substituídos antes do envio, eventos removidos pelo engine nem estados que a EDT não chegou a consumir. Os recibos são retenção de **estado**, independentes desse histórico de 16 entradas.

## Recibos limitados e confirmação

O servidor registra quais execuções foram anunciadas em lotes publicados para cada observador compatível. É seguro reter também para lote substituído que o observador nunca viu: isso apenas produz recibo idempotente sem efeito visual. Uma execução nunca anunciada a esse observador e já encerrada não precisa ser reencenada nem ter seu passado integral exportado.

Para toda execução anunciada, manter seu resultado terminal até receber confirmação de um corte que incluiu esse resultado. Confirmação acumulativa só libera recibos cobertos de fato pelo corte enviado; rejeitar confirmação futura, de outra conexão/contexto ou de lote não enviado. O cliente confirma após aplicar estado/limpeza, não após finalizar animação. Uma confirmação não pode confirmar transições que surgiram depois daquele corte.

Limites candidatos, **não política aprovada**: dois participantes e dois observadores como hoje; até 16 encerramentos pendentes por observador, com reserva adicional de dois resultados para ativos já anunciados. Ao atingir o limite de admissão visual, parar de anunciar novas execuções como aptas a ocultar; emitir modo degradado explícito, restaurar o corpo e continuar enviando recibos pendentes até confirmação. Não descartar silenciosamente recibos nem rejeitar casts/dano por falta de espaço de apresentação. Execuções novas durante degradação podem ser omitidas do efeito, com cobertura marcada como indisponível; ausência nesse modo não é prova de fim. Depois de drenar, exigir novo corte completo de baseline para retomar ocultação de execução ainda ativa.

Desconexão ou reset explícito encerra a continuidade daquele observador e libera retenção por conexão. Isso não cancela execução de combate. Contexto novo começa com snapshot completo atual; nenhum efeito antigo é transportado. Resultado histórico de execução nunca observada ou de contexto já abandonado não é prometido. A garantia é recuperar estado atual e resolver exatamente as execuções anunciadas no contexto contínuo, mesmo após perda de eventos/lotes. Auditoria histórica ilimitada exigiria outro escopo.

Essa política evita crescimento ilimitado e evita perder a causa do encerramento de uma execução que ainda pode estar oculta no cliente. Remover confirmação e guardar só um último resultado seria menor em bytes, mas não equivalente nos cenários de várias execuções entre consumos; requereria relaxar o aceite.

## Reconciliação no cliente

Ordem de aplicação, na EDT ou mecanismo já usado para apresentação:

1. Validar negociação, contexto, identificação do lote, roster completo, limites, relógios e ordem. Invalidar memória de ocultação imediatamente em troca de autoridade/conexão/contexto.
2. Resolver recibos da chave exata. NORMAL/CANCELADA são fatos do servidor; não executar hits nem recriar fase oculta para terminal sem início.
3. Associar atores às gerações do roster do mesmo corte. Geração nova elimina efeito velho. Ausência/morte só vale no corte correto, nunca em snapshot físico anterior ao início.
4. Reconciliar o conjunto ativo completo. Início perdido é recuperado pelo ativo com progresso atual. Ativo conhecido ausente confirma inatividade naquele corte; consultar seu recibo para classificar causa. Se recibo devido faltar, restaurar corpo, registrar inconsistência e solicitar baseline, sem inventar NORMAL/CANCELADA.
5. Deduplicar por chave e fronteira; evento antigo nunca reabre execução coberta pelo corte. Nova execução do mesmo participante usa nova entrada, e terminal velho não a remove.
6. Confirmar o corte aplicado. Se cobertura indisponível, manter somente limpeza/recibos e não habilitar ocultação até baseline completo.

Casos: cancelamento com ator vivo encerra por recibo; início/terminal descartados são recuperados por ativo/recibo; dois lançadores têm chaves independentes; ID reciclado muda geração; ingresso tardio usa fase corrente; reconexão/região/revisão limpa contexto. Retransmissão não reinicia fase nem repete corte. Veja a matriz de testes.

## Proteção visual e frescor

Proposta conservadora a aprovar: corpo visível, projeções dependentes do contrato suspensas e diagnóstico local quando contrato não validável. Não anunciar “imune” ou “cancelada” por esse fallback. Remover ocultação independe da autoridade continuar imune.

O deadline autoritativo usa ticks recebidos. Interpolação curta em parede pode suavizar desenho, mas não comprova fim/cancelamento nem prolonga ocultação. Candidato de frescor: 250 ms desde recebimento de um **novo corte completo validado**, sem renovação por duplicata, Pong ou repintura. No máximo 250 ms após perder atualizações válidas, restaurar o corpo; o valor requer aceite e teste sob rede real. Ao retornar, só reocultar com corte mais novo, completo e ativo ainda na janela. Congelamento prolongado pode degradar a apresentação mesmo sem avançar simulação; é escolha de segurança visual, não mudança de deadline de combate.

Não há garantia de cancelamento instantâneo em rede atrasada: o cliente converge quando aplica confirmação; sem confirmação, o limite de frescor apenas impede ocultação órfã. Um corte novo para o receptor pode ter passado tempo em trânsito: recebimento recente não prova idade absoluta pequena. Recusar cortes anteriores ao último corte físico/contextual validado e não tratar o limite de 250 ms como prova de atualidade da autoridade. Sob atraso arbitrário, a única garantia é relativa ao último estado confirmado, com degradação conservadora; provar atualidade absoluta exigiria hipótese de latência ou protocolo adicional. Dois PCs/Radmin devem medir esse compromisso, sem confundir o limite visual com SLA autoritativo.

## Renderização e limites de recursos

Ocultação afeta somente corpo/cosméticos normais; manter nome/indicadores, seleção e minimapa conforme decisão visual futura, sem remover ator do modelo. O callback atual também suprime nome; esse detalhe precisa de aceite de UX. Quatro projeções usam estado separado e cache existente; nenhuma decodificação de PNG por frame.

`RemoteTimeline.sample` recebe hoje `hidden` como predicado de intangibilidade para correção de contatos visuais. Para `thunder_5`, ocultação não significa corpo intangível: desvincular esse uso somente para esta skill, preservando as investidas realmente intangíveis. Não alterar coordenadas do snapshot para acomodar ecos.

Complexidade alvo no owner: O(participantes + ativos + recibos limitados por peer), memória limitada por dois peers. Sem disco, banco, DNS ou escrita de socket no owner. Taxa segue snapshots configurados de 10/15/30 Hz; confirmação pode ser acumulada e limitada à mesma taxa, passando por fila limitada e validação do owner, sem compartilhar semântica de sequência de comandos de combate.

Orçamento candidato para o frame de apresentação: cabeçalho ≤192 bytes, duas entradas ativas de até 128 bytes, 18 recibos de até 96 bytes = **2176 bytes**, antes de eventual roster separado (reservar até 128 bytes: total ≤2304). É envelope de projeto, não medição nem layout aprovado. Textos devem ser limitados; compartilhamento de contexto no cabeçalho evita repetir hashes. Verificar serialização real, prefixo/envelope e pior caso antes de reservar bytes; não aumentar MAX_FRAME. Gameplay permanece em frame separado, com prova de que a associação de corte não ultrapassa seu limite. Se não couber, redesenhar o envelope novo antes da implementação, sem truncar completude.

## Decisões ainda humanas

Escolher rota de versionamento; confirmar se a distinção exata de resultado por execução anunciada justifica recibos/confirmação; aceitar degradação ao atingir limite; aprovar frescor e orçamento; definir UX de nomes/dissipação e política explícita de downgrade. Nenhuma dessas escolhas foi ativada nesta documentação.
