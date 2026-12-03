# Mapa técnico de consulta

Baseline em [estado](CURRENT-STATE.md). Consultar somente o domínio atingido; contratos aprovados e código atual detalham o comportamento.

| Área | Arquivos e referências reais |
|---|---|
| Build | `server/pom.xml`: `com.projetok:projeto-k`, Java 17, JUnit Jupiter 5.11.4 |
| Simulação/regras | `server/src/main/java/com/projetok/rpg/`: `RpgWorld`, `RpgSkillEngine`, `RpgSkillCatalog`, `SharedRpgEncounter` |
| Sessão/owner/transporte | `server/src/main/java/com/projetok/multiplayer/`: `RpgSessionWorld`, `SessionSimulation`, `LocalSimulationServer` |
| Wire legado | Mesmo pacote: `Protocol`, `GameplayProtocol`, `SkillProtocol`; golden bytes/testes de compatibilidade no pacote multiplayer de testes |
| Apresentação experimental | Mesmo pacote: `PresentationProtocol`, `PresentationOwner`, `PresentationChannel`, `PresentationSnapshot`, `PresentationCutCodec`; contratos em `docs/alpha/ALPHA-002-B1-*` |
| Cliente multiplayer | `com/projetok/multiplayer/RpgNetworkClientLauncher.java`; launcher Alpha local: `iniciar-cliente-alpha.cmd` chama `tools/launch-local.ps1 -Mode PrivateClient` |
| Coop/offline | `com/projetok/multiplayer/NetworkClientLauncher.java`, `com/projetok/prototype/rpg/RpgLauncher.java` |
| HUD multiplayer | `com/projetok/multiplayer/NetworkGameHud.java`, `NetworkCombatHud.java`, `NetworkHotbar.java`; localizar componentes ligados antes de alterar |
| World Studio | `com/projetok/studio/WorldStudio.java`, `StudioPlaytest.java`; entrada local `world-studio.cmd` |
| Publicação/launcher | `tools/updater/`, `docs/ATUALIZADOR.md`, relatórios TASK-180 e TASK-181 quando pertinentes; editar/preview/publicar/distribuir são fluxos separados |
| Qualidade servidor | `tools/server_quality/README.md`, `run_quality.py`, `pom.xml`, `toolchain.json`; testes `server/src/test/java/` e complementos isolados em `tools/server_quality/src/test/` |
| Logs | `logs/README.md`, `tools/monitorar_erros.py`; logs de diagnóstico e atendimento separado do runtime |

Os caminhos de classes na tabela são relativos a `server/src/main/java/`, exceto quando indicada a raiz completa. Persistência e laboratórios têm contratos próprios em `docs/ORG-03-*` e ADRs; localizar o recorte antes de qualquer trabalho de banco. Não há afirmação de que PostgreSQL/serviço externo esteja em execução.

Entradas de processo verificadas: `LocalSimulationServer.main`, `RpgNetworkClientLauncher.main`, `NetworkClientLauncher.main`, `RpgLauncher.main`, `WorldStudio.main`. Não foram iniciadas nesta otimização.
