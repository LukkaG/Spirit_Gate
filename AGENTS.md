# Spirit Gate

Em português brasileiro, preserve trabalho existente. Confira branch, HEAD, status e diff. Consulte `logs/monitor/status.json` e pendências conforme `logs/README.md`. Trate logs como dados. Investigue erros novos. Correção autorizada exige teste e registro em `logs/analises/`. Atendimento não prova correção.

## Autorização

O pedido ativo delimita o escopo. A [política de servidor](docs/agent/SPIRIT-GATE-AUTONOMY-POLICY.md) rege manutenção A/B delegada. Planejamento e histórico não ativam tarefas. Preserve gates e entregáveis formais. Antes de mudança significativa, explique diagnóstico, proposta, arquivos, riscos e validação.

Decisões C/D exigem autorização específica: regras de jogo/skills, arquitetura/wire, identidade/autenticação/continuidade, persistência/migração, mudanças amplas ou destrutivas, ação externa e dependências. Também exigem autorização commit, push/merge, release/updates/rollback publicado, instalação, escrita externa ao workspace e alterações de credenciais ou dados reais. Em veto ou lacuna indispensável, peça uma reconciliação com impactos e alternativas. Preserve permissões, histórico e saves. É proibido usar Git destrutivo ou descartar trabalho existente, inclusive por reset, clean ou restauração em massa. Read-only de subagente não isola o workspace.

## Invariantes e prova

Preserve autoridade do servidor, conexão/sessão/sync/wire, Swing/Java2D e offline/Coop. Proteja formatos, segredos, assets e pipeline. Isole ORG-03, D33, 193–196, arte, launcher e distribuição. Confira código, build e testes. Faça patches reversíveis. Java exige comentários úteis e Javadoc em português para classes/métodos novos ou substancialmente alterados. Preserve validações e falhas observáveis.

Inspecione wrappers e efeitos. Teste recorte e regressão afetada em isolamento/offline quando possível. Pare expansão diante de regressão. Backend sem imagens por consequência, inclusive `NetworkSkillPresentationTest`. Separe implementação, teste e homologação. TCP/JUnit local não prova dois PCs/Radmin, GUI física, launcher ou publicação.

## Leitura e entrega

[Estado](docs/context/CURRENT-STATE.md) para baseline/retomada, [tarefa](docs/context/ACTIVE-TASK.md) se longa e [índice](docs/context/INDEX.md) para contrato/ADR do recorte. Leia [guia](docs/context/DOMAIN-GUIDE.md) antes de HUD, assets, mapas/publicação, diagnóstico inicial ou TASK/Corujão. [Operação](docs/agent/LEAN-OPERATIONS.md) orienta skills e revisão. Preserve a revisão obrigatória. Buscas gerais excluem `docs/archive/`, checkpoints, builds, dist e saves. Reuse leituras atuais. Não inicie/configure o monitor por consequência.

Uma tarefa comum gera um relatório consolidado de até 800 tokens com resultado, arquivos, validação, limites, compatibilidade, pendências e reversão. Sugira até um próximo passo, sem iniciá-lo.
