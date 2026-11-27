# ALPHA-002-B-GATE — Relatório de decisão

Data de trabalho: **20/11/2026, America/Sao_Paulo**. Auditoria estática e projeto documental. **Sem implementação, build, testes de runtime ou produção de imagens.**

## Resumo executivo

A frente A está presente no checkout: corpo físico fixo, imunidade/controle finitos e quatro aplicações de dano no terminal. O wire não expõe a identidade/ciclo de vida recuperável da execução. Cancelamento pode ocorrer com ator vivo, sem terminal; o buffer global de 16 eventos pode perder tanto início quanto fim. Um cliente não consegue distinguir essas histórias pelo silêncio.

Recomenda-se **C**, com estado completo negociado, geração de participante, identidade de execução e resultados terminais recuperáveis. Forma mínima recomendada: transições descritas em snapshots, com recibos terminais limitados e confirmados; não é obrigatório um novo canal de eventos. As aplicações 6/7 ficam intactas. A negociação atual seleciona uma aplicação inteira; não há capabilities genéricas. Propor nova aplicação é tecnicamente coerente com esse mecanismo, mas **identificador, schema e ativação dependem de aprovação**.

Entregáveis: [contrato proposto](ALPHA-002-B-GATE-CONTRATO-PROPOSTO.md), [compatibilidade](ALPHA-002-B-GATE-COMPATIBILIDADE.md), [testes planejados](ALPHA-002-B-GATE-TESTES-PLANEJADOS.md) e este relatório. Não se iniciou ALPHA-002-B nem outra TASK.

## Baseline e integridade

| Item | Estado observado antes da escrita |
| --- | --- |
| Diretório | `C:/Users/lucas/Documents/GitHub/Projeto-K` |
| Branch | `beco`, sem troca de branch |
| HEAD | `11f4cbe5cc4586e0ea2744f97951c671941f2491` |
| Último commit | `11f4cbe Integra VFX REA, consolida alteracoes locais e atualiza teste portatil` |
| `git diff --stat` | Vazio; nenhum diff rastreado no início. |
| `git status --short` | Três documentos não rastreados preexistentes, listados abaixo. |

```text
?? docs/alpha/ALPHA-002-B-INTEGRACAO.md
?? docs/alpha/ALPHA-002-B-VISUAL-RELATORIO.md
?? docs/alpha/ALPHA-002-B-VISUAL-TESTES.md
```

Hashes SHA-256 dos três arquivos preexistentes, para conferência de preservação:

| Arquivo em docs/alpha | SHA-256 |
| --- | --- |
| ALPHA-002-B-INTEGRACAO.md | EB6621343091B13C4FAC7BE02080824EE37FE2CC258CF4ED629ECF84F0F4FA17 |
| ALPHA-002-B-VISUAL-RELATORIO.md | 2D7A149CC286BB7A263CF53388732E82EF63185CA0F03F4B487B6F38368D92FC |
| ALPHA-002-B-VISUAL-TESTES.md | 3C494CA743508A9B5058DEF681B8CC13145B43517384206C2F17ABEC6B6976E1 |

Monitor consultado conforme `logs/README.md`: `logs/monitor/status.json` contém `pendentes: []`, `falhas: []`, fase aguardando e referência antiga de novembro; não prova processo ativo nem ausência de erro atual. Foram inventariados seis TXT existentes em `logs/erros/`; nenhum atendimento paralelo foi iniciado. Logs e sua infraestrutura permanecem fora do escopo desta GATE.

## Governança e documentos consultados

- `AGENTS.md`: autorização localizada, preservação de protocolo/arte/saves, autorização explícita para mudanças amplas; o pedido atual autoriza estes quatro MDs e proíbe código/testes/builds.
- Plano Diretor real: `.task-checkpoints/CORUJAO-IX/TASK-223/user-directive.txt`, seções 2, 7, 9 e 13–15. Preservar autoridade, identidade das skills, infraestrutura e compatibilidade. Sua primeira ação histórica TASK-223 não substitui o pedido atual.
- `docs/ALPHA-001-ADENDO-PLANO-V1.md`: gates físicos, efemeridade e separação de proposta/evidência; não autoriza liberação.
- `docs/alpha/ALPHA-002-A-CONTRATO-VISUAL.md`, `ALPHA-002-A-SERVER-RELATORIO.md`, `ALPHA-002-A-SERVER-PENDENCIAS.md`, `ALPHA-002-A-SERVER-TESTES.md`: contrato A e evidência histórica local; não equivalem a teste executado nesta GATE.
- Três documentos preexistentes da frente B listados no baseline: motivação do gate e ausência de implementação visual.
- `docs/TASK-225.md`, `TASK-225-R1.md`, `TASK-225-R2.md`, `TASK-225-R3.md`, relatórios finais R1/R2/R3, `TASK-225-R3-ADR-CONTINUIDADE.md` e `docs/A04-CONTRATO-ENCERRAMENTO-PROPOSTA-2026-11-18.md`: histórico de materialização/retirada/recuperação. Não transportar prazo 92, retirada de peer, prova de posse ou persistência para o contrato atual de thunder_5.
- `CONTINUIDADE-SPIRIT-GATE.md`: histórico de cliente/HUD e negociação anterior. Código atual prevalece.
- Skill aplicada: `.agents/skills/spiritgate-server-engineer/SKILL.md`. A exigência geral de testes fica restrita pela proibição explícita de executá-los nesta GATE.

## Evidências do checkout

Referências abaixo usam linhas do baseline; caminhos Java relativos a `server/src/main/java/com/projetok/`. São **observações estáticas**, salvo indicação expressa de histórico. Intervalos descrevem trechos para leitura, não resultados executados.

| Ref. | Caminho:linha / método | Conclusão e limite |
| --- | --- | --- |
| E01 | `rpg/RpgSkillCatalog.java:148–149` | thunder_5: quatro hits, intervalo de catálogo 8, duração 32, raio 110, energia 40, recarga 270 e base 14; sem STUN residual nessa definição. |
| E02 | `rpg/RpgWorld.java:105–128`, `skillFixedExecution/skillOwnsLightning/skillEndLightning` | Token local, região/domínio/prazo, janela exclusiva no fim e limpeza por referência. Token não é identidade wire. |
| E03 | `rpg/RpgSkillEngine.java:675–692`, `LightningField` | Corpo não é movido; início usa destino ±1 como marcador; avanço terminal aplica laço de hits, limpa e emite terminal centro→centro. `cancel()` isolado só limpa token, sem emit. |
| E04 | `rpg/RpgSkillEngine.java:294–307,330–343` | tick remove por mundo/HP/região/domínio incompatíveis; remove cancela pendências e apaga eventos do player; clear cancela e limpa todo histórico. |
| E05 | `rpg/RpgSkillEngine.java:86,326–327,784–786` | Buffer global MAX_EVENTS=16, sequência monotônica, descarta primeiro evento após exceder limite. Não é fila de entrega confirmada por peer. |
| E06 | `multiplayer/SkillProtocol.java:22–47,57–78` | Event sem geração do lançador/execução/cancelamento; State com hash/tick/eventos e recursos privados. Máximo 16; ordem de sequência e event.tick≤state.tick; codec explícito. |
| E07 | `multiplayer/RpgSessionWorld.java:216–223` | Copia eventos do engine filtrando sessões ainda existentes e região do destinatário; snapshot não exporta ativos/terminais de thunder_5. Filtragem ocorre depois do buffer global. |
| E08 | `multiplayer/Protocol.java:7–17,58–66,97–103,125–127` | Envelope V1, apps 6/7, máximo frame 4096 e oito atores; Hello escolhe aplicação; Actor sem geração de lançador. Parser recusa tipos/bytes extras. |
| E09 | `multiplayer/LocalSimulationServer.java:88–110` | Negociação enumerada, criação/admissão no owner, booleano skills exclusivo de 7; frame skills enviado após Gameplay. Sem capabilities genéricas no fluxo. |
| E10 | `multiplayer/LocalSimulationServer.java:10,13–18,34–40,77–81,103` | Capacidade dois, fila comandos 64, controls 4, outgoing 1; snapshots 10/15/30 Hz; owner nominal 30 Hz sem socket I/O. Gameplay enfileirado e skills volatile separados: não há lote atômico identificado. |
| E11 | `multiplayer/LocalClient.java:26–28,90–97,122–142,154` | Solicita app 6/7 explicitamente; skills aceita hash e tick não regressivo (inclui igualdade), sem geração/roster/corte. Reconecta com nova sessão; fecha limpando skills. |
| E12 | `multiplayer/NetworkSkillPresentation.java:63–69,91–101,135–150`, método `expire()` | lightningFields por player; hidden depende do mapa; terminal remove por player; início tem fusível 5000 ms. Região/hash/null e atores ausentes/mortos limpam. O mapa lightningFields não tem a mesma guarda de tick usada no filtro active de actors(). |
| E13 | `multiplayer/RpgNetworkClientLauncher.java:56,73–78,194–205` | Instancia apresentação só no canal de skills, callback hidden suprime desenho normal e nome; atualização da apresentação e amostragem de atores são chamadas separadas; preferências existentes controlam movimento reduzido. |
| E14 | `multiplayer/RemoteTimeline.java`, métodos `offer/sample` | Histórico limitado a 20, sem extrapolar além do último tick; predicado chamado intangible desativa correção entre corpos. Launcher passa hidden: precisa separar ocultação de thunder_5 da intangibilidade visual. |
| E15 | `multiplayer/RpgSessionWorld.java:188,196–210,239,299,325,357–371` | Revisão chama skills.clear; gates exatos de app 7; CHOOSE_DOMAIN/leave/viagem/respawn podem remover engine. Ações normais são bloqueadas durante skill fixa; não alegar que um jogador pode trocar domínio livremente durante essa janela. Ordem mundo→encontro→engine. |
| E16 | `rpg/SharedRpgEncounter.java:107`; `rpg/RpgWorld.java:238` | IA consulta contribuição de área; dano recebido consulta janela finita. Não depende do renderer. |
| E17 | `rpg/RpgSkillEngine.java:287–290,676–687`; `multiplayer/RpgSessionWorld.java:207,359–366` | Evento usa clock do engine/coordenador; execução usa skillTick do mundo. Novo contrato precisa explicitar relação temporal, especialmente admissão tardia. |
| E18 | `multiplayer/RevisionCoordinator.java:75,84–90,103–113` | Instalação/restauração de revisão e freeze; hash de conteúdo não substitui época monotônica do contexto, inclusive volta a revisão anterior. |
| E19 | `prototype/rpg/RadminSessionPanel.java:231`; `multiplayer/LocalClient.java:141–142` | Bootstrap Radmin usa skillGame; reconnect conserva escolha/configuração e cria outra conexão. Não há continuidade persistente implícita. |
| E20 | `server/pom.xml` (caminho relativo à raiz) | Módulo Java 17, JUnit em escopo test e Surefire; não declara Kryonet. Fontes cliente/servidor inspecionados compartilham esse módulo. |
| E21 | `server/src/test/java/com/projetok/rpg/Alpha002LightningTest.java`, métodos lifecycle/oldCancellation/overlapping; testes `Alpha002LightningTcpTest` e `Alpha002LightningSessionTest` | Testes da frente A existem. Leitura confirma intenções de cobertura, não aprovação atual. Documento A registra 242 casos históricos, sem nova execução aqui. |

## Demonstração das ambiguidades

**Cancelamento silencioso:** E03 mostra que cancel não emite terminal. E04 mostra remove/clear apagando pendências/eventos; incompatibilidade de domínio pode ser detectada com HP positivo e mesma região. Ainda que a entrada normal do jogador esteja bloqueada pela janela (E15), o lifecycle do servidor pode invalidar execução. Depois disso o snapshot físico mostra ator vivo na origem e State não publica ativo (E06/E07). Não existe campo que permita ao cliente confirmar essa interrupção antes do prazo.

**Transbordo:** um início emitido em T entra no buffer global. Dezesseis eventos posteriores bastam para removê-lo (E05), mesmo de outra região antes da filtragem E07. O desaparecimento pode acontecer com execução ainda ativa. Portanto ausência no histórico é compatível tanto com cancelamento quanto com execução válida. Evento terminal novo isolado também pode sair antes da leitura; TCP não recupera o que nunca foi enfileirado para envio.

**Geração:** Actor.id, hash e Event.sequence não expressam geração do lançador (E06/E08). IDs atuais crescem dentro do processo (E10), reduzindo reutilização nessa instância; isso não oferece identidade entre restart, troca de mundo ou futuros reaproveitamentos. Geração de combate/Request refere-se ao alvo, não pode ser reaproveitada silenciosamente.

**Coerência de publicação:** outgoing pode substituir snapshots e o frame skills vem de outro campo lido pelo writer (E10). Não se afirma que já houve bug observado em runtime nesta GATE; a análise identifica que o contrato atual não assegura pareamento para prova de completude. A nova proposta deve garantir isso deliberadamente.

## Comparação das alternativas

| Alternativa | Vantagem | Falha/custo | Decisão |
| --- | --- | --- | --- |
| A: wire atual + `(hash,região,player,sequence inicial)` + deadline | Menor alteração de cliente; limita o fusível de 5 s e deduplica início visto. | Não confirma cancelamento antecipado com ator vivo; geração ausente; início perdido não recuperável. Parede não substitui tick autoritativo. | Não atende gate integral. Só com relaxamento explícito do aceite. |
| B: novos eventos início/terminal/cancelamento | Causa explícita quando recebida; boa correlação se incluir chave. | Perder terminal/cancelamento descartado reproduz problema. Só melhorar capacidade do buffer não prova entrega. | Insuficiente isoladamente. |
| C: identidade + ciclo de vida + estado completo e resultado recuperável | Reconstrói início perdido, resolve cancelamento/terminal e protege geração/contexto. | Exige negociação, coerência de corte, limites, retenção/confirmação e revisão de gates app 7. | Recomendada, sem implementar. |
| D1: snapshot somente de ativos, sem resultado retido | Menos bytes e recupera visibilidade atual. | Ausência prova inatividade coberta, mas não distingue NORMAL/CANCELADA; último resultado sobrescrito perde causa velha. | Menor, mas não equivalente ao aceite estrito. |
| D2: entrega confiável de todos os eventos com replay/ACK | Pode preservar causa e identidade. | Precisa baseline para observador tardio, retenção limitada e política de overflow; chega às mesmas necessidades de C. | Não demonstrada menor. |

Forma escolhida de C dispensa novos eventos pontuais; usa snapshots com transições/recibos. Confirmação é de apresentação, não protocolo de recuperação de personagem. Limitar retenção e degradar novas animações protege owner sem alterar combate. Não se promete reconstituir toda execução que um observador nunca recebeu nem histórico entre contextos abandonados.

## Riscos, limites e decisões propostas

- Nova aplicação/codec depende de aprovação arquitetural. Não modificar aplicação 7 em lugar nem supor capabilities inexistentes.
- Valores 250 ms de frescor, 16 recibos + reserva dois e orçamento de apresentação ≤2304 bytes são **candidatos**, não medições/políticas aprovadas. Precisam teste de pior caso e aceite sob rede real.
- Ocultação termina ao receber confirmação; rede parada não permite saber instante exato do cancelamento. Frescor restaura corpo conservadoramente sem afirmar fim de imunidade.
- App 7 antiga conserva atraso visual possível; servidor novo não corrige renderer já distribuído sem mudar cliente. App 6 continua sem apresentação equivalente. Aceitar peers mistos é decisão explícita de UX.
- Separar limpeza normal de cancelamento evita classificar os quatro danos como cancelados. Relógios de mundo/coordenador e revisão retornando ao mesmo hash exigem tratamento próprio.
- ACK inválido ou consumidor lento não pode causar crescimento ilimitado, descarte de resultado devido ou bloqueio do tick. Degradação visual explícita precisa aceite.
- ORG-03, D33, persistência, recuperação de progresso, publicação e arte continuam fora do escopo. Nenhum documento propõe resolver essas frentes implicitamente.

## Plano mínimo posterior, condicionado à aprovação

1. Reservar discriminador/schema e fechar semântica de corte, relógio, recibos, confirmação, limites e fallback; revisar tamanho real antes de escrever codec definitivo.
2. Acrescentar consulta de ciclo de vida no engine/owner, geração e captura coerente; preservar terminal/dano e limpar contexto. Testes determinísticos sem exportadores.
3. Implementar negociação, codec opt-in e lote imutável; testar apps 6/7 com golden bytes e sockets reais. Incompatível permanece legado, sem falsa capacidade.
4. Implementar consumidor/reconciliação e só depois quatro projeções em NetworkSkillPresentation, com separação de hidden/intangible. Nenhuma arte é necessária para provar estado.
5. Executar matriz autorizada, GUI/desempenho e homologações físicas posteriores. Parar a cada gate antes de ampliar escopo; não publicar automaticamente.

Arquivos candidatos de produção e impactos estão na [matriz por classe](ALPHA-002-B-GATE-COMPATIBILIDADE.md). Não são autorização para editá-los. Não há novos testes/arquivos Java criados nesta GATE.

## Verificação documental e estado final

Executados somente leitura/busca de fontes, documentos, POM, Git e hashes, criação dos quatro novos MDs e conferências documentais. Zero Maven/JUnit/TCP/GUI, galerias, benchmark, build, instalação, commit, push ou release. Nenhuma imagem criada. Referências de linhas são auxiliares ao método e vinculadas ao HEAD acima.

Estado final conferido: HEAD e branch iguais; `git diff --stat` vazio, `git diff --exit-code` retornou 0 sem diferença rastreada; sete entradas não rastreadas, sendo três preexistentes preservadas por SHA-256 e estes quatro MDs novos. `git diff --check` sem apontamentos. Conferência própria dos quatro MDs: 419 linhas no total, zero links locais ausentes, zero espaços finais e zero caracteres de substituição Unicode. Essa conferência textual cobre arquivos não rastreados, que `git diff --check` sozinho não verifica; não é teste de runtime.

```text
?? docs/alpha/ALPHA-002-B-GATE-COMPATIBILIDADE.md
?? docs/alpha/ALPHA-002-B-GATE-CONTRATO-PROPOSTO.md
?? docs/alpha/ALPHA-002-B-GATE-RELATORIO-DECISAO.md
?? docs/alpha/ALPHA-002-B-GATE-TESTES-PLANEJADOS.md
?? docs/alpha/ALPHA-002-B-INTEGRACAO.md
?? docs/alpha/ALPHA-002-B-VISUAL-RELATORIO.md
?? docs/alpha/ALPHA-002-B-VISUAL-TESTES.md
```

Não se fez inventário criptográfico integral de arquivos ignorados: status/diff não demonstram integridade desses arquivos. A atuação desta GATE só escreve os quatro MDs autorizados. Homologação de runtime, estética, resoluções, dois PCs/Radmin e launcher nativo permanece pendente.

## Reversão segura

Nesta GATE basta retirar individualmente os quatro documentos novos, após revisar alterações posteriores. Preservar os três documentos B preexistentes, todos os documentos A e o restante do checkout. Não usar reset/clean/restauração global.

Na implementação futura, desabilitar nova entrada opt-in, encerrar ensaio e renegociar antes de trocar binários; reverter somente hunks aprovados e codecs novos sem peers ativos. Manter frente A e formatos 6/7, sem rollback de banco/save. Não prometer continuidade entre conexões efêmeras.

## DECISÃO SOLICITADA AO RESPONSÁVEL

1. **Recomendada: aprovar C como direção arquitetural**, mantendo esta entrega documental e autorizando separadamente uma fase delimitada de servidor/protocolo e testes. Confirmar nova aplicação negociada sem número reservado, resultado recuperável por recibos/ACK, degradação limitada e preservação integral de 6/7. Antes de código, fechar identificadores/schema, frescor, limites e política de downgrade. Frente visual/arte continua com autorização própria.
2. **Manter wire e aceitar requisito reduzido (A)**: autorizar apenas mitigação futura por deadline/contexto, reconhecendo que não certifica cancelamento antecipado, geração ou início perdido. Exige mudança explícita dos critérios de aceite; não é solução integral.
3. **Adiar implementação**: preservar gate fechado e revisar as decisões pendentes, sem editar runtime, gerar arte ou integrar persistência.

Decisões indispensáveis: alcance da próxima autorização; mecanismo de versionamento; manutenção ou relaxamento da distinção exata NORMAL/CANCELADA por execução anunciada; aceite da degradação de peers antigos e do canal cheio; frescor e orçamento de recursos. **Nenhuma opção foi executada por antecipação.**
