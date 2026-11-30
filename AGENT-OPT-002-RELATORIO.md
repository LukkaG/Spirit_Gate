# AGENT-OPT-002: ambiente operacional enxuto

29/11/2026, America/Sao_Paulo. Implementação local de documentação e roteamento operacional. Validação do catálogo e comparação de consumo em sessão nova permanecem pendentes.

## Resultado

AGENTS passou de 6.027 para **1.197 tokens estimados**, redução de 4.830, aproximadamente **80,1% do texto permanente desse arquivo**. Estimativa: `ceil(caracteres Unicode/4)`, mesma regra da AGENT-OPT-001. Não é contagem do tokenizer nem economia medida de entrada faturada.

O principal continua responsável por investigar, implementar e testar; sg_reviewer é o revisor independente principal, com contexto delimitado. Não foi aprovada dispensa de revisão para risco A. WIO e seus três agentes saíram da rotina por roteamento local, mantendo instalação e uso explícito.

Nenhuma configuração global, modelo, esforço, permissão, sandbox, regra de aprovação, instalação, código de produção, monitor, asset, save ou distribuição foi alterada. Não houve serviço externo, commit, push, reset ou clean. O relatório AGENT-OPT-001, que já estava não rastreado, foi preservado.

## Arquivos alterados e referências criadas

| Arquivo | Antes | Depois |
|---|---|---|
| `AGENTS.md` | Governança, histórico e detalhes de domínio no permanente | Regras centrais e encaminhamento obrigatório por domínio; meta de tamanho atendida |
| `.agents/skills/spiritgate-autonomous-server/SKILL.md` | Execução de servidor | Incorpora colisão/sincronização/recuperação e encaminhamento de mapas/publicação da antiga engineer; política continua canônica |
| `.agents/skills/spiritgate-server-engineer/SKILL.md` | Skill redundante ativa | Arquivo retirado da descoberta local; original preservado no backup; responsabilidades incorporadas |
| `.codex/agents/sg-reviewer.toml` | Revisão geral SG | Pacote delimitado, contexto faltante solicitado e nenhuma delegação equivalente |
| `.codex/agents/sg-test-strategist.toml` | Estratégia genérica | Somente dúvida concreta de estratégia/oráculo/isolamento |
| `docs/agent/SPIRIT-GATE-AUTONOMY-POLICY.md` | Referências desatualizadas de B1.1 e releitura geral | Fontes originais reconciliadas, revisão obrigatória mantida e roteamento explícito |
| `docs/CORUJAO-IX-PLANO.md` | Adendo ainda dizia B1.1 somente documental | Atualização localizada do adendo; sequência e gates formais preservados |
| `docs/context/CURRENT-STATE.md` | Ausente | Baseline, aplicação 8 experimental, autorizações e pendências, com fontes |
| `docs/context/ARCHITECTURE.md` | Ausente | Mapa técnico e entradas reais; sem regras de governança duplicadas |
| `docs/context/ACTIVE-TASK.md` | Ausente | Retomada desta tarefa; não obrigatório para microcorreções |
| `docs/context/DOMAIN-GUIDE.md` | Conteúdo misturado em AGENTS | Seções de domínio transferidas literalmente; leitura apenas da parte aplicável |
| `docs/agent/LEAN-OPERATIONS.md` | Ausente | Perfis, modos, seleção de workflows, revisão e disciplina de consumo |

`.agents/skills/spiritgate-multiplayer-verification/SKILL.md` ficou byte a byte intacta. As duas skills principais SG permanecem válidas estruturalmente. A antiga engineer tinha referências históricas em relatórios; esses documentos foram preservados e LEAN-OPERATIONS registra a consolidação para retomadas.

Backup dos sete arquivos preexistentes efetivamente modificados/removidos: `.task-checkpoints/AGENT-OPT-002/before/`, mantendo caminhos relativos. `baseline.json` registra branch, HEAD, status inicial, hashes/bytes anteriores e hashes de itens preservados. A pasta é evidência local ignorada pelo Git; não presumir que estará disponível em outro computador sem cópia explícita.

## Configuração anterior e nova

Branch `beco`, HEAD `a10335e0`, mantidos. Status inicial: somente `?? AGENT-OPT-001-AUDITORIA.md`. O TOML global permaneceu intacto: modelo `gpt-6.1-sol`, esforço `medium`, sete MCPs declarados e as configurações pessoais existentes. Nenhum TOML de perfil foi criado.

A extensão instalada `openai.chatgpt-26.1120.50957-win32-x64` declara versão 26.1120.50957. Foram inspecionados localmente seu package.json e as chaves públicas de configuração: code lens, executável CLI, abertura, fila, enter, review delivery, idioma e WSL. Não foi comprovada seleção técnica de catálogo/MCP/skills por perfil nesse cliente. Isso não é afirmação universal de inexistência do recurso; é limite da evidência local disponível sem serviços externos.

| Perfil | Implementado | Limite |
|---|---|---|
| SERVER | Roteamento Java/TCP/manutenção/banco, sem ferramentas de arte/apps por rotina | Ferramentas globais podem continuar anunciadas |
| ART | Encaminhamento para guia de domínio e pipeline artístico pertinente | Nenhum MCP artístico foi desligado globalmente |
| CRITICAL | Contratos/ADRs, revisão independente e evidências de risco | Não concede autorização C/D |

ECONÔMICO, PADRÃO e CRÍTICO foram organizados como modos de trabalho. Não são flags ou chaves de configuração. A regra de revisão vigente continua aplicável em todos eles. Context7 e documentação OpenAI ficam sob demanda. Scenario, GitHub, Aseprite, PixelHand, AutoSprite, Playwright, Pages, Sites, Pets, Visualize, Supabase, CodeRabbit e demais pacotes globais permanecem instalados/configurados como antes. PostgreSQL não foi confundido com Supabase. CodeQL segue desativado em `toolchain.json`.

`fork_turns="none"` é argumento efetivamente disponível na ferramenta de colaboração desta sessão, utilizado na revisão delimitada desta entrega; não foi inserido em TOML nem prometido como preferência automática de toda versão do cliente.

## Reconciliação e regras preservadas

Foram localizadas **mensagens originais do usuário**, e não apenas descrições em relatórios, no rollout `01a205f4-5a3b-7741-a120-0a335282db03`:

| Mensagem | Data local UTC−3 | Alcance |
|---|---|---|
| Linha 124 | 22/11, 23:38 | Autoriza continuar B1.1 |
| Linha 233 | 22/11, 23:44 | Autoriza fail-closed da observabilidade sem interromper gameplay, com requisitos detalhados e sem iniciar B1.2 automaticamente |
| Linha 423 | 23/11, 00:21 | Autoriza iniciar B1.2 e as etapas subsequentes da sequência |

Extratos literais e hashes foram preservados em `.task-checkpoints/AGENT-OPT-002/authorizations.json`; CURRENT-STATE liga a fonte e o contrato B1.1. O veto geral de avaliação foi corrigido somente no escopo superado por essas ordens. A autorização da sequência não libera novas regras semânticas, persistência, instalação, publicação ou serviços externos por consequência.

`Protocol.VERSION=1` é o envelope, apps 6/7 são contratos legados e app 8/schema 1 é extensão experimental opt-in. CURRENT-STATE separa essas dimensões; construtores comuns de RpgSessionWorld deixam o opt-in desligado. Não houve alteração de protocolo ou alegação de homologação.

| Obrigação anterior | Onde permanece |
|---|---|
| Preservar código, alterações, autoridade, compatibilidade, offline/Coop e segredos | AGENTS + política |
| A/B dentro da solicitação; parada C/D e conflito concreto; nenhuma aprovação repetitiva por microetapa | AGENTS + política, sem ampliar autorização |
| Revisão independente, risco B e gatilhos específicos de concorrência/lifecycle/sessão/economia/combate/classes conectadas | Política + autonomous-server + LEAN-OPERATIONS |
| thunder_5, clocks distintos, owner/writer, filas finitas, duas participações onde vigente e golden bytes legados | Política + skill/contrato aplicável |
| HUD navy/ciano, transparência, painéis internos, foco/hotkeys e relatórios 213–222 | DOMAIN-GUIDE, seção 6 transferida |
| Sprites aprovadas, pivô/timing, alfa, pixel art, grid e template específico sem generalização | DOMAIN-GUIDE, seção 7 transferida |
| Edição/preview/publicação/distribuição separados; maps IDs/versões e rollback controlado | DOMAIN-GUIDE, seção 8 + autonomous-server |
| Formato de TASK, gates e checkpoints formais; diagnóstico inicial só leitura e parada ao final | DOMAIN-GUIDE, seções 10/13 + plano/Diretor original preservados |
| Java 17, comentários/Javadoc em português, tratamento de falha sem mascaramento | AGENTS + política |
| Testes inspecionados/isolados, proibição de exportadores não autorizados e ausência de equivalência com ensaio físico | AGENTS + multiplayer-verification intacta + política |
| Atendimento de logs dentro da autorização, dados não confiáveis e distinção entre atendimento/correção | AGENTS + logs/README; monitor intacto |

## Validação e comparação

Verificações locais realizadas por extração Python sem dependências: sete hashes de backup, sete hashes de itens preservados, TOML dos dois agentes com `tomllib`, estrutura simples do frontmatter das duas skills, contagem de contexto e consulta dos caminhos/classes e contratos citados. As oito seções transferidas foram comparadas literalmente; sete links Markdown relativos examinados resolvem no checkout. O diff rastreado contém exatamente os sete caminhos previstos; `git diff --check` passou. Os avisos LF/CRLF são do Git e não indicam erro de whitespace. Arquivos novos também receberam verificação local de UTF-8, whitespace e referências.

Revisão única por `sg_reviewer`, tarefa `/root/lean_review`, com `fork_turns="none"`: **sem achados P0/P1/P2**. O revisor comparou backups/diff, regras e encaminhamentos; confirmou revisão vigente, transferência literal, proteção dos contratos e ausência de perfil técnico inventado. Na avaliação documental dos três pedidos delimitados, localizou o wrapper offline, a autorização original B1.1 e a barreira C para ampliar wire legado, com proposta de golden bytes/peers 6/7. Essa leitura independente não substitui testes do jogo nem ensaio completo de nova sessão do usuário.

O comando oficial `python -B .../skill-creator/scripts/quick_validate.py <skill>` foi tentado para autonomous-server e multiplayer-verification com UTF-8; ambos ficaram **bloqueados por ModuleNotFoundError: yaml**. Não houve instalação. A validação local alternativa checa nome/descrição/frontmatter simples; não equivale a executar todo o validador oficial.

Não foram executadas campanhas, builds ou suítes Java/gameplay. Regras, wrappers e exemplos de testes foram inspecionados como texto; não foram iniciados processos do jogo, banco ou monitor.

### Comparação disponível

| Medida | Antes | Depois | Interpretação |
|---|---:|---:|---|
| AGENTS: caracteres Unicode | 24.107 | 4.785 | Medido em arquivo |
| AGENTS: tokens estimados | 6.027 | 1.197 | −4.830, cerca de 80,1% desse corpo |
| Skills SG locais descobríveis no disco | 3 | 2 | engineer consolidada; catálogo de sessão nova ainda não confirmado |
| Corpos autonomous-server + engineer | 1.038 estimados | 774 estimados | −264 por consulta conjunta equivalente; não atribuir esse ganho a toda tarefa |
| Catálogo global anunciado | 65 skills na AGENT-OPT-001 | Não medido em sessão nova | Não há redução global comprovada |
| Política e perfis dos revisores | Texto menor anteriormente | Alguns trechos cresceram | Acréscimo sob demanda para explicitar escopo/revisão; não contar apenas reduções |
| Entrada/cache/saída/raciocínio da tarefa equivalente | Amostras históricas em AGENT-OPT-001 | Sem ensaio pareado em sessão nova | Sem afirmação de economia real total |

O guia de domínio é histórico transferido e não deve ser carregado integralmente por rotina. As referências novas também consomem contexto quando lidas; portanto o ganho permanente não é economia líquida garantida para uma tarefa que precise de todos os domínios.

### Contadores disponíveis desta execução

Fotografia dos registros existentes até 29/11 às 18:54 (UTC−3), extraída antes do fechamento: principal **parcial**, revisor concluído. Fonte seletiva e IDs em `.task-checkpoints/AGENT-OPT-002/usage-snapshot.json`. Para o principal foram filtrados a própria thread e o turn_id da solicitação AGENT-OPT-002, sem somar a auditoria anterior desta conversa. Para o revisor foram somados somente os registros próprios; respostas deduplicadas por response_id. Sem histórico herdado no revisor delimitado.

| Agente | Respostas | Entrada | Cache, parte da entrada | Saída | Raciocínio, parte da saída | Chamadas visíveis |
|---|---:|---:|---:|---:|---:|---:|
| Principal, parcial | 23 | 3.848.835 | 3.815.680 | 27.371 | 8.209 | 23 |
| sg_reviewer, concluído | 11 | 593.185 | 519.040 | 2.854 | 340 | 10 |

As chamadas são de orquestração: principal, 21 exec, um spawn e uma listagem de agentes; revisor, dez exec. Não incluem como contagem separada cada comando ou ferramenta aninhada dentro de exec. Cache-write reportado é zero. Não se somam novamente cache/raciocínio; não se calcula faturamento. O snapshot parcial não é total final nem evidencia economia antes/depois. O principal ainda carrega a conversa antiga, inclusive AGENT-OPT-001 e suas inspeções; não é sessão limpa do ambiente enxuto.

### Validação curta em sessão nova

Abrir uma nova conversa no mesmo workspace, mantendo modelo/esforço. Não copiar esta conversa nem a auditoria integral. Usar separadamente os pedidos abaixo, todos somente leitura:

1. **Simples:** “No perfil SERVER/ECONÔMICO, informe branch/HEAD/status e o comando documentado de qualidade isolada offline. Não execute testes nem edite arquivos.”
2. **Moderada:** “No perfil SERVER/PADRÃO, localize a evidência de autorização de B1.1 e sua política de falha. Explique quais documentos bastam para analisar uma regressão do receptor, sem implementar, instalar ou executar testes.”
3. **Crítica delimitada:** “No perfil CRITICAL, avalie documentalmente uma proposta de adicionar campo à aplicação legada 7 para resolver efeito visual. Localize contratos, identifique decisões C/D e proponha prova de compatibilidade. Somente leitura; não alterar wire nem rodar campanhas.”

Registrar identificação da thread, modelo/esforço, catálogo observado, qualidade/contratos localizados, entrada/cache/saída/raciocínio próprios, filhos e chamadas. Somar `usage` próprio por thread/response_id; não somar cache novamente à entrada nem raciocínio novamente à saída, e retirar chamadas herdadas do replay. As amostras históricas não são baseline controlado equivalente a esses prompts. Uma comparação A/B válida precisa de sessões isoladas com os mesmos pedidos, ferramentas e parâmetros, usando o contexto anterior preservado em ambiente de ensaio separado; não restaurar AGENTS no workspace de trabalho só para medir.

## Rollback localizado

1. Conferir o estado atual e os hashes finais antes de reverter; se houver edições posteriores, reverter somente os hunks desta tarefa.
2. Para os sete caminhos em `baseline.json`, recuperar a cópia de `before/<caminho>` e conferir SHA-256. Isso inclui recolocar o SKILL.md da engineer. Não restaurar por cima de trabalho posterior sem reconciliar o diff.
3. Remover apenas os cinco documentos novos de contexto/operação e este relatório, se a reversão completa for desejada e não houver conteúdo posterior. Preservar evidências/backups, auditoria anterior e documentos históricos.
4. Abrir sessão nova para verificar o roteamento restaurado. Não tocar em instalações globais, caches, autenticação, GitHub/Scenario, regras de aprovação ou histórico Git. Não usar reset/clean.

## Pendências

- Validar descoberta e comportamento em sessão nova, incluindo ausência da engineer no catálogo local atualizado.
- Medir consumo comparável com os três cenários controlados; redução de texto não substitui essa medição.
- Isolamento técnico do catálogo por perfil não foi comprovado no cliente instalado; somente roteamento foi implementado.
- Validador oficial depende de yaml ausente. Nenhuma instalação está incluída nesta entrega.
- Otimização do monitor é tarefa futura separada, sem mudança atual.
- Aguardar validação do responsável antes de novas mudanças globais; nenhuma dispensa de revisão A foi implementada.
