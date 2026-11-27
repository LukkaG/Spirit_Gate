# ALPHA-002-B-GATE — Compatibilidade e implantação proposta

20/11/2026. **Projeto, sem alteração de wire/runtime.** [Contrato candidato](ALPHA-002-B-GATE-CONTRATO-PROPOSTO.md), [evidências](ALPHA-002-B-GATE-RELATORIO-DECISAO.md), [testes futuros](ALPHA-002-B-GATE-TESTES-PLANEJADOS.md).

## Negociação real observada

`Protocol.java:7–17` separa envelope VERSION=1 de aplicações 6 (gameplay) e 7 (skills). `Hello.version` escolhe uma aplicação inteira; `Welcome` só informa ID (`Protocol.java:58–60`). Não há lista de capabilities, intervalo de versões ou resposta de negociação genérica. Helpers de suporte enumeram aplicações explicitamente; adicionar constante isolada não habilita herança de funcionalidades.

`LocalSimulationServer.java:88–102` aceita somente aplicações enumeradas e suportadas pelo mundo, exige criação para as aplicações de personagem, admite no owner e envia Welcome. Incompatível recebe Error. `LocalClient.java:122–131` envia Hello/CharacterCreate e exige Welcome; não faz fallback automático. `skillGame()` escolhe 7; `gameplay()` preserva 6 (`LocalClient.java:90–97`).

Somente app 7 recebe SkillProtocol.State e pode enviar Request de skill (`LocalSimulationServer.java:96–110`; `RpgSessionWorld.java:196–223`). App 6 recebe gameplay/combate, sem apresentação equivalente. O fluxo Radmin atual chama `LocalClient.skillGame` em `prototype/rpg/RadminSessionPanel.java:231`.

`Protocol.read`, linhas 125–127, recusa tipo desconhecido e bytes excedentes. Acrescentar campos ao frame legado causa falha de leitura. Mandar mensagem nova a app 7 antiga também pode encerrar a conexão. Flags de Actor e coordenadas não são um canal alternativo.

## Estratégias consideradas

| Estratégia | Resultado |
| --- | --- |
| Acrescentar bytes ao State app 7 ou flags em posições | Rejeitada: parser estrito, sem negociação, semântica física incompatível. |
| Enviar capabilities espontâneas depois de Hello 7 | Rejeitada: peer antigo não consentiu com novo tipo; não há probe seguro definido. |
| Introduzir sistema genérico de capabilities | Possível, mas amplia bootstrap e governança de todas as extensões; não demonstrado menor para uma única necessidade. |
| Nova aplicação negociada, com suporte existente explicitamente herdado | **Recomendação condicionada.** Reusa seleção por Hello e caminho de recusa, preservando 6/7. Exige aprovação de identificador e revisão de todos os gates. Nenhum número reservado aqui. |

Não se presume que “aplicação 8” esteja autorizada ou livre. O caminho encontrado suporta uma nova aplicação como estratégia, mas a escolha do número/schema/opcodes e sua reserva são decisões posteriores do responsável. A exigência é nova discriminação negociada; o envelope V1 não precisa necessariamente mudar.

## Bootstrap candidato

1. Cliente compatível escolhe a aplicação candidata apenas no modo habilitado para ela. Hello preserva sua codificação, com valor futuro aprovado. Envia criação de personagem pelo fluxo que for especificado para essa aplicação.
2. Servidor só aceita se implementa integralmente contrato, limites e confirmação. Não anunciar suporte quando há apenas novos eventos. Após admissão, confirmar contrato/schema/contexto por resposta exclusiva dessa aplicação, com posição no bootstrap definida e testada.
3. Cliente não oculta até confirmar suporte, terminar sincronização de conteúdo e receber primeiro lote completo correlacionado. Welcome isolado não certifica o novo contrato.
4. Em recusa inequívoca por incompatibilidade **antes da admissão**, encerrar o socket candidato. Fallback, se aprovado, usa conexão nova em app 7 ou 6 e aviso visual de capacidade reduzida. Não reenviar Hello em socket já admitido.
5. Timeout, erro genérico ou falha depois de Welcome não autorizam concluir servidor antigo nem fazer tentativas automáticas que criem participações duplicadas. Encerrar/confirmar término da tentativa e usar decisão explícita de reconexão; jamais recuperar progresso por esses IDs.

Política recomendada: nova apresentação só no contrato novo; oferecer entrada legada explicitamente identificada como degradada quando permitida pelo responsável. Não impor downgrade silencioso nem impedir app 6/7 de entrar em servidor novo por causa do recurso visual. Cliente antigo continua usando seu próprio renderer, inclusive limitações conhecidas.

## Matriz de compatibilidade

“Antigo” significa baseline desta GATE; versões ainda anteriores podem recusar app 7.

| Servidor | Cliente/aplicação | Wire e comportamento esperado | Limite |
| --- | --- | --- | --- |
| Antigo | Antigo 6 | Comportamento atual de gameplay/combate. | Sem canal de skill, sem quatro projeções equivalentes. |
| Antigo | Antigo 7 | Eventos e State atuais. | Sem geração/cancelamento recuperável; fusível visual legado de cinco segundos. |
| Novo | Antigo 6 | Mesmo formato e regras 6; recebe corpo físico/combate. | Não recebe a extensão nem seus recibos. |
| Novo | Antigo 7 | Mesmo formato 7 e marcadores iniciais/terminais atuais. | Cancelamento continua ambíguo nesse cliente; não prometer correção universal. |
| Novo | Novo, contrato negociado | Estado completo, gerações, resultados e confirmação; quatro projeções futuras. | Só após implementação/testes/aceite; sem autoridade local de dano. |
| Antigo | Novo solicitando contrato novo | Recusa explícita ou falha de negociação; não enviar dados novos no socket legado. | Fallback em nova conexão somente pela política aprovada. |
| Antigo com 7 | Novo em modo legado 7 explícito | Mundo/combate e apresentação conservadora: corpo visível; pode suprimir efeito complexo de thunder_5. | Não anunciar cancelamento seguro nem animação integral. Não se implementou essa melhoria nesta GATE. |
| Antigo com 6 | Novo em modo legado 6 explícito | Gameplay/combate sem skills equivalentes. | A criação/recursos precisam ser suportados pelo servidor; não falsear capacidade. |
| Novo | Observadores mistos | Mesmo combate e corpo autoritativos para todos; apresentação por contrato de cada conexão. | App 6 pode ver corpo que peer novo oculta visualmente; app 7 antiga pode atrasar restauração. |
| Novo → antigo durante rollback | Cliente novo já conectado | Encerrar sessão de ensaio antes de substituir processo; renegociar em nova conexão. | Sem conversão em pleno socket nem promessa de progresso entre conexões. |

## Impacto por classe/módulo na fase futura

Todos os caminhos Java abaixo ficam sob `server/src/main/java/com/projetok/`. Não foram alterados.

| Arquivo | Mudança candidata e cautela |
| --- | --- |
| `rpg/RpgSkillEngine.java` | Expor identidade/estado/resultado por execução; registrar cancelamento antes de remover. Separar resultado normal da limpeza comum; manter laço de dano e ledger. |
| `rpg/RpgWorld.java` | Relacionar token e relógio da execução a consulta de apresentação no owner, se necessário. Não tornar token Java público nem mudar colisão/imunidade. |
| `multiplayer/RpgSessionWorld.java` | Geração/época efêmeras; captura de roster+ativos+recibos no owner; invalidar contexto em installRevision/leave. Rever checks exatos de app 7, inclusive step, skill, básicos de arco/sentinela e snapshots. Não mexer em persistência. |
| `multiplayer/SessionSimulation.java` | Contrato opt-in para suporte/captura, se necessário; defaults preservam Coop e servidores sem skills. |
| `multiplayer/Protocol.java` | Nova discriminação aprovada, mensagens explícitas e helpers de suporte. Manter codecs 6/7 e limites; não reutilizar Actor.flags ou campos de posição. |
| `multiplayer/SkillProtocol.java` | Preservar DTOs/codecs antigos. Definir DTOs novos em seção/classe dedicada somente após decidir formato. A geração existente de Request é do alvo e não muda de sentido. |
| `multiplayer/LocalSimulationServer.java` | Negociar, validar ACK e publicar lote imutável correlacionado para peer compatível. Writer sem acesso a objetos mutáveis do mundo; filas limitadas e retenção por conexão. Preservar prazo de negociação e capacidade dois. |
| `multiplayer/LocalClient.java` | Bootstrap candidato, montagem de lote, proteção de época/geração/ordem e ACK após reconciliação. Expor capacidade confirmada, não apenas booleano solicitado. Reconnect renegocia e zera memória de apresentação. |
| `multiplayer/NetworkSkillPresentation.java` | Ocultação por chave completa, progresso por ticks, resultado explícito, proteção por frescor, quatro projeções ordenadas. Ignorar thunder_5 legado no modo novo; preservar demais skills/cache. |
| `multiplayer/RemoteTimeline.java` | Separar ocultação desta skill do predicado de intangibilidade visual em sample. Não remover corpo nem mudar snapshots; revisar contexto do histórico. |
| `multiplayer/RpgNetworkClientLauncher.java` | Alimentar contexto/lote consistente e capacidade confirmada, corpo e ecos separados; limpeza de listener/timer no fechamento e reconexão; usar preferências existentes. |
| `prototype/rpg/RadminSessionPanel.java` | Escolha de aplicação em worker; informar fallback sem falsa continuidade e sem reconexão duplicada. |
| `multiplayer/RevisionCoordinator.java` | Revisar compatibilidade via helpers e informar ativação/restauração para época de apresentação. Não redesenhar publicação nem autorizá-la; preferir integração em installRevision. |
| `prototype/rpg/LauncherSession.java`, `SessionGameLifecycle.java` | Rever posse/descarte da sessão e retorno/reconnect; só alterar se o bootstrap novo exigir. Não transferir posse do servidor para efeito visual. |

Não há múltiplos módulos Maven cliente/servidor para essa extensão: esses fontes estão no módulo `server/pom.xml`, Java 17. `tools/server_quality/pom.xml` pertence ao apoio de qualidade; não é contrato de rede. POM não declara Kryonet: o transporte inspecionado usa sockets/DataInputStream/DataOutputStream.

## Rollout e rollback propostos

1. Aprovar arquitetura, identificadores, limites, fallback e matriz de testes. Não ativar arte/contrato por este documento.
2. Em fase autorizada, implementar em cópia isolada, preservar codecs e capturar golden bytes 6/7. Gate de servidor/protocolo primeiro, apresentação depois.
3. Habilitação opt-in de cliente e servidor em ensaio local; comprovar peers 6/7 mistos. Dois peers simultâneos como limite atual; usar sessões separadas para a matriz, sem aumentar capacidade.
4. Homologar GUI, rede física/Radmin e launcher EXE em frentes autorizadas. Builds/publicação exigem autorização própria.
5. Rollback inicial desabilita a entrada candidata e reconecta em modo aprovado. Não retirar codec enquanto houver peer negociado ativo. Troca de binário só após encerrar ensaio, sem execução pendente.

Rollback não recupera personagem efêmero entre conexões nem transfere recargas entre revisões; essas lacunas anteriores continuam. Não integrar ORG-03/D33, saves ou laboratórios R3. Não alterar manifests/updates/distribuição nesta GATE.
