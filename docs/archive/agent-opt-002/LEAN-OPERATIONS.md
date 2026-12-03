# Operação seletiva do agente

Aplicável ao checkout Spirit Gate a partir da autorização AGENT-OPT-002 de 29/11/2026. Complementa AGENTS e a política de autonomia; não concede autorização de gameplay ou operação externa.

## Perfis operacionais

| Perfil | Uso | Contexto e ferramentas pertinentes |
|---|---|---|
| SERVER | Java, servidor, multiplayer, gameplay, banco e manutenção | autonomous-server; multiplayer-verification quando há prova de comportamento; skill de banco só em trabalho de banco. Context7 e documentação OpenAI sob demanda |
| ART | Sprites, animações, mapas e edição visual | DOMAIN-GUIDE e pipeline aprovado; Aseprite/PixelHand quando pertinentes; geração artística somente conforme pedido e autorização |
| CRITICAL | Concorrência, protocolo, segurança, persistência, escala e arquitetura | Acrescentar contrato aprovado, ADRs, invariantes e revisão independente; continua sujeito a decisões C/D |

Estes perfis roteiam trabalho. Não são profiles TOML nem seletores técnicos de catálogo. A extensão local 26.1120.50957 e sua configuração pública foram inspecionadas; não foi comprovado mecanismo no cliente VSCode que limite skills/plugins/MCP por estes perfis. Não foram escritas chaves especulativas. O catálogo global pode continuar anunciado; nenhum pacote, servidor ou skill global foi desativado.

No SERVER, não selecionar rotineiramente arte/Scenario, PixelHand, Aseprite, AutoSprite, Playwright, Pages, Sites, Pets, Visualize, Supabase, route-audit, webhook-review ou CodeRabbit. Usar quando a tarefa explicitamente precisar, migrando para o domínio pertinente. PostgreSQL não implica Supabase. CodeQL permanece desativado conforme `tools/server_quality/toolchain.json`; existência de binário/skill não autoriza análise. GitHub e Scenario globais permanecem intactos. Instalações, caches e dependências ocultas também.

## Modos e revisão

| Modo | Escopo e validação |
|---|---|
| ECONÔMICO | Microcorreção/documento/ajuste simples: principal executa, contexto mínimo e validação dirigida |
| PADRÃO | Funcionalidade localizada: skill pertinente, regressão da área e revisão conforme política |
| CRÍTICO | Contrato, concorrência, segurança ou persistência: evidências proporcionais, revisão independente e autorizações correspondentes |

Modo e perfil não substituem risco A/B/C/D. ECONÔMICO não dispensa revisão exigida pela política vigente, inclusive seu ciclo §6 quando houver subagente. Nenhuma dispensa de revisão A está autorizada; eventual proposta deve ser aprovada separadamente. Para B e para concorrência, lifecycle, sincronização, recursos de sessão, economia, combate ou classes conectadas, preservar os gatilhos de revisão.

O principal faz descoberta, implementação e testes. `sg_reviewer` é a revisão independente principal. Consultar `sg_test_strategist` apenas diante de dúvida concreta de estratégia/oráculo/isolamento. Não acionar workflows equivalentes simultaneamente sem perguntas e responsabilidades distintas.

WIO e seus três perfis globais permanecem instalados e disponíveis, mas saem da rotina SG. Acionar somente por solicitação explícita de WIO ou necessidade concreta explicitamente incluída no pedido ativo; ao acioná-lo, cumprir seu workflow. A skill antiga server-engineer foi consolidada em autonomous-server; referências históricas à antiga não exigem restaurá-la nem reler seu corpo arquivado.

Uma revisão recebe um pacote delimitado: objetivo/autorização e exclusões, classe de risco, arquivos e diff/base, contrato, invariantes, decisões humanas aplicáveis e comandos/resultados/limites. O revisor solicita contexto faltante em vez de presumir autorização. Usar `fork_turns="none"` quando o mecanismo disponível aceitar esse argumento e o pacote for autossuficiente. Isso é parâmetro da ferramenta de colaboração observada nesta sessão, não chave de configuração do VSCode. Nunca omitir veto para reduzir contexto.

## Consumo e validação

Reutilizar texto já fornecido; reler quando mudou, está ausente após compaction/retomada ou pertence a novo agente sem o conteúdo. Histórico é consulta dirigida por frente/contrato, não leitura integral de rotina. `rg` deve começar em arquivos/domínios pertinentes; em buscas abrangentes, excluir `.task-checkpoints/**`, `build/**`, `dist/**`, `saves/**`, `.git/**` e árvores de build equivalentes. Consultas explícitas a essas fontes continuam permitidas.

Inspecionar o wrapper do domínio antes de executar. Para servidor, `tools/server_quality/run_quality.py` e seu README descrevem isolamento e `--offline`; `tools/qualidade.py` é runner amplo com `clean test` e saídas em docs, não substituto automático. Não repetir campanhas completas só para medir tokens. Limitar retornos de ferramentas e processar logs grandes localmente. Um relatório proporcional por alteração; gates formais continuam exigindo suas evidências.

Métricas: atribuir `token_usage_record` à própria thread, deduplicar response_id e separar filhos; cache é parte da entrada, raciocínio é parte da saída. Excluir replay de ferramentas herdado antes de contar chamadas. Sem registros, declarar ausência. Manter modelo e esforço atuais na primeira comparação. Sessão nova é necessária para comprovar descoberta efetiva; mudança em disco não prova redução do catálogo já carregado.

`tools/monitorar_erros.py` não integra esta otimização. Triagem por assinatura, limite de tentativas e custo de novas conversas ficam como tarefa futura separada, sem alterar monitor/fila nesta etapa.
