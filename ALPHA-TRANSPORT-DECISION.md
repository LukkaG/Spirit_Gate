# Alpha de 30 jogadores

**Direção arquitetural aprovada em 03/12/2026.** Manter Java 17, Swing/Java2D e Maven durante o Alpha. A aplicação 7 é candidata ao piloto privado de dois jogadores, sujeito aos aceites aplicáveis e à autorização específica. O cliente gráfico atual com adaptador opt-in para TCP aplicação 9 é candidato ao Alpha de 30 jogadores. TCP 2 segue como teto autorizado. Base `beco` / `2f2c59a8`, [Plano Diretor 2.0 provisório](docs/PLANO-DIRETOR.md) e [estado](docs/context/CURRENT-STATE.md).

A avaliação de migração gráfica fica para uma etapa avançada do Beta, com libGDX e outras alternativas em consideração e sem compromisso prévio de adoção. Nas futuras implementações autorizadas, favorecer o desacoplamento entre renderização, input, sessão, transporte e regras de negócio, evitando refatorações especulativas.

A aprovação tem escopo exclusivamente arquitetural e documental. Migração gráfica, instalação de dependências, implementação do adaptador, expansão TCP, exposição externa e alterações de gates exigem autorização específica.

| Alternativa | Capacidade e custo relativo |
|---|---|
| 6/7 | Gameplay em 6, contrato de skills em 7. Launcher privado existente. Menor esforço para piloto, escala sem evidência. |
| 8 | Preserva gameplay/skills e acrescenta apresentação experimental opt-in, schema 1. Integração local existente, endpoint privado sem seleção de 8. Esforço moderado, capacidade sem evidência. |
| 9 | SCALE TCP/schema 1/rev. 2, cortes, eventos e recibos por sessão. Transporte separado em loopback/C2. Maior esforço e risco de integração, com instrumentação e isolamento já disponíveis. Sem herança automática de 7/8. |

**Integração proposta.** Desacoplar `RpgNetworkClientLauncher` de `LocalClient` na fronteira de sessão. Reusar HUD, `GameInputRouter`, `RemoteTimeline`, `NetworkSkillPresentation` e `LightningProjectionRenderer` onde houver equivalência semântica. Adaptar comandos, revisão de conteúdo, atores, inventário/missões e ciclo de skills. `ScaleConsumer` exige aplicação atômica antes do recibo. Confirmar o estado no proprietário da sessão antes de publicar uma visão imutável à EDT. Validar paridade de eventos/terminais, geração, troca de região, resync, reconexão e teardown. Preservar autoridade do servidor, wire legado, offline/Coop e saves. [Retomada](ALPHA-RESUME-PACK-001-RELATORIO.md).

**Invariantes.** Preservar aplicação atômica antes dos recibos, isolamento da EDT, paridade funcional e gráfica das skills, compatibilidade legada e rollback versionado.

**Sequência condicionada aos gates e às autorizações específicas**

1. Fechar o aceite B1.5/C1.1 das aplicações 7/8 após reprodução local parcial da matriz. C2 remoto exige C1.1 e infraestrutura real com identidade, revogação e firewall. C3 exige dois PCs e aceite gráfico. Em paralelo, SCALE-006 segue bloqueada por N/P reprovado e custo inconclusivo. Fechar instrumentos, cobertura, repetibilidade, matriz e soaks. Aceites independentes. [005.2](docs/alpha/ALPHA-SCALE-005-2-HOMOLOGACAO-FINAL.md).
2. Após autorização, integrar 9 em loopback a **2** e validar paridade gráfica, input e ciclo de sessão. Homologar acesso privado e launcher com endpoint explícito, pacote íntegro e instalação limpa. Exercitar rollback com sessões encerradas e restauração do par cliente/servidor versionado. Retorno a 7 limitado a TCP 2.
3. Promover **5** (isolamento sob pressão), **10** (sincronização e recuperação), **20** (soak e recursos), **30** (capacidade sustentada e jornada na configuração dos convidados). Cada degrau exige autorização e gates de desempenho, estabilidade e regressão. Recuar ao último degrau homologado em falha. C4 exige C3, jornada e distribuição homologadas.
