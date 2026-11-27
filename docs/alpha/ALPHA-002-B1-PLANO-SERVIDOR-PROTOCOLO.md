# ALPHA-002-B1 — Plano de servidor e protocolo

20/11/2026 — **ESPECIFICAÇÃO PREPARADA, NÃO IMPLEMENTADA. Implementação bloqueada até B1.0 aprovado.**

## Contexto, autorização e baseline B1-00

A autorização desta rodada limita-se a seis MDs novos. C foi aprovada como direção arquitetural; suas escolhas operacionais abaixo são **PROPOSTAS**, não reservas nem autorização de código. NÃO EXECUTADO: Java, testes executáveis, Maven/JUnit, wrapper de qualidade, TCP, GUI, servidor, cliente, imagens, benchmark, commit/push/build/release. A skill aplicada foi `.agents/skills/spiritgate-server-engineer/SKILL.md`; sua recomendação geral de testes fica subordinada à proibição atual.

| Item | VERIFICADO AGORA, antes da escrita |
| --- | --- |
| Raiz | `C:/Users/lucas/Documents/GitHub/Projeto-K` |
| Data de referência | 20/11/2026, America/Sao_Paulo |
| Branch | `beco` |
| HEAD | `11f4cbe5cc4586e0ea2744f97951c671941f2491` |
| Commit recente | `11f4cbe Integra VFX REA, consolida alteracoes locais e atualiza teste portatil` |
| `git diff --stat`, `git diff --check` | Sem saída; nenhum diff rastreado inicial |
| `git status --short` | Sete MDs não rastreados preexistentes, abaixo; nenhum modificado rastreado |
| Maven | `server/pom.xml:1`, módulo `com.projetok:projeto-k`; Java 17 em `:22`; cliente e servidor na mesma árvore. `tools/server_quality/pom.xml:1` é projeto auxiliar, não módulo cliente separado. Não há POM agregador identificado. |
| Monitor | `logs/README.md:1` e `logs/monitor/status.json` lidos: pendentes/falhas vazios, registro antigo; não prova processo ativo nem ausência de erro atual. Seis TXT inventariados em `logs/erros/`, sem atendimento nesta rodada. |

Os sete arquivos abaixo foram lidos e tiveram SHA-256 capturado antes da escrita. O inventário cobre os não rastreados visíveis ao Git; não é inventário criptográfico integral dos ignorados ou dados pessoais.

| Arquivo preexistente sob `docs/alpha/` | SHA-256 inicial |
| --- | --- |
| ALPHA-002-B-GATE-COMPATIBILIDADE.md | 11505770183A6F0760D8EF975ECDA57FD8F1AFE7C5B9203F7E4EEA408A2EA6D6 |
| ALPHA-002-B-GATE-CONTRATO-PROPOSTO.md | FC9DCA17F1391F354612996CF9D65C0F89F28AE2F11A762051080E6DA6DF8A4D |
| ALPHA-002-B-GATE-RELATORIO-DECISAO.md | 9EEB52A96F3116CFF13F1F48E7C8D1698D152BB522515165377453AB6C1CC7DB |
| ALPHA-002-B-GATE-TESTES-PLANEJADOS.md | 9781330B68FE6C720D69FA3AEE95DC79588DABF059E5DBEA0C533751969DA83A |
| ALPHA-002-B-INTEGRACAO.md | EB6621343091B13C4FAC7BE02080824EE37FE2CC258CF4ED629ECF84F0F4FA17 |
| ALPHA-002-B-VISUAL-RELATORIO.md | 2D7A149CC286BB7A263CF53388732E82EF63185CA0F03F4B487B6F38368D92FC |
| ALPHA-002-B-VISUAL-TESTES.md | 3C494CA743508A9B5058DEF681B8CC13145B43517384206C2F17ABEC6B6976E1 |

Nenhum dos seis nomes B1 existia. Os documentos GATE e B são evidência local preexistente, mesmo sem commit. A frente A está presente no código de produção e seus quatro documentos estão rastreados; isso não demonstra distribuição ou homologação do binário atual. Os 242 testes da A são **REPORTADOS HISTORICAMENTE**, não reexecutados.

## Governança e precedência

Lidos `AGENTS.md`, os quatro GATE, os quatro A e os três B relacionados. Plano Diretor efetivo: `.task-checkpoints/CORUJAO-IX/TASK-223/user-directive.txt:1`; suas seções 2, 7, 9, 13–15 exigem preservação, testes reais e reversão. A seção 14 histórica pede checkpoints por TASK; esta rodada é especificação documental com autorização posterior estrita a seis MDs, não execução de uma TASK daquele pacote. Não se abriu checkpoint nem se atualizou documentação histórica. Se a aprovação futura exigir checkpoint, sua localização e escrita devem constar expressamente da nova autorização.

Consultados como histórico `docs/TASK-225.md`, `TASK-225-R1.md`, `TASK-225-R2.md`, `TASK-225-R3.md`, relatórios finais R1/R2/R3, ADR R3 e `docs/A04-CONTRATO-ENCERRAMENTO-PROPOSTA-2026-11-18.md:1`. A retirada com recuperação e o prazo 92 pertencem ao contrato anterior. A frente A e o código atual prevalecem. ORG-03, D33 e experimentos 193–196 não são dependências desta B1. O adendo `docs/ALPHA-001-ADENDO-PLANO-V1.md:93` mantém gates físicos/distribuição separados.

## Inventário estático por método

Prefixo J = `server/src/main/java/com/projetok/`. Todas as referências desta tabela foram pesquisadas novamente no checkout acima; são **VERIFICADO AGORA**, não resultado de execução. Os rótulos E abaixo são locais a B1, não substituem E01–E21 históricos da GATE.

| Ref. | Caminho:linha e função | Contrato observado / impacto futuro |
| --- | --- | --- |
| E1 | `J/rpg/RpgSkillCatalog.java:148`, definição thunder_5 | Duração 32, raio 110, energia 40, cooldown 270, quatro impactos, intervalo catalogado 8 e base 14. Não distribui dano por oito ticks. |
| E2 | `J/rpg/RpgWorld.java:110`, `skillFixedExecution`; `:116`, `skillBeginLightning`; `:120`, `skillEndLightning`; `:122`, `skillOwnsLightning` | Janela finita e token por referência; owns permite terminal após deadline, fixed não. Limpeza do token velho não apaga novo. |
| E3 | `J/rpg/RpgSkillEngine.java:677`, `LightningField`; `:685`, `advance`; `:692`, `cancel` | Início no clock do mundo, token, marcador legado ±1; laço de quatro impactos antes de cancel/terminal normal. Cancel isolado não emite resultado. |
| E4 | `J/rpg/RpgSkillEngine.java:288`, `clock`; `:294`, `tick`; `:330`, `remove`; `:340`, `clear`; `:784`, `emit` | Invalida mundo/HP/região/domínio; remove/clear apagam eventos; buffer global 16 (`:86`). Clock global difere da idade do mundo. |
| E5 | `J/rpg/RpgWorld.java:238`, dano; `:551`, `skillTick`; `:650`, `tick`; `J/rpg/SharedRpgEncounter.java:107`, laço de IA | Imunidade e controle dependem da janela, sem renderer; mundo incrementa ticks em `:661`; preservar ordem e contribuição por área. |
| E6 | `J/multiplayer/RpgSessionWorld.java:196`, `skill`; `:216`, `skillsSnapshotFor`; `:225`, `gameplaySnapshotFor` | Consulta atual só eventos filtrados por sessão/região e recursos do próprio peer. Gates exatos de aplicação 7. Captura nova deve ocorrer no owner. |
| E7 | `J/multiplayer/RpgSessionWorld.java:188`, `installRevision`; `:239`, domínio; `:299`, `leave`; `:302`, `visitEditorRegion`; `:311`, `request`; `:325`, limpeza | Pontos de invalidar contexto/geração e registrar terminal antes de destruir. Domínio/travel normais são bloqueados durante janela; não inventar comando público de cancelamento. |
| E8 | `J/multiplayer/RpgSessionWorld.java:357`, `step`; `:394`, `snapshot`; `:396`, `snapshotFor`; `:398`, `combatSnapshotFor` | Revisões antes do freeze; mundo → encontro → engine; corte deve ser pós-lifecycle/pós-step. Ator legado não tem geração. |
| E9 | `J/multiplayer/SessionSimulation.java:4`, interface; `:21`, `supportsSkills`; `:23`, snapshot | Default sem suporte; futura consulta opt-in preserva backends Coop. Não adicionar acesso do writer ao mundo. |
| E10 | `J/multiplayer/Protocol.java:7`, constantes; `:16`, helpers; `:58`, Hello; `:61`, Actor; `:72`, write; `:103`, read | Envelope V1, aplicações 1–7 enumeradas, tipos 1–22, frame body ≤4096, atores ≤8. Parser estrito e campos de tamanho definidos. |
| E11 | `J/multiplayer/SkillProtocol.java:22`, Event; `:34`, State; `:57`, writeState; `:69`, readState | Sem execução/geração/cancelamento; cinco cooldowns privados, 16 eventos. Geração de Request é do alvo. |
| E12 | `J/multiplayer/LocalSimulationServer.java:10`, capacidade; `:13`, comandos; `:34`, loop owner; `:77`, Peer; `:88`, negociação; `:103`, writer | Dois peers; comandos 64, controles 4, outgoing 1. Gameplay em outgoing e skillSnapshot volatile são separados. Cadência 10/15/30 Hz; sem I/O de socket no owner. |
| E13 | `J/multiplayer/RevisionCoordinator.java:75`, ativação; `:84`, admissão; `:90`, depart; `:103`, recover; `:106`, step | Instala/restaura e congela. Mesmo hash restaurado não prova mesma instância/contexto. |
| E14 | `J/multiplayer/LocalClient.java:95`, skillGame; `:122`, Hello; `:134`, reader; `:142`, reconnect | App 6/7 explícita; rejeita mensagens inesperadas; nova conexão efêmera. Ler para compatibilidade, não alterar em B1. |
| E15 | `J/multiplayer/NetworkSkillPresentation.java:69`, hidden; `:136`, update; `:205`, expire; `J/multiplayer/RemoteTimeline.java:41`, sample; `J/multiplayer/RpgNetworkClientLauncher.java:77`, renderer; `:203`, timeline | Fusível 5000 ms e mapa por player; hidden participa da correção de contatos. Separação futura em B2, efeitos em B3. |
| E16 | `J/prototype/rpg/RadminSessionPanel.java:231`, conexão | Usa LocalClient.skillGame; sem ativação nova nesta B1. Radmin físico é C. |
| E17 | `server/src/test/java/com/projetok/rpg/Alpha002LightningTest.java:112`, quatro impactos; `:125`, lifecycle; `:143`, token velho; `:152`, áreas; testes multiplayer Alpha002LightningSessionTest/TcpTest | Bases reais para testes novos isolados. Presença não prova aprovação atual. |
| E18 | `tools/server_quality/run_quality.py:56`, main; `tools/server_quality/pom.xml:45`, Surefire | Wrapper aceita --tests/--offline/--output e copia árvores públicas; home/logs separados. Revisar exportadores antes de executar futuramente. |

## Escopo e critérios de pronto futuros

B1: observação autoritativa, identidades, terminais, captura coerente, negociação e wire opt-in, retenção/ACK e harness TCP de teste. B2: consumidor de produção, montagem/aplicação na GUI, frescor e separar hidden de intangibilidade. B3: quatro projeções/arte/timing. C: homologação conjunta, dois PCs/Radmin e launcher. B1 não altera LocalClient, GUI, EchoRenderer, minimapa, assets ou as outras 39 skills.

Os detalhes normativos candidatos estão no [contrato](ALPHA-002-B1-CONTRATO-DETALHADO-PROPOSTO.md), [limites](ALPHA-002-B1-COMPATIBILIDADE-E-LIMITES.md) e [testes](ALPHA-002-B1-PLANO-TESTES.md). Nenhuma etapa abaixo está iniciada.

## Implementação incremental proposta

| Etapa | Arquivos/métodos candidatos e diff esperado, sem patch | Dependência e testes | Gate de saída / risco / reversão |
| --- | --- | --- | --- |
| B1.0 Contrato fechado | Somente decisões: app, tipos/schema, frames, ACK, reservas, degradação, fallback e tolerâncias. Revalidar E1–E18. | Aprovação explícita de todas as decisões P0 do relatório. | Não escrever código enquanto houver decisão P0 aberta. Reversão documental individual. |
| B1.1 Engine e estado | RpgSkillEngine.LightningField/advance/cancel/remove/clear: chave efêmera, observação de ativa e resultado único; RpgWorld: consulta temporal mínima se necessária. DTOs novos candidatos em rpg, nomes não reservados. | B1.0; T01–03, T10–13, T25. | NORMAL só após laço; terminal antes da remoção, inclusive trabalhos temporariamente fora de pending; nenhuma mudança em cálculo/ordem. Reverter apenas hunks de observação e testes novos, preservando A. |
| B1.2 Owner e corte | RpgSessionWorld: registro de gerações/épocas, journal curto entregue imediatamente à retenção dos observadores, roster/ativos e captura pós-step; SessionSimulation: default opt-in sem suporte; pontos RevisionCoordinator para notificar substituição/restauração, se indispensáveis. | B1.1; T04, T07–09, T12–17, T23–25. | Mesmo corte físico/visual, freeze sem avanço falso, hash retornado com nova época. Sem persistência/alterar transação de publicação. Reverter captura/novos defaults/hooks, não estado A. |
| B1.3 Negociação e codec | Protocol: novos tipos/helpers apenas aprovados; classe candidata de codec dedicada, sem editar formato antigo SkillProtocol. Backend só declara suporte integral com chave opt-in de teste injetada pelo harness, sem flag/config de produção agora. | B1.2; T20–23, T29; golden bytes capturados antes do primeiro patch futuro. | Frames limitados, validação antes de alocação, legado idêntico, layout/remontagem aprovado. Reverter novos tipos e gate; não substituir binário com peer ativo. |
| B1.4 Transporte/ACK | LocalSimulationServer.Peer/owner/writer: um lote imutável substituível, reserva antes de exposição, ledger de publicados, caixa separada de ACK e sinais de write; retenção por observador. Harness novo só em src/test. | B1.3; T04–09, T15, T17–22, T29–30. | Testar todas as interleavings de claim/substituição/terminal/ACK; owner sem socket, disco ou espera. Falha P0 interrompe expansão. Reverter hunks novos após encerrar ensaio, preservar filas legadas. |
| B1.5 Homologação local limitada | Testes novos candidatos de engine/corte/codec/transporte e relatório de evidências em destino futuramente autorizado. Nenhum consumidor de produção. | B1.4; seleção da matriz e limites de capacidade aprovados; Java 17/cache offline. | Unitários + TCP loopback até dois peers; zero regressões P0, métricas aprovadas. Registrar GUI/físico pendentes. Reversão restrita após parada dos peers; não iniciar B2. |

Gates de entrada são decisões humanas; passar um teste não autoriza próxima frente. Não criar scripts/helpers executáveis nesta rodada. Se um mínimo ajuste no LocalClient for considerado necessário, parar e solicitar ampliação delimitada; o harness de teste é a alternativa proposta.

## Invariantes, riscos e rollback

Preservar corpo sólido e fixo, ocupação/colisão/seleção, `[T,T+32)`, controle/LOS/tangência, quatro impactos terminais, ledger, XP, energia e cooldowns. Não chamar skillReappear para esta técnica. Não retirar peer por pressão visual. Não alterar autenticação/saves, revisão transacional, offline/Coop, launcher ou publicação. Reconexão efêmera e cooldown em revisão continuam limitações conhecidas.

Riscos P0: classificar cancel como sucesso ou vice-versa; esquecer remove/clear ou a lista temporária work; anunciar sem reserva; ACK liberar resultado não enviado; misturar cortes; bases temporais distintas; estourar frame; novo app herdar parcialmente os gates 7. Nenhum é declarado resolvido por esta documentação.

Reversão desta rodada: revisar mudanças posteriores e retirar individualmente somente os seis MDs B1, se desejado. Preservar os sete MDs preexistentes. Futura reversão: desabilitar entrada opt-in, encerrar ensaio, revisar diff contra baseline futuro e retirar somente hunks B1; nenhuma troca em socket ativo, reset/clean global, migração ou rollback de dados. Próximo passo sugerido: decidir B1.0 a partir do [relatório para aprovação](ALPHA-002-B1-RELATORIO-PARA-APROVACAO.md).
