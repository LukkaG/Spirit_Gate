# ALPHA-002-C4: preparação da Alpha fechada

24/11/2026, America/Sao_Paulo. Pacote ALPHA-INFRA-PACK-001. **PREPARAÇÃO PARCIAL; ABERTURA BLOQUEADA.** Nenhuma build foi distribuída, nenhum manifest publicado e nenhuma política de identidade/persistência foi implementada.

## Inventário confirmado e diferença de conteúdo

| Fonte real | Disponível no código | Limite para Alpha |
| --- | --- | --- |
| `studio/WorldContent.java`, `baseline()` | Forest/village sintéticos, 960×640, spawn, slime na floresta, Anciã na vila, portal entre regiões e obstáculo central | É baseline de teste, sem equivalência automática com o mundo de desenvolvimento |
| `rpg/content.properties` e `rpg/RpgContent.java` | Catálogo com village/forest/ruins, itens, inimigos, NPCs e missões | Entrada no catálogo não comprova presença/alcançabilidade no mapa ativo; ruins não integra baseline de duas regiões |
| `rpg/RpgSkillCatalog.java` e engine | Catálogo de 40 técnicas; regras de energia, domínio e cooldown existentes | Não foi feita homologação física individual das 40 nesta entrega |
| `rpg/NpcService.java`, `rpg/QuestService.java` e recursos RPG | Caminhos de NPCs, interações e progressão já existentes | Mapas/quests/recompensas precisam de uma jornada no conteúdo congelado |
| `prototype/rpg/LauncherSession.java` | Servidor gerenciado com revisão e conteúdo expandido do Studio | Não equivale ao JAR baseline headless; não inicializar/publicar esse mundo por consequência |
| `multiplayer/RpgNetworkClientLauncher.java` e painéis existentes | HUD, inventário, minimapa e apresentação de cliente | Foco, hotkeys, escala e aparência dependem de C3 |
| `rpg/CharacterSaves.java`, `rpg/LocalSaveStore.java` | Catálogo e gravação local de saves | Não constituem persistência autoritativa de contas do dedicado; arquivos reais não foram lidos/alterados |

O baseline dedicado tem recompensas sintéticas. `--baseline-content --no-synthetic-rewards` é recusado; não anunciar uma opção de Alpha sem recompensas que o código não oferece. Nível sintético 20 é ferramenta de ensaio, sem aprovação como regra inicial de produto.

Proposta de conteúdo mínimo para aprovação: duas regiões existentes, um percurso verificável spawn → NPC → inimigo → retorno, uma interação/missão alcançável, uso legítimo de uma técnica e reinício de sessão explicitamente descartável. Primeiro congelar revisão/hash e comprovar jornada com dois convidados; depois aprovar conteúdo e parâmetros. Não mudar dano, energia, desbloqueio, XP, itens ou recompensas por meio deste documento.

## ADR proposto C4-ID: identidade e acesso

**Status: PROPOSTO, implementação depende de aprovação arquitetural.** O dedicado não demonstrou autenticação de contas. Hello/nome e ID de sessão não são credenciais; Zero Trust controla acesso de rede, sem ligar por si só uma conta autenticada ao personagem.

Opção A: ensaio técnico privado com participantes identificados pelo operador e sessões descartáveis. Exige aceite explícito dessa limitação; não satisfaz automaticamente a política de identidade de uma Alpha de contas. Opção B: identidade interna autenticada e vinculada à sessão/personagem por contrato próprio. Recomenda-se decidir B antes de prometer contas ou progresso recuperável. Nenhuma opção foi selecionada em nome do responsável.

Para B, o ADR de implementação deve definir: identificador estável separado do nome; mecanismo de credencial e canal confidencial; armazenamento seguro de verificadores ou integração de identidade; prova de autorização antes de join; associação ao socket e proteção contra replay/reuso; expiração e revogação; encerramento de sessões revogadas; rotação; limites por identidade/origem e teto global; validação de nomes/frames; mensagens de recusa sem revelar segredos. Credenciais novas não podem ser anexadas silenciosamente ao wire 6/7. Aprovar negociação/versionamento e pares compatíveis antes de implementar. Não escolher um algoritmo/serviço nem criar cadastro externo nesta frente.

## ADR proposto C4-PROGRESSO: persistência

**Status: PROPOSTO.** Recomenda-se inicialmente progresso descartável, coerente com a nova sessão observada no dedicado. Exige aprovação do responsável e aviso aos convidados: “Este ensaio usa progresso temporário. Sair, reconectar ou reiniciar o servidor pode iniciar um novo personagem; recuperação não é garantida.” Esse texto é proposta para a futura distribuição, não UI já implementada.

Alternativa: persistência controlada. Antes dela, aprovar identidade, esquema, autoridade de gravação, versionamento, consistência na desconexão, backup/restauração testados, retenção e migração. Save local offline não comprova segurança/continuidade multiplayer. ORG-03, D33 e persistência experimental permanecem fora do pacote. Não foi acessado banco ou save real.

## Distribuição e launcher: preparação, não pacote pronto

Ferramentas existentes identificadas: `tools/build-windows-portable.ps1`, `tools/build-rpg-portable.ps1`, `tools/build-skills-portable.ps1` e `tools/updater/Launcher-SpiritGate.ps1`. O pacote de skills é prévia de teste; sua existência não prova instalação do cliente remoto completo. Não foram executados empacotadores de cliente/updater nem feitas mudanças nesses fluxos.

Proposta para build de Alpha: diretório de staging novo, separado de updates/desenvolvimento; identificador de build derivado da rodada e inventário do checkout modificado; runtime compatível incluído quando permitido pelo pipeline; recursos estritamente necessários; endpoint externo validado; manifest com caminhos/tamanhos/SHA-256, revisão do mundo e aplicações suportadas. Hash do JAR dedicado isoladamente não verifica os assets do cliente nem autentica a origem da distribuição. Definir canal confiável de entrega antes de compartilhar.

A entrada gráfica 6/7 via Cloudflare continua pendente conforme C2; configuração de endpoint não deve obrigar recompilação. A adaptação é localmente autorizada pelo plano, mas não foi implementada neste checkpoint. Preservar a entrada Radmin existente e impedir opt-in involuntário de 8. Não instruir convidados a usar o main antigo como cliente 6/7.

Critério de distribuição: instalação limpa em PC sem VSCode/Maven/fontes, abertura do launcher, integridade, conexão ao endpoint aprovado, atualização de uma versão anterior e rollback. Registrar artefatos/hashes/resultados reais. Essa homologação humana não ocorreu; nenhuma build antiga foi rotulada como nova Alpha.

## Operação e incidentes

Logs locais existentes e métricas do harness são pontos de partida. Faltam solução operacional completa de logs estruturados/rotação e coleta estável de CPU/RSS/heap/GC/TPS/conexões/filas. Preparação de serviço Linux está no relatório VPS; não instalada. Cada incidente deve registrar versão/revisão, início/fim, impacto, causa conhecida ou hipótese, evidência restrita, mitigação e decisão de retomada. Não excluir automaticamente logs de incidentes para reduzir consumo de disco.

Procedimento proposto: parar convites diante de P0/P1 impeditivo; fechar acesso/conector; encerrar servidor específico e conferir porta; preservar logs; analisar antes de reiniciar; retomar somente com mesma versão verificada ou rollback ensaiado. Não reabrir automaticamente acesso após falha repetida. Monitoramento deve separar saúde do conector, do processo e do bootstrap de jogo.

Modelo de feedback a disponibilizar quando houver ensaio autorizado:

```text
Build e revisão do mundo:
Data/hora e fuso:
Cenário e passos para reproduzir:
Comportamento esperado:
Comportamento observado:
Frequência (ocorrências/tentativas):
Impacto no jogo:
Evidência opcional sem credenciais ou dados pessoais:
```

A matriz vigente `docs/ALPHA-001-RISCOS-GATES.md` usa P0/P1/P2 por impacto. Para triagem operacional deste pacote, propõe-se P0 para violação de autoridade/isolamento, corrupção/perda indevida ou indisponibilidade crítica; P1 para bloqueio da jornada/conexão/foco sem solução segura; P2 para defeito contornável sem comprometer autoridade; P3 para melhoria/cosmético de baixo impacto. A generalização, especialmente P3, é **proposta**, não uma política histórica encontrada ou aprovada. Classificar com evidência e preservar o veto a P0/P1 impeditivos.

## Verificação, revisão e gate

Executado nesta frente: inspeção estática dos caminhos acima. Nenhum teste físico, instalação limpa, distribuição, autenticação, persistência ou observabilidade nova foi implementado/testado. Os 20 testes de C1.1 são outra evidência do mesmo pacote, não devem ser contados novamente aqui. Revisão independente integra o fechamento geral.

**Gate C4: BLOQUEADO.** Requer C1.1 e C3 homologadas, segurança privada efetiva, decisões de identidade/progresso/conteúdo, launcher e rollback comprovados, ausência de P0/P1 impeditivos e aprovação explícita de abertura. Capacidade permanece dois; cinco depende de SCALE-001 e outro aceite.

Reversão desta frente: retirar apenas este documento novo após conferir dependências. Nada foi alterado no runtime, saves, assets, launcher ou updates. Rollback futuro de build deve encerrar peers, selecionar artefato anterior verificado e repetir smoke; ele não recupera progresso sem persistência aprovada e testada.

## Retomada de 25/11/2026: política submetida

Proposta para aprovação explícita: primeira sessão como **ensaio técnico privado, progresso descartável e convidados individualmente autorizados**, sem promessa de conta interna, persistência ou recuperação de personagem. A pergunta foi submetida ao responsável nesta retomada; até resposta expressa, política permanece **PENDENTE DE APROVAÇÃO**. Aprovar essa política não autoriza instalar/operar Cloudflare ou abrir acesso externo.

Entrada local6/7 por endpoint externo implementada e testada conforme C2. Instalação limpa continua pendente: após gates C1.1/C2, gerar staging versionado com cliente/servidor e recursos reais, manifest SHA-256, conferir em PC sem checkout/IDE/Maven, abrir launcher e executar a jornada spawn→NPC→inimigo→retorno no conteúdo congelado. Não produzir artefato distribuível com rótulo de homologado antes dos gates. Baseline sintético permanece conteúdo técnico proposto, sem alterações de gameplay/assets/saves. Nenhum convidado foi autorizado individualmente pelo agente.
