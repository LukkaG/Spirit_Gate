# ALPHA-INFRA-PACK-001: relatório consolidado do checkpoint

24/11/2026, America/Sao_Paulo. **Classificação A: NÃO APTO PARA ALPHA.** A execução começou pela C1.1; os gates humanos/ambientais impediram sua homologação e a ativação remota. As preparações independentes das etapas seguintes foram registradas. O pacote **não está integralmente executado**; este arquivo fecha o checkpoint atual, sem converter preparação em aceite.

## Resultado e estado das seis tarefas

| Tarefa | Estado neste checkpoint | Evidência/entrega | Gate pendente |
| --- | --- | --- | --- |
| C1.1 | **Smoke e TCP local aprovados em Windows e Ubuntu/WSL2** | [Relatório C1.1](ALPHA-002-C1-1-RELATORIO.md), 23 testes no Ubuntu e SIGTERM com listener fechado | Harness/matriz B1.5, soaks, 100 ciclos de teardown e dimensionamento |
| C2 | **PREPARADO EM DOCUMENTAÇÃO** | [Relatório C2](ALPHA-002-C2-RELATORIO.md), comparação oficial e proposta privada `/32`/porta/identidade | C1.1, instalação/operação Cloudflare autorizadas, políticas negativas testadas e endpoint gráfico 6/7 |
| C3 | **ROTEIRO PREPARADO; BLOQUEADO** | [Relatório C3](ALPHA-002-C3-RELATORIO.md), roteiro físico e métricas | Dois PCs, C1.1/C2, entrada gráfica e resultados reais |
| C4 | **PREPARAÇÃO PARCIAL; BLOQUEADO** | [Relatório C4](ALPHA-002-C4-RELATORIO.md), inventário, propostas de identidade/progresso/conteúdo/distribuição e feedback | ADRs aprovados, implementação correspondente, C3, instalação limpa/launcher e aprovação de abertura |
| SCALE-001 | **AUDITADO; ADR PROPOSTO; IMPLEMENTAÇÃO NÃO INICIADA** | [Relatório de escala](ALPHA-SCALE-001-RELATORIO.md), limites reais além da admissão | Aprovação arquitetural/versionamento; nenhum suporte de 3–5 jogadores homologado |
| VPS | **PREPARADO; ADIAR MIGRAÇÃO POR BLOQUEIO TÉCNICO** | [Relatório VPS](ALPHA-INFRA-VPS-RELATORIO.md), custos oficiais e proposta systemd/rollback | Evidência Linux/desempenho, necessidade operacional e contratação/implantação especificamente aprovadas |

## Checkout, execução e preservação

Branch `beco`, HEAD `11f4cbe5cc4586e0ea2744f97951c671941f2491`, mantidos. O checkout já continha nove arquivos rastreados modificados e as fontes B/C não rastreadas. O pedido e estado inicial foram preservados em `.task-checkpoints/ALPHA-INFRA-PACK-001-20261124/`. Não houve commit, push, merge, reset, clean ou publicação.

Sete arquivos novos em `docs/alpha/`: os seis relatórios vinculados acima e este consolidado. Nenhum arquivo Java, teste, protocolo, script de build/launcher, asset, save, banco, updates ou configuração Cloudflare foi alterado. `preservation.json` compara os 693 arquivos preexistentes inventariados em `server/src`, `tools/server_quality`, `docs/alpha` e `docs/agent`: nenhum modificado ou faltante. É prova desse recorte, não inventário universal do computador. Checkpoints são evidência local preservada; nada foi versionado por commit.

A instalação autorizada do Ubuntu/WSL2 teve uma interrupção inicial e foi confirmada após a reinicialização pelo responsável. O histórico e as evidências de instalação constam no relatório C1.1.

## Verificação nova e limites da prova

Comandos executados da raiz:

```powershell
python -B tools/server_quality/run_quality.py --mode test --offline --tests DedicatedServerProcessTest,Alpha002LightningTcpTest,RpgReconnectIsolationTest,PresentationChannelTest,PresentationTransportTest --output .task-checkpoints/ALPHA-INFRA-PACK-001-20261124/focused-01
python -B tools/server_quality/run_dedicated_smoke.py --output .task-checkpoints/ALPHA-INFRA-PACK-001-20261124/jar-smoke-01
git diff --check
```

JUnit: **20 testes, zero falhas, zero erros, zero ignorados**, exit 0. Smoke: **PASS_LOCAL_SMOKE**, exclusivamente Windows. Compilação Java 17, JAR, checksum, startup headless, término temporizado, recusa TCP após término e recusas de opções inseguras foram verificados. SHA-256 do JAR: `d1744a129a5890d51910a7ea1b1feba297c4bd5352f7c07c1fc2f189354153f3`. SIGTERM: **NÃO TESTADO** nesta plataforma.

O teste de processo verifica dois peers 6/7, bootstrap, movimento, quatro impactos e nova sessão. As rodadas Windows e Ubuntu são reexecuções com seleções parcialmente sobrepostas e devem ser lidas separadamente dos 459 históricos. A comparação no Ubuntu confirmou os 18 frames de referência 6/7 byte a byte. A cobertura é dirigida. RTT de internet, capacidade de VPS, cinco jogadores e homologação física continuam pendentes.

`git diff --check` retornou zero; há avisos históricos de conversão LF/CRLF. Foram conferidos os textos novos e suas referências contra código/documentação (copy-review e docs-sync). Não houve novo lint de produção; alertas PMD históricos não foram eliminados nem reclassificados como lint limpo. Estratégia de testes por `sg_test_strategist` e revisão independente somente leitura por `sg_reviewer`; resultados finais da revisão registrados abaixo.

## Desempenho, capacidade e compatibilidade

Capacidade exercitada: dois clientes TCP locais automatizados, preservando o limite existente. Nenhum jogador humano remoto homologado nesta sessão. Aplicações 6/7 permanecem nos contratos existentes; aplicação 8 é opt-in de teste e continua desligada no inicializador dedicado. Autoridade, duração/custo/cooldown das habilidades, corpo fixo e impactos terminais de Quatro Relâmpagos não foram alterados. Offline/Coop, saves e assets foram preservados por ausência de alterações e hashes do recorte; não houve nova homologação física desses modos.

A calibração cobre carga neutra e mede custo de tick e atraso do agendador. Em 25/11/2026, o runner passou a aceitar snapshots a 10, 15 e 30 Hz e calcular quantis agregados a partir do CSV de cada execução. O ACK de 34 ms continua diferente do perfil N contratual a 30 Hz. A campanha completa ainda requer outros perfis e instrumentos. Os resultados históricos Windows, próximos de 15 ms no executor vazio, excederam o gate de 3,33 ms.

No Ubuntu/WSL2, o controle vazio teve lag p99 de 0,209 ms. A rodada TCP neutra a 30 Hz registrou lag p99 entre 0,171 e 0,221 ms nas três variantes, abaixo de 3,33 ms. Essa rodada executou uma repetição por variante. O relatório C1.1 preserva os quantis e as lacunas da campanha integral.

A rodada N/R a 15 Hz também passou a calibração, com lag p99 máximo de 0,574 ms e 1.800 amostras por variante. Na aplicação 8, o cliente que pausou aplicação e ACK continuou recebendo cortes e observou a sinalização de saturação do ledger. O gate integral B1.5 permanece pendente.

A 30 Hz, N/P passou a calibração nas três variantes com atraso p99 máximo de 0,321 ms. Uma rodada curta P/P na aplicação 8 confirmou duas sessões ativas com ambos os clientes sem leitura e atraso p99 de 0,129 ms. Faltam medir a pressão física do transporte e executar os ensaios prolongados previstos para N/P e P/P.

A 15 Hz, N/L passou nas três variantes com atraso p99 máximo de 0,309 ms. A execução L/L na aplicação 8 registrou atraso p99 de 0,157 ms. O [relatório A–C](ALPHA-002-RELATORIO-CONSOLIDADO-A-C.md) reúne o histórico completo das entregas e dos gates até C4.

SCALE encontrou limites de dois participantes no mundo, encontro, aparências, Proof, codec, owner, consumidor e renderer. O orçamento de oito atores também inclui inimigos/NPCs. Uma mudança de constante não habilita cinco jogadores com compatibilidade. A aprovação do ADR de expansão é gate anterior à implementação; nenhum wire ou capacidade foi ampliado.

## Segurança, infraestrutura e custo

O servidor continua sem autenticação de contas e sem persistência de progresso demonstrada. Zero Trust não substitui identidade interna. Propostas de identidade/progresso/conteúdo em C4 precisam de decisão; nome e ID de sessão não são credenciais. O bind dos ensaios ficou em loopback; não houve abertura pública nem acesso à LAN residencial.

C2 recomenda preparação de rede privada com One Client, rota isolada `/32` e Allow restrito a identidade/TCP/54557, seguido de Block. Exige origem privada roteável e adaptação operacional autorizada: loopback remoto não é roteável apenas por instalar o conector. Gateway, firewall e negativas precisam ser exercitados antes de convites. Nada foi configurado em conta externa.

Custo incremental Cloudflare preparado: modalidade Free documentada, com servidor local ainda sujeito a energia/internet e sem capacidade/SLA comprovados. Migração VPS não recomendada neste momento. Proposta pública Linux IPv4 2/4 GB: USD 12/24 por mês, mais itens cobrados à parte, impostos e conversão; oferta/conta/região devem ser confirmadas antes da contratação. Não prometer três meses gratuitos. As fontes oficiais e condições regionais estão no relatório VPS; nenhuma despesa foi contratada.

## Revisão independente e riscos residuais

Revisão independente somente leitura concluída por `sg_reviewer` nos sete relatórios e evidências: sem achados P0/P1 confirmados. A revisão dos seis relatórios de etapa também não confirmou P2. No consolidado, o revisor pediu registrar esta conclusão e incluir o sétimo documento na lista de arquivos novos do inventário; ambos foram ajustados. A revisão não substitui execução Linux, teste de políticas ou ensaio humano. As decisões de arquitetura/identidade/expansão continuam propostas mesmo após revisão técnica.

Permanecem pendentes o aceite integral de desempenho, as métricas sustentadas de memória e GC, a entrada gráfica remota 6/7, a validação das políticas privadas, as decisões de identidade, progresso e conteúdo e a homologação do launcher em instalação limpa.

## Continuidade e reversão

Após a reinicialização pelo responsável e a autorização para instalar as dependências, foi disponibilizado o Temurin 17 nativo para o Ubuntu/WSL2. O smoke Linux passou e confirmou SIGTERM com saída 143 e listener fechado. A rodada TCP offline passou 23 testes sem falhas, erros ou casos ignorados, registrados em `focused-wsl-01/summary.json`. As verificações Windows acima pertencem à rodada anterior. A campanha integral ainda depende da ampliação do harness. Acesso remoto e distribuição continuam sujeitos aos gates específicos.

Reversão local: retirar apenas os sete relatórios novos após conferir dependências, preservando evidências e alterações anteriores. Não usar Git destrutivo. Não remover WSL/distribuições como rollback automático: pode apagar dados e exige decisão própria. Não existe túnel, serviço, build publicada ou recurso AWS deste pacote a desativar.
