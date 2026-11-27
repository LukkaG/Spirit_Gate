# ALPHA-002 do servidor à Alpha fechada

25/11/2026, America/Sao_Paulo. Branch `beco`, HEAD `11f4cbe5cc4586e0ea2744f97951c671941f2491`, com as mudanças locais registradas nos checkpoints. Este relatório cobre a fase A, toda a sequência B e o pacote C até C4. As propostas de escala e VPS aparecem como desdobramentos. As evidências das etapas anteriores foram conferidas nos relatórios e artefatos correspondentes. Os totais das suítes se sobrepõem e devem ser lidos por rodada.

**Estado atual: não apto para ensaio remoto privado nem para abrir a Alpha fechada.** A correção autoritativa, a apresentação experimental e o servidor dedicado têm evidência local. Ubuntu/WSL2, SIGTERM e TCP local passaram. A C1.1 ainda depende do aceite quantitativo B1.5. Cloudflare, ensaio com dois PCs, launcher remoto e abertura da Alpha permanecem condicionados aos gates respectivos.

## A. Quatro Relâmpagos no servidor autoritativo

Antes da correção, `thunder_5` podia ficar à espera de um ponto válido para reaparecer e prolongar a fase. A fase A manteve o corpo fixo e sólido na origem durante a janela de 32 ticks. O servidor controla a invulnerabilidade, bloqueia movimento e ações incompatíveis, mantém a paralisia de IA pela contribuição de cada área ativa e aplica os quatro impactos no terminal. O término elimina a dependência de `skillReappear()`. Saída ou cancelamento elimina o trabalho pertencente à execução, e um identificador antigo não afeta a execução seguinte.

O recorte envolveu `RpgWorld`, `RpgSkillEngine`, `SharedRpgEncounter`, `RpgSkillCatalog` e `RpgSessionWorld`. Preservou energia 40, recarga 270, raio 110 e dano base 14. O stun residual de 30 ticks saiu da definição da habilidade porque a área ativa passou a governar esse controle. A seleção preserva tangência e linha de visão. As contribuições das áreas sobrepostas são independentes dos timers de controle preexistentes.

**Evidência histórica:** 242 casos JUnit finais, zero falhas, erros ou ignorados. Inclui testes do engine, coordenador e TCP loopback com aplicações 6/7. Exercitou corpo presente, duração, quatro impactos, conexão mantida e desconexão durante a execução sem dano tardio. Uma seleção intermediária gerou 12 PNGs em cópia temporária, foi interrompida e substituída por uma rodada sem exportadores. O checkpoint preserva os logs do incidente. Reconexão voluntária continua sendo nova sessão. O cliente legado ainda tem limitações de ocultação descritas na entrega.

[Entrega A](ALPHA-002-A-SERVER-RELATORIO.md) · [Testes](ALPHA-002-A-SERVER-TESTES.md) · [Contrato visual](ALPHA-002-A-CONTRATO-VISUAL.md) · [Pendências e reversão](ALPHA-002-A-SERVER-PENDENCIAS.md)

## B. Da ambiguidade visual ao consumidor experimental

O diagnóstico visual mostrou que o cliente legado não consegue distinguir cancelamento de perda do evento só pelo snapshot. O relógio global também pode divergir do relógio da habilidade. B-GATE comparou alternativas e recomendou identidade de execução, estado completo e resultado recuperável por confirmação. O gate e a especificação inicial B1.0 produziram decisões, limites e cenários de teste. Os rascunhos avaliativos permanecem como histórico. As implementações posteriores estão registradas nas respectivas entregas.

[Diagnóstico visual](ALPHA-002-B-VISUAL-RELATORIO.md) · [Decisão B-GATE](ALPHA-002-B-GATE-RELATORIO-DECISAO.md) · [Adendo B1](ALPHA-002-B1-ADENDO-FECHAMENTO.md)

| Etapa | Entrega e evidência | Limite da evidência |
| --- | --- | --- |
| [B1.1](ALPHA-002-B1-1-EXECUCAO.md) | Lifecycle opt-in no engine, com identidade efêmera, `NORMAL` e `CANCELADA`. Falha do receptor desabilita observabilidade da instância e preserva a execução autoritativa. Rodada final com 217 testes sem falhas. | Falha do receptor não garante entrega do resultado ao cliente. |
| [B1.2](ALPHA-002-B1-2-EXECUCAO.md) | O owner reúne gameplay, habilidades e apresentação no mesmo corte. Vincula contexto à sessão e à geração, e coordena reservas e invalidação. Rodada final com 233 testes sem falhas. | A captura por si só não entrega os cortes pelo TCP. |
| [B1.3](ALPHA-002-B1-3-EXECUCAO.md) | Codec, partes e remontagem com limites, preservação do envelope e dos codecs 6/7. A etapa preparou a negociação da aplicação 8 e ainda recusava sua admissão. Rodada final com 388 testes sem falhas. | A admissão experimental e o transporte completo entraram na etapa seguinte. |
| [B1.4](ALPHA-002-B1-4-EXECUCAO.md) | Prova de capacidade, transporte opt-in, caixa de saída limitada, ledger e ACK exato. Valida ordem entre escrita, confirmação e troca de contexto. Rodada final com 408 testes sem falhas. | Comportamento e limites funcionais têm provas locais. Sustentação quantitativa em carga é B1.5. |
| [B1.5](ALPHA-002-B1-5-EXECUCAO.md) | Harness para calibração, referência B1.3 reconstruída por hashes, sondas de tick e agenda e diagnóstico Windows. A C1.1 retomou o desempenho no Ubuntu e ampliou cadências, perfis e amostras. | Campanha integral, perfis rigorosos, instrumentos adicionais, estabilidade e teardown ainda pendentes. |
| [B2](ALPHA-002-B2-B3-EXECUCAO.md) | `LocalClient` negocia 8 por opt-in. Reader remonta e a EDT aplica G/K/P antes de confirmar. O consumidor respeita geração, contexto, corte e frescor de 250 ms e restaura o corpo de forma conservadora. Rodada B2/B3 final com 454 testes sem falhas. | Cobertura local sem aceite gráfico em duas máquinas. |
| [B3](ALPHA-002-B2-B3-EXECUCAO.md) | Quatro projeções em fases de oito ticks, sem reexecutar fases perdidas. Movimento reduzido usa desenho estático. A ocultação preserva referência do ator, nome e minimapa e fica separada da intangibilidade. Reutiliza os recursos existentes. | Avaliação física de aparência, conforto e foco ainda pendente. Os 454 testes são a mesma rodada de B2/B3. |

G/K/P representam gameplay, habilidades e apresentação no mesmo corte. O fluxo 8 usa `Proof`, partes de corte e confirmação. As aplicações 6/7 continuam no contrato legado. O inicializador dedicado mantém 8 desativada. Os 18 frames dourados foram comparados byte a byte novamente no Ubuntu durante C1.1.

## C. Do servidor dedicado à preparação da Alpha fechada

| Etapa | Entrega ou preparação | Situação |
| --- | --- | --- |
| [C1](ALPHA-002-C1-RELATORIO.md) | JAR headless e `--baseline-content`, execução em loopback, bootstrap, sessões 6/7 e propagação de falhas do owner. A rodada Windows registrou 459 testes sem falhas e igualdade dos 18 frames legados. O baseline usa mundo sintético. | Dedicado demonstrado localmente. O ensaio remoto aguardava Linux e desempenho. |
| [C1.1](ALPHA-002-C1-1-RELATORIO.md) | Ubuntu 26.04.1 no WSL2 e Temurin 17 nativo. Smoke JAR passou. SIGTERM retornou 143 e o listener recusou reconexão. 23 testes Linux offline passaram, incluindo dois clientes, isolamento, reconexão, falha do owner e transporte experimental. O harness passou a parametrizar 10, 15 e 30 Hz de snapshots e agregar amostras brutas. | Verificação funcional Linux concluída no WSL2. Aceite quantitativo em aberto. |
| [C2](ALPHA-002-C2-RELATORIO.md) | Preparação Cloudflare Zero Trust. Recomendação de rede privada com One Client, rota `/32`, identidade individual, TCP 54557, regra de bloqueio, firewall, revogação e rollback. Registrou-se a lacuna do endpoint gráfico 6/7 fora do fluxo Radmin. | Preparação documental. Ativação, políticas efetivas e acesso aguardam os gates. |
| [C3](ALPHA-002-C3-RELATORIO.md) | Roteiro físico para dois PCs, bootstrap, habilidades e Quatro Relâmpagos, GUI, reconexão, medições e janelas de 15, aproximadamente 30 e 60 min. | Roteiro preparado. Ensaio físico remoto pendente. |
| [C4](ALPHA-002-C4-RELATORIO.md) | Inventário de conteúdo, propostas de identidade e persistência, jornada mínima, manifesto e distribuição, operação, rollback e modelo de feedback. | Preparação parcial. Faltam decisões, implementação correspondente, instalação limpa, launcher e aprovação de abertura. |

O dedicado admite dois clientes e usa identidades efêmeras. A reconexão verificada cria outra sessão. O túnel privado é controle de acesso de rede. Identidade de conta, continuidade de personagem e conteúdo de produção exigem decisões próprias. O baseline sintético não representa o mundo publicado do World Studio.

## Evidências de desempenho e lacunas

| Cenário | Resultado no Ubuntu/WSL2 | Cobertura |
| --- | --- | --- |
| Controle sem jogo nem TCP, owner a 30 Hz | Atraso p99 0,209 ms | Uma janela de 60 s. |
| N/N neutro a 30 Hz | Atraso p99 de 0,171 a 0,221 ms | Referência 7, candidato 7, candidato 8 opt-in. |
| N/N neutro a 10 Hz | Atraso p99 de 0,171 a 0,403 ms | Três variantes, amostras CSV e quantis agregados conferidos. |
| N/R a 15 Hz | Atraso p99 máximo 0,574 ms | O peer R leu sem aplicar ou confirmar. Na aplicação 8, observou 1.021 cortes com sinal de ledger saturado. |
| N/P a 30 Hz | Atraso p99 máximo 0,321 ms | Três variantes com duas sessões ativas. O peer P fez zero leituras após o bootstrap. |
| P/P a 30 Hz | Atraso p99 0,129 ms | Aplicação 8 isolada, duas sessões sem leitura. O ensaio não observou resultados dos casts. |
| N/L a 15 Hz | Atraso p99 máximo 0,309 ms | Três variantes. O peer L aplicou 140 cortes. Na aplicação 8, enviou 51 ACKs. |
| L/L a 15 Hz | Atraso p99 0,157 ms | Aplicação 8 isolada. Os clientes aplicaram 141 e 140 cortes e enviaram 51 ACKs cada. |

O limite de atraso é 3,33 ms. Cada variante acima cobre uma execução com 1.800 ciclos na janela medida. A anterior calibração Windows chegou a cerca de 15 ms também no controle vazio. A diferença entre os ambientes não identifica uma causa única. Nenhum resultado curto substitui as três repetições por célula, o ACK imediato previsto para N, as métricas de captura/codec/write/filas/RSS/GC, os soaks com 10 min medidos, os 100 ciclos de teardown e o dimensionamento 2 vCPU com 2 ou 4 GB.

## Desdobramentos e ordem de retomada

- **Escala:** o ADR mapeou limites de dois participantes em admissão, sessões, encontro, aparências, Proof, codec, owner, consumidor e renderer. Oito atores no wire incluem NPCs e inimigos. Cinco dependem de aprovação arquitetural, validação incremental e evidência real. [SCALE-001](ALPHA-SCALE-001-RELATORIO.md)
- **VPS:** os planos e a operação foram estudados. O parecer é adiar a migração até obter dados de carga e necessidade operacional. [Relatório VPS](ALPHA-INFRA-VPS-RELATORIO.md)
- **Ordem:** concluir instrumentos e aceite C1.1, validar a infraestrutura C2 após os gates, executar C3 em dois PCs e fechar decisões, distribuição e instalação limpa de C4. A aprovação explícita do responsável permanece requisito de abertura.

## Rastreabilidade e reversão

O [consolidado de infraestrutura](ALPHA-INFRA-PACK-001-RELATORIO-FINAL.md) lista escopo, custos, segurança, revisões e gates. Os relatórios de cada fase apontam seus comandos, arquivos e checkpoints. As medições C1.1 estão em `.task-checkpoints/ALPHA-INFRA-PACK-001-20261124/`, com `summary.json`, logs, XMLs JUnit ou CSVs conforme a rodada. A evidência local deve ser preservada. Para reverter uma frente, retirar apenas seus trechos e arquivos novos com base no checkpoint correspondente, após comparar mudanças posteriores. Esta consolidação pode ser retirada isoladamente.
