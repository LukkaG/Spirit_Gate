# Ferramentas e skills — instalação de 23/11/2026

Instalação expressamente autorizada pelo responsável antes de retomar B1.3.
Fonte da seleção: README do pacote local em Downloads/spiritgate_codex_autonomia.

## Instalado e verificado

- WIO: skill e referências em `C:/Users/lucas/.codex/skills/wio`; três perfis
  de revisão em `.codex/agents` do usuário, com caminhos adaptados e permissões
  herdadas da sessão, sem promessa de sandbox independente.
- peer-review: skill e três scripts Python, com parsing/sintaxe e help verificados.
- Essentials: 17 skills de review/teste/triagem, sem instalar bundle, hooks,
  commit, PR, ship ou deploy. Inclui code-review, logic-review, security-review,
  performance-audit, stacktrace-triage, flaky-test-investigation, test,
  test-plan, write-tests, lint, dependency-audit, docs-sync, copy-review,
  webhook-review, route-audit, validate-migrations e e2e-failure-triage.
- CodeRabbit: coderabbit-code-review, coderabbit-config e coderabbit-setup.
  A primeira recebeu nome/acionamento explícitos para evitar colisão com
  code-review do Essentials; setup ajustado para esse nome.
- CodeRabbit CLI 0.9.6: binário e alias cr em
  `%LOCALAPPDATA%/Programs/coderabbit`. Assinatura Authenticode válida,
  signatário CodeRabbit Inc., emissor aprovado e EKU Code Signing verificados
  antes da cópia. Versão executada com sucesso. Instalador revisado, mas não
  executado; binário oficial extraído e instalado sem mudar ExecutionPolicy.
- Toxiproxy 2.13.0: servidor e CLI em
  `%LOCALAPPDATA%/SpiritGate/quality-tools/toxiproxy-2.13.0`.
  SHA-256 conferido contra digest da release e checksums oficiais;
  ambos responderam --version, sem iniciar listener ou serviço.

As duas pastas de executáveis foram acrescentadas ao PATH do usuário sem
remover entradas existentes. Novos terminais carregarão essa atualização.
As 22 skills estarão disponíveis na próxima atualização do catálogo/turno.

## Procedência fixada

| Pacote | Commit |
| --- | --- |
| workersio/skills | 0e3950fc7b284db4f6b317e48bcb99edd2c1e3bb |
| imweihuang/agent-skills | 87ed5863bcb869ac3c710b03696e32868c114601 |
| jshepelsky/codex-essential-plugin | 93a14b5257aa63dc06bce58236a7ddeb820fd48d |
| coderabbitai/skills | 13c46c8f30948feb4e4f48dbdc5c7b0ae5ff8408 |

Skills instaladas pelo helper oficial skill-installer com --ref fixado e sem
sobrescrever diretórios. Inventário/hash por arquivo e adaptações em
`.task-checkpoints/TOOLING-20261123/installed-manifest.json`; binários/perfis
em `installation-summary.json`. Fontes revisadas e instalador em `review/`.

## Limites

CodeRabbit auth status retornou not_authenticated. Login é ação do titular
da conta; não houve login automático, cobrança ou envio de código/diffs.
Não foram instalados CLIs de provedores extras para peer-review: o Codex CLI
existente permanece disponível, e cada provedor adicional requer sua conta.
openai/plugins é referência de empacotamento, não um pacote único a instalar.
Nenhuma dependência foi adicionada ao runtime, POM, launcher ou banco do jogo.

## Reversão

Preservar instalações posteriores. Retirar apenas os diretórios novos listados
nos manifestos, os três perfis WIO e as duas entradas adicionadas ao PATH.
Não remover outras skills, ambientes ou caches globais. Retomar B1.3 a partir
do checkpoint B1.2, que permanece com 233 testes aprovados.
