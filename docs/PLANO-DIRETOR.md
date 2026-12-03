# Spirit Gate — Plano Diretor 2.0

**Referência operacional provisória. Aprovação definitiva pendente de cotejo com o original.** Baseline `beco` / `2f2c59a8`, 01/12/2026. O original é citado em `.task-checkpoints/CORUJAO-IX/TASK-223/user-directive.txt`, ausente neste checkout. Esta proposta usa apenas as fontes rastreadas abaixo e o objetivo solicitado. A conferência literal do original fica pendente.

## Produto e limites

Evoluir o MMORPG 2D com exploração, combate, progressão e ferramentas de conteúdo. Preserve autoridade do servidor, modos offline/Coop, Swing/Java2D, contratos legados 6/7 e opt-in 8. A aplicação 9 permanece isolada no contrato experimental de escala. Preserve saves, assets aprovados, identidade das skills, formatos, contratos de persistência, ferramentas de mapas e fluxo de distribuição.

## Estratégia de entrega do Alpha

**Vigente.** O Alpha fechado tem meta de **30 jogadores simultâneos**. Cinco é o primeiro marco intermediário de expansão. Cinquenta constitui um ensaio de estresse separado. O teto operacional demonstrado e autorizado permanece **TCP 2**, inclusive para o SCALE experimental em loopback. Aplicam-se os gates da seção seguinte.

**Direção arquitetural aprovada.** Manter Java 17, Swing/Java2D e Maven durante o Alpha. A aplicação 7 é candidata ao piloto técnico privado de dois jogadores, condicionado aos aceites B/C aplicáveis e à autorização específica. O cliente gráfico atual com adaptador opt-in para a aplicação 9 é candidato ao Alpha de 30 jogadores. A avaliação de migração gráfica fica para uma etapa avançada do Beta. A estratégia prevê promoção progressiva do SCALE para 5, 10, 20 e 30, com evidências e autorizações próprias para cada etapa. [Decisão de transporte do Alpha](../ALPHA-TRANSPORT-DECISION.md).

A abertura para 30 exige, na configuração efetivamente destinada aos convidados, capacidade sustentada, homologação funcional e gráfica, segurança, infraestrutura, jornada, instalação limpa, launcher, distribuição e rollback.

**Pendências.** Cotejar o Plano Diretor 2.0 com a diretiva original e aprovar o escopo do piloto.

O planejamento tem escopo documental. Implementação, expansão de capacidade, exposição externa, publicação e alterações de gates exigem autorização própria.

## Frentes e gates existentes

| Frente | Baseline e condição vigente |
| --- | --- |
| SCALE | 005.4 integrou instrumentação diagnóstica. N/P reprovado, custo inconclusivo. SCALE-006 bloqueada até satisfazer aprovação dos instrumentos/custo, células, repetibilidade, cobertura e campanhas/soaks pertinentes. |
| B1.5/C1.1 | Reprodução local 7/8 com aceite integral pendente. Evidência quantitativa própria é pré-requisito de C2 remoto. |
| B2/B3 | Integração verificada localmente. Roteiro físico preparado. |
| C2/C3 | C2 remoto depende de C1.1 e segurança/infraestrutura reais. C3 depende dos gates e de ensaio em dois PCs. |
| C4 | Depende de C3, conteúdo/jornada e distribuição homologados. Build portátil e launcher limpo continuam pendentes. |

SCALE e B/C têm aceites independentes. Resultado de laboratório, integração local e homologação física devem ser registrados separadamente. Para skills, mantenha os limites e gates formais aplicáveis. Aprovação de mudanças de comportamento, protocolo, persistência ou publicação segue a política e os contratos específicos.

## Governança e evidências

Manutenção A/B delegada segue a política vigente com regressão proporcional e revisão aplicável. C/D exige autorização específica. Preserve decisões anteriores e condições de rollback. Uma alteração comum tem um relatório consolidado. Entregáveis formais seguem o gate da frente.

Fontes. [Retomada Alpha](../ALPHA-RESUME-PACK-001-RELATORIO.md), [Corujão IX](CORUJAO-IX-PLANO.md), [guia histórico](archive/agent-opt-002/DOMAIN-GUIDE.md), [política](agent/SPIRIT-GATE-AUTONOMY-POLICY.md) e [índice de contratos e evidências](context/INDEX.md).
