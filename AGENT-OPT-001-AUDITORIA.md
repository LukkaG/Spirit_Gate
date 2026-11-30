# AGENT-OPT-001: auditoria e otimização do contexto operacional

Data: 29/11/2026, America/Sao_Paulo. Situação: **investigação concluída; propostas não implementadas**.

## 1. Resultado e limites

O maior ganho proposto está em reduzir o contexto permanente e o histórico transmitido aos revisores, corrigir referências de estado desatualizadas e escolher um único fluxo de revisão por risco. Remover arquivos instalados, isoladamente, não demonstra economia de tokens.

Foram encontrados 89 arquivos `SKILL.md`: 49 no diretório global do Codex, seis em `.agents` do usuário, três no projeto e 31 em caches de plugins. O catálogo efetivamente anunciado nesta sessão contém 65 skills. Há cinco perfis personalizados de subagente, sete MCPs declarados no TOML global e sete pacotes de plugins em cache. Cache não comprova instalação ativa, autenticação nem utilização.

O checkout começou limpo, na branch `beco`, HEAD `a10335e0` (`adicionando novas sprites`). Não havia diff local a preservar. A única escrita autorizada e realizada nesta tarefa é este relatório. Não houve subagentes, serviços externos, testes de gameplay, instalação, alteração de configuração, publicação ou operação Git de escrita.

### Evidência e método

| Camada | O que foi verificado | Limitação |
|---|---|---|
| Disco | Arquivos de instruções, TOML, manifests locais, metadados e textos de skills, scripts e documentação selecionada | Existência não prova carregamento |
| Sessão atual | Instruções fornecidas ao agente e `world_state` do rollout atual: AGENTS, catálogo, modelo e namespaces | Não é uma especificação universal do produto |
| Ferramentas | Metadados de `ALL_TOOLS`, sem executar conectores | Disponibilidade não prova conexão funcional |
| Uso histórico | Extração local de registros JSONL por thread/resposta, sem imprimir conversas completas | Amostra de conveniência, não representa toda a conta |
| Governança | AGENTS, política, plano técnico e trechos do Plano Diretor preservado; consolidados posteriores | Relatório de execução não substitui autorização original nem homologação |

As inspeções usaram `git status --short`, `git branch --show-current`, `git log -1 --oneline`, `rg`, leitura local e Python da máquina. Nenhum script auditado foi importado ou executado. A skill `openai-docs` foi consultada para orientar a distinção entre configuração e comportamento observado. Seu helper de atualização não foi executado: buscaria conteúdo externo e escreveria cache, fora da autorização desta tarefa. Não foi feita verificação online da documentação do produto. A skill `copy-review` orientou a revisão textual deste documento; regras próprias de inglês não foram aplicadas mecanicamente ao português.

Não foram lidos `auth.json`, arquivos de segredos, corpos de bancos de histórico, saves ou credenciais. Os caminhos do usuário são apresentados por aliases. Não se infere custo financeiro, limite de plano ou faturamento a partir de contadores locais.

### Convenções do inventário

| Alias | Caminho |
|---|---|
| `R` | Raiz deste checkout, `Projeto-K` |
| `U` | Perfil local do usuário |
| `C` | `U/.codex` |
| `S` | `C/skills` |
| `A` | `U/.agents/skills` |
| `P` | `C/plugins/cache/openai-curated-remote` |
| `Q` | `U/AppData/Local/SpiritGate/quality-tools` |

**Estimativas:** `ceil(caracteres Unicode / 4)`, sem tokenizer instalado. Bytes são os bytes reais em disco; linhas são `splitlines()` do texto decodificado. A estimativa não é contagem do modelo e não inclui schemas de ferramentas, imagens, referências transitivas ou histórico. Para arquivos binários/pastas, tokens não se aplicam. Todas as classificações são recomendações para AGENT-OPT-002, sem desativação nesta auditoria.

| Classe | Significado |
|---|---|
| A | Essencial permanente, possivelmente em versão condensada |
| B | Útil sob demanda |
| C | Redundante; consolidar responsabilidades |
| D | Candidato a sair do perfil Spirit Gate, preservando instalação e usos em outros projetos |
| E | Evidência insuficiente; manter até esclarecer |

O inventário individual, com medidas calculadas, aparece nos apêndices. As tabelas principais descrevem carregamento, acionamento, dependências e risco por perfil; cada linha dos apêndices referencia esse perfil. Isso evita repetir a mesma regra em dezenas de linhas.

## 2. Configuração e instruções efetivamente observadas

| Componente | Estado e carregamento | Classe, finalidade e risco |
|---|---|---|
| `R/AGENTS.md` | Texto integral fornecido na sessão; também encontrado em disco | A para governança; C para repetição e estado histórico. Redução exige preservar vetos, invariantes e encaminhamento por domínio. Risco alto se perder regras |
| AGENTS global/ancestrais | Não encontrados em `C`, perfil do usuário e ancestrais da raiz examinados | E: ausência nesses locais, sem atribuir conteúdo inexistente |
| AGENTS aninhados e overrides | A busca recursiva de `AGENTS*.md` no checkout encontrou apenas o arquivo raiz | E: nenhum override/subarquivo encontrado |
| `C/config.toml` | Modelo `gpt-6.1-sol`, esforço `medium`, tier `default`, projeto confiável e sete MCPs | A para defaults pessoais; B para MCPs. Não alterar sandbox/trust para economizar tokens |
| `R/.codex/config.toml` | Ausente; `.codex` local contém os dois perfis SG | E: não há configuração local a otimizar hoje |
| Configuração da sessão | Modelo registrado `gpt-6.1-sol`; permissões desta sessão: acesso irrestrito e aprovação `never` | A, fornecida pelo ambiente. O TOML global declara sandbox Windows `elevated`, mas não substitui permissões efetivas da sessão |
| CLI de terminal | Pacote npm local `@openai/codex` 0.164.0 | B. Versão verificada pelo package.json, sem atualização |
| Cliente desta sessão | `session_meta.cli_version` 0.171.0-alpha.13.2, origem VSCode | A como evidência de versão. Não presumir que o npm governe este cliente |
| `C/version.json` | Cache informa latest_version 0.164.0, consulta de 25/10 | E. Cache antigo, não prova versão atual disponível |
| `C/rules/default.rules` | Quatro regras de prefixo: versão do Aseprite e comandos Maven, inclusive `mvn clean test` | E. Regras de aprovação não são instrução para executar nem evidência de token economizado. Revisão de permissões seria tarefa separada |
| `.codex/essentials-profile.md` | Ausente | B proposto, apenas se reduzir redescoberta de comandos; não criar mais uma cópia de ARCHITECTURE/ACTIVE-TASK |
| `.vscode/settings.json` | Configuração local de editor encontrada | B. Não foi demonstrado carregamento automático de seu corpo no prompt |
| `C/config.toml.sprite-tools-backup-20261114-191755` | Backup encontrado | B histórico. Não confundir com configuração ativa; preservar |
| Regras da plataforma e catálogo de ferramentas | Fornecidos pelo host nesta sessão | A/E. Não são arquivos que esta auditoria possa reduzir ou substituir |
| Requirements/políticas administradas | Não encontrados `requirements.toml` nos locais de orientação examinados | E. Não houve inspeção de registro do Windows ou políticas corporativas; não afirmar inexistência global |

### Fontes documentais e prioridade

| Fonte | Papel canônico proposto | Carregamento observado/condição | Classe e risco |
|---|---|---|---|
| AGENTS | Convenções duradouras, invariantes resumidas e índice para regras aplicáveis | Permanente nesta sessão | A; alto |
| `docs/agent/SPIRIT-GATE-AUTONOMY-POLICY.md` | Definições A/B/C/D de risco, ciclo de manutenção e revisão obrigatória | Leitura por manutenção de servidor; lida nesta auditoria como objeto | B; alto |
| `.task-checkpoints/CORUJAO-IX/TASK-223/user-directive.txt` | Plano Diretor original, imutável como evidência histórica | Sob demanda para TASKs/gates do Corujão e reconciliação de decisões | B; alto para descartar, baixo para evitar releitura integral fora do domínio |
| `docs/CORUJAO-IX-PLANO.md` | Plano técnico/gates formais e adendo de autonomia | TASK formal do Corujão, não todo bug | B; alto |
| `docs/alpha/ALPHA-002-RELATORIO-CONSOLIDADO-A-C.md` | Índice datado da sequência A–C e seus limites | Retomada da Alpha; detalhes só quando necessários | B; médio: não substituir contratos por resumo |
| `docs/alpha/ALPHA-INFRA-PACK-001-RELATORIO-FINAL.md` | Índice datado da entrega de infraestrutura e pendências | Frente de infraestrutura/retomada | B; médio |
| `CONTINUIDADE-SPIRIT-GATE.md` | Registro histórico de 201/213 e ciclos anteriores | Somente assunto correspondente | C como fonte de estado atual; B como histórico |
| `docs/agent/FERRAMENTAS-E-SKILLS-20261123.md` | Procedência da instalação e limites de ferramentas | Instalação, troubleshooting e auditorias | B; baixo para não ler em bugs comuns |
| ADRs e contratos da frente | Decisões técnicas aprovadas e vetos específicos | Sempre que o patch alcançar o contrato correspondente | B; alto se omitidos em alteração relevante |
| READMEs de qualidade e logs | Comandos reais, efeitos colaterais e atendimento local | Antes de usar o wrapper/monitor correspondente | B; alto se executar sem inspeção |
| `.task-checkpoints/**` | Evidências históricas, manifests e cópias de rollback | Consulta dirigida por caminho/hash | B; alto para apagar, baixo para excluir de buscas genéricas |

Não existe evidência de que todos esses documentos sejam carregados automaticamente a cada tarefa. O AGENTS exige leitura de documentos diretamente relacionados, e exige relatórios 213–222 **antes de alterar HUD**, não para qualquer mudança. A política já recomenda não varrer tudo por ritual e não gerar seis documentos quando um basta.

## 3. Redundâncias e divergências

| Achado | Evidência local | Tratamento proposto e fonte canônica |
|---|---|---|
| Preservação e proibições repetidas | AGENTS §§1, 5, 9, 15; política; três skills SG; dois agentes SG | AGENTS guarda invariantes gerais; política detalha risco; skills/agentes referenciam, mantendo apenas suas regras específicas |
| Procedimento geral duplicado | `spiritgate-server-engineer`, 12 passos, repete baseline, pequenos patches, autoridade e entrega | Consolidar como entrada para autonomous-server e referências de domínio; manter mapa/publicação em encaminhamento próprio |
| Plano Diretor e AGENTS | Ambos repetem preservação, aprovação de arte, protocolo, saves e homologação física | Preservar original integral; no permanente, somente restrições universais e link para gates aplicáveis |
| Autonomia reapresentada em três superfícies | AGENTS §15, política e autonomous-server | Política define A/B/C/D; AGENTS declara ativação/alcance; skill descreve como investigar o servidor |
| Estratégia de testes repetida | multiplayer-verification e `sg_test_strategist` cobrem fixture sintética, regressão real, isolamento, ausência de prova física e até cinco prioridades no agente | Skill é o procedimento para o principal; estrategista é consulta independente quando necessária. Evitar chamar ambos para redigir o mesmo plano |
| Revisões simultâneas sobrepostas | `sg_reviewer`, logic/security/performance-review e orquestrador code-review; WIO também tem três fases | Um revisor de integração SG para risco do servidor; especialistas só quando trouxerem uma pergunta independente. Não executar todos por catálogo |
| Limite da proposta de economia | Política, ciclo §6, manda revisão independente quando há subagente; autonomous-server exige em concorrência/lifecycle/sessão/economia/combate/classes conectadas | Hoje essas exigências continuam valendo no escopo aplicável. Dispensar revisão de algum A simples é proposta de mudança de governança para aprovação |
| Orquestrador genérico amplia revisão | code-review seleciona skills em paralelo e exige lint; fallbacks de skills Essentials podem revisar branch inteira quando diff está vazio | Ao invocar, fornecer alvo e baseline explícitos; adaptar fluxo ao wrapper seguro do SG. Não ativar code-review para esta auditoria de ambiente |
| WIO pode multiplicar fases | WIO orienta scout, critic e reviewer quando o host e a política permitem | Manter para testes/workloads com incerteza real. Reduzir fases exige reconciliar instruções WIO, não ignorá-las após ativação |
| Estado B1.1 desatualizado | AGENTS §15 e política: avaliação apenas; consolidado A–C de 25/11, tabela B, liga `ALPHA-002-B1-1-EXECUCAO.md` e descreve execução B1.1–B1.5 | Conflito documental confirmado. Localizar autorização posterior original e registrar supersessão explícita. Não revogar veto com base apenas em relatório |
| V6 e apps 6/7 versus extensão experimental | AGENTS ancora V6 histórico; política menciona 6/7; consolidados recentes incluem aplicação 8 opt-in e B1.4 | CURRENT-STATE deve distinguir baseline legado, experimento e distribuição. Não renomear protocolo nem afirmar homologação nesta auditoria |
| Contexto histórico longo no permanente | AGENTS §§4, 6, 7 descrevem Corujão VIII, HUD e sprites em todas as tarefas | Contexto visual e histórico sob demanda, mantendo proteção dos assets e dos modos no permanente |
| Arte com vários caminhos equivalentes | imagegen, generate2d*, video2dsprite, Scenario, pixel-art*, PixelHand, Aseprite, autosprite | Um roteador por resultado: edição determinística, geração raster, animação, mapa. Manter exceções de ferramenta pedida pelo usuário |
| Backend com catálogo de web/apps | Supabase, Sites, Pages, Pets, rotas e webhooks aparecem no catálogo, sem vínculo comprovado com runtime Java desta tarefa | Candidatos a sair de um perfil de servidor, sem remover capacidades do perfil de arte ou uso pessoal |
| Monitor inicia novas conversas | `tools/monitorar_erros.py:198`, um `codex exec` por trecho de até 64 KiB; prompt repete regras e manda ler AGENTS | Possível custo recorrente. Propor triagem por assinatura e limite de tentativas com preservação da fila; não alterar o monitor nesta etapa |
| Retentativas não têm teto total no trecho inspecionado | Monitor linhas 279–282: backoff exponencial limitado a 300 s | Risco potencial de repetição em falha persistente; não há prova de gasto atual nem autorização para mudar atendimento |
| Buscas capturam cópias históricas | Busca inicial por planos retornou baselines repetidos em checkpoints e arquivos de runtime | Excluir checkpoints/build/dist/saves de descoberta genérica; acessar explicitamente quando necessários. Preservar arquivos |
| Dois orquestradores de qualidade com efeitos diferentes | `tools/qualidade.py` executa Maven `clean test` no projeto e descoberta ampla de testes Python, gravando relatórios em docs; `tools/server_quality/run_quality.py` prepara cópia isolada e testes selecionados | Priorizar o wrapper inspecionado para manutenção de servidor. O nome qualidade não garante isolamento; não usar o runner amplo por atalho |
| Relatórios e planejamento em cascata | Plano do Corujão exige entregas por TASK; adendo de 22/11 isenta microcorreções A/B de planos/checkpoints novos | Aplicar distinção já aprovada. TASK formal mantém gates; manutenção delegada recebe um registro proporcional |

A duplicação de conteúdo foi confirmada por leitura; seu custo exato por tarefa não foi medido. Regras repetidas podem funcionar como defesa local de um agente: consolidá-las requer testar se o agente ainda recebe as invariantes aplicáveis.

## 4. MCPs, plugins e ferramentas

### MCPs declarados no TOML global

| Servidor | Declaração local | Disponibilidade nesta sessão | Classe, aplicação e risco de retirada do perfil |
|---|---|---|---|
| context7 | Processo `npx`, pacote context7-mcp | Namespace anunciado; duas ferramentas descobertas | B: documentação de bibliotecas; médio. Configuração pode resolver pacote ao iniciar; não foi iniciada aqui |
| openaiDeveloperDocs | Endpoint oficial de documentação | Namespace anunciado; cinco ferramentas | B: dúvidas de Codex/API; baixo para backend comum; nenhuma consulta externa realizada |
| playwright | Processo `npx`, pacote `@playwright/mcp@latest` | Namespace anunciado; 25 ferramentas | B: browser/previews, não renderização Swing; baixo no perfil servidor |
| github | Endpoint readonly, autenticação por variável de ambiente | Namespace ausente do catálogo desta sessão | E: não concluir desconexão nem falta de uso; configuração não prova disponibilidade |
| pixelhand | Node local, ferramenta em `C/tools/PixelHand`, toolset core | Namespace anunciado; 28 ferramentas | B no perfil arte, D no servidor; médio para edição de sprites aprovada |
| aseprite | Executável local pixel-mcp e perfil próprio | Namespace anunciado; 50 ferramentas | B no perfil arte, D no servidor; médio para pipeline existente |
| scenario | Endpoint remoto Scenario | Namespace ausente nesta sessão, embora seis skills Scenario estejam anunciadas | E: verificar capacidade e autorização quando houver tarefa de arte; não testar conexão nesta auditoria |

PixelHand e Aseprite têm áreas comuns, mas não são intercambiáveis sem testar preservação de paleta, camadas e animação. Context7 e documentação OpenAI atendem fontes diferentes. MCP declarado e MCP anunciado são contagens diferentes; não se deve somá-las como servidores conectados. Descrições completas de ferramentas diferidas não foram todas carregadas no início: há namespaces e descoberta seletiva por metadados.

### Pacotes de plugins encontrados em cache

| Pacote/versão em `P` | Skills em disco | Evidência na sessão | Classe e proposta |
|---|---:|---|---|
| pages/0.1.26 | 4 | Quatro skills e namespace chatgpt_space | B pessoal; D no perfil servidor. Não ativar para relatório Markdown explicitamente solicitado |
| sites/1.1.7 | 2 | Duas skills e namespace sites | B para sites; D servidor Java. Publicar continua ação separada |
| work-pets/0.1.6 | 3 | Três skills e namespace pets | D servidor; manter escolha pessoal do usuário |
| visualize/1.0.89 | 1 | Skill anunciada; usa recursos de visualização conforme workflow | B: explicações interativas; D no perfil backend mínimo sem necessidade visual |
| plugin-management/0.1.0 | 1 | Skill e namespace anunciados | B: administrar plugins; não usar para procurar novos serviços nesta auditoria |
| openai-templates/0.1.1 | 20 | Nenhuma das 20 skills consta no catálogo desta sessão | E. Cache de templates não prova custo recorrente de prompt |
| autosprite/1.0.0 | 0 | Namespace autosprite anunciado; manifest e mcp.json locais | B arte; D servidor. Não gerar sprite para esta tarefa |

Outros namespaces anunciados: document control, hotline, safety settings e search service. Não foram encontrados como pacotes correspondentes nesse cache; podem ser fornecidos pelo host. Classe E para administração local, sem proposta de remover ferramentas de suporte/segurança. As ferramentas nativas de shell, patch, tempo, imagem, web e coordenação também pertencem à sessão, não ao TOML do projeto.

Não houve chamada a MCP remoto ou app nesta auditoria. Não há base para afirmar que um servidor seja inútil por não ter sido usado em uma amostra curta. GitHub/Scenario ficam E; arte e apps ficam D **somente no perfil de servidor proposto**.

## 5. Proposta de modos operacionais

Os modos abaixo são política de trabalho proposta, não nomes de profiles/config keys comprovadamente suportados pelo cliente. Não foi gerado TOML especulativo.

| Aspecto | ECONÔMICO | PADRÃO | CRÍTICO |
|---|---|---|---|
| Entrada típica | Pergunta local, comentário, documento curto, correção privada simples | Funcionalidade localizada, vários arquivos ligados, teste de regressão | Concorrência, protocolo, identidade, persistência, segurança e arquitetura |
| Contexto | AGENTS condensado, pedido e trechos necessários; estado atual quando relevante | Acrescentar arquitetura do domínio e skill específica | Acrescentar contrato aprovado, ADRs, vetos e evidências do mecanismo |
| Skills | Somente a diretamente aplicável | Um fluxo principal; complementos justificados pelo diff | Verificação e revisão especializada orientadas a riscos concretos |
| Delegação proposta | Principal executa; sem delegação por rotina | Um revisor independente quando exigido pelo risco/governança | Revisão independente; estrategista se houver lacuna de prova e responsabilidades distintas |
| Regra vigente | Não dispensa a revisão obrigatória aplicável da política/skill | Preservar revisão para risco B e os gatilhos específicos | Preservar revisão e parada C/D antes de executar decisão não autorizada |
| Testes | Dirigidos ao comportamento; documento não exige gameplay | Regressão da área + build adequado | Ordem determinística, golden bytes, TCP e demais regressões afetadas, com isolamento pré-inspecionado |
| Entrega | Um registro curto com resultado/limites | Um relatório proporcional | Evidências exigidas pelo gate formal; homologação física separada |

Concorrência com contrato preservado pode ser risco A/B na política, mas merece modo CRÍTICO para a prova. Modo não concede autorização. Uma mudança C/D continua parada até autorização específica. Propor revisão dispensável para certos A exige aceite em AGENT-OPT-002; não se aplica retroativamente.

Para revisores, preferir uma pergunta delimitada, arquivos/contrato e diff identificados. Quando suportado e autorizado pelo workflow, avaliar `fork_turns="none"` para não copiar toda a conversa, fornecendo explicitamente as regras e decisões necessárias. Não reduzir histórico a ponto de ocultar veto ou autorização. Não delegar novamente a mesma descoberta ao principal e a três agentes.

## 6. Estrutura mínima de contexto proposta

`CURRENT-STATE.md`, `ARCHITECTURE.md` e `ACTIVE-TASK.md` não foram encontrados com esses nomes na inspeção do checkout. São proposta de AGENT-OPT-002, não arquivos criados aqui.

| Documento | Conteúdo e tamanho-alvo estimado | Atualização e leitura |
|---|---|---|
| AGENTS.md | 800–1.200 tokens: idioma, preservação, invariantes resumidas, proibições, risco/links, gates aplicáveis | Permanente; manutenção por mudança de regra |
| CURRENT-STATE.md | 400–700 tokens: data, HEAD de referência, baseline versus experimento, autorizações verificadas, pendências | Por marco real; ler em retomada, não repetir a cada comando |
| ARCHITECTURE.md | 600–1.000 tokens: mapa real de módulos/entradas, contratos e comandos confirmados; links por domínio | Sob demanda, trechos relevantes; sem repetir governança |
| ACTIVE-TASK.md | 200–400 tokens: objetivo atual, autorização, exclusões, aceite e evidências | Tarefa longa/retomada; pedido curto já pode suprir esse papel |
| ADRs/contratos | Sem limite artificial que elimine decisões | Consultar o contrato atingido e seus adendos aprovados |
| Histórico | Preservar originais, relatórios e checkpoints | Índice por frente/data; leitura integral só quando necessária |

Recomenda-se que possam deixar de ser releitura integral de rotina: Plano Diretor fora de TASK formal, continuidade antiga fora de HUD, relatórios 213–222 fora de HUD, documentação de instalação fora de tooling, detalhes artísticos em bugs TCP e relatórios completos anteriores quando o índice atual fornece a decisão com fonte. Não há proposta de suprimir o contrato que a mudança afeta.

Para evitar criar mais documentação redundante, CURRENT-STATE deve apontar para os consolidados existentes; ARCHITECTURE guarda apenas o mapa; ACTIVE-TASK pode ser dispensado em tarefas curtas. Nenhum deles deve ser copiado integralmente em todo relatório final. O monitor permanece um fluxo separado e não será reconfigurado por consequência.

## 7. Consumo observado e estimativas de redução

### Como as métricas foram extraídas

Foram enumerados 276 JSONLs locais, aproximadamente 3,21 GB. A enumeração usou metadados; não foram carregados todos os corpos. A análise detalhada cobriu os 14 rollouts mais recentes e um rollout adicional simples de 15/11. Para localizar a amostra simples, foram examinados cabeçalhos e trechos iniciais limitados a 300.000 caracteres em arquivos selecionados entre as posições 15 e 80. Grandes logs foram percorridos localmente em streaming; a conversa recebeu apenas extratos e agregados.

Os resultados dos apêndices usam `token_usage_record`, filtrando `payload.thread_id == session_meta.id` e deduplicando por `response_id`. Somam-se apenas os campos numéricos de `usage`. Não se somam snapshots acumulados de `event_msg.token_count`.

**Armadilha confirmada:** o rollout do revisor WIO de 26/11 termina com `total_token_usage.total_tokens = 5.762.191`, mas seus registros próprios somam 1.102.648. A diferença inclui histórico herdado; tratá-la como gasto próprio superestimaria o agente. Chamadas de ferramentas também aparecem no replay. Contagens brutas dos arquivos filhos não são frequência de uso próprio.

`cached_input_tokens` é parcela da entrada nos registros observados; `reasoning_output_tokens` está incluído na saída, confirmado por `last_usage_includes_reasoning=true`. Não somar cache novamente à entrada nem raciocínio novamente à saída. `cache_write_input_tokens` aparece como zero na amostra. Esses são contadores locais, não extrato de cobrança.

### Interpretação

| Sinal | Conclusão sustentada | O que não prova |
|---|---|---|
| Entrada inicial de cerca de 27–28 mil tokens em sessões recentes | Existe custo de contexto inicial antes da investigação extensa | Que todo esse custo vem de AGENTS/skills |
| Catálogo anunciado com cerca de 30 mil caracteres | Nomes, descrições e caminhos têm custo mesmo sem ler corpos | Que 89 corpos de skills foram carregados |
| Revisores da integração de sprites receberam entradas iniciais próprias de cerca de 132–166 mil tokens | Forks com histórico amplo aumentam a entrada enviada aos revisores | Que a revisão era dispensável ou que todo o conteúdo foi inútil |
| Muito cache nas amostras | Reenvio de contexto ocorre com reaproveitamento reportado | Que o custo financeiro equivale à mesma quantidade sem cache |
| Várias etapas e ferramentas em uma conversa | Contexto cresce e volta a entrar nas respostas seguintes | Quantos tokens pertencem a cada releitura sem correlacionar conteúdo e resposta |

O caso simples é uma consulta sobre preparação para Alpha, sem patch. O moderado é integração de sprites aprovadas, com revisores. O crítico é infraestrutura Alpha. A classificação é analítica e não uma equivalência de esforço entre tarefas. Amostras não permitem estimar economia total mensal nem comparar qualidade final dos workflows.

### Cenários de redução propostos

| Intervenção | Base e meta | Economia estimada e condição |
|---|---|---|
| Condensar AGENTS | Corpo atual de aproximadamente 6 mil tokens estimados → 800–1.200 | Cerca de 4,8–5,2 mil tokens de contexto por inclusão; preservação das regras deve ser revisada |
| Catálogo específico de servidor | Catálogo atual aproximadamente 7,5 mil tokens estimados → orçamento proposto de 1,5–2,5 mil | Cerca de 5–6 mil tokens por inclusão, se o host permitir limitar descoberta por perfil. Não basta apagar arquivos em disco |
| Permanente + catálogo | Base estimada aproximada 13,5 mil → 2,3–3,7 mil | Cerca de 9,8–11,2 mil, ou 73–83% **desses dois blocos**, antes de acrescentar estado/tarefa/arquitetura |
| Contexto adicional seletivo | CURRENT-STATE, ACTIVE-TASK e trechos de arquitetura | Consome parte do ganho acima; orçamento adicional proposto de 0,6–1,8 mil tokens conforme tarefa |
| Evitar releitura de política/skills | Reutilizar o texto já presente na tarefa, salvo mudança/compaction/novo agente | Ganho variável; nenhum percentual medido |
| Escopo explícito em ferramentas | Extrair linhas, resumir métricas localmente e limitar saídas | Ganho variável; esta auditoria teve saídas truncadas nas primeiras buscas, demonstrando oportunidade operacional |
| Contexto próprio de revisão | Fornecer contrato/diff em vez de fork integral quando permitido | Redução potencial grande por resposta; nenhum valor de economia validado sem ensaio pareado |
| Desativar MCP sem uso comprovado | Não há medição pareada de schemas/contexto diferido | Economia desconhecida; não atribuir ao tamanho de executáveis |

As faixas são orçamentos de projeto, não resultados medidos. Mesmo que se economizem 10 mil tokens no primeiro envio, não se pode extrapolar linearmente para todas as respostas: cache, histórico, compaction e ferramentas variam. Não se propõe reduzir esforço de raciocínio ou trocar modelo sem medir qualidade e custo em tarefas comparáveis.

## 8. Manter, consolidar e avaliar desativação

| Decisão proposta | Componentes | Dependências e riscos |
|---|---|---|
| Manter | Governança central, política de risco, contratos/ADRs, skill SG de execução e verificação, sg_reviewer e wrapper seguro | Invariantes, revisão obrigatória e isolamento não podem se perder |
| Consolidar | server-engineer com autonomous-server; repetições de AGENTS/política; instruções SG de teste/revisor; roteamento de arte e revisão | Preservar regras específicas e acionamento explícito; testar descoberta em sessão nova |
| Sob demanda | WIO, especialistas de revisão, triagem, ferramentas de arte, MCPs de documentação/browser e histórico | Retirada do catálogo permanente não deve impedir chamada autorizada |
| Candidatos a sair apenas do perfil servidor | Pets, Sites, Pages, templates, Supabase, webhooks/rotas e ferramentas artísticas | Projetos pessoais/arte podem depender deles; não recomendar desinstalação global |
| Não ativar no SG fechado | CodeQL no fluxo de qualidade | `toolchain.json` fixa `codeqlAnalysis=disabled`; README e wrapper o mantêm fora de `all`. Não reativar por existir skill ou binário |
| Evidência insuficiente | GitHub/Scenario não anunciados; estado de instalação/autenticação de apps; uso fora da amostra | Não desativar por ausência na amostra |

Supabase é serviço distinto de PostgreSQL: não foi comprovado uso de Supabase pelo runtime SG. A skill de boas práticas Postgres continua útil quando houver tarefa de banco. CodeRabbit instalado não significa autenticado: o documento de instalação registra `not_authenticated` em 23/11; estado atual não foi consultado externamente. A skill peer-review exige solicitação explícita de segunda opinião externa e não foi acionada por esta auditoria.

## 9. AGENT-OPT-002: implementação e rollback propostos

Nenhuma etapa abaixo está autorizada por este relatório.

| Etapa | Mudança proposta | Critério de aceite | Reversão localizada |
|---|---|---|---|
| 1. Fechar decisões | Aprovar o perfil de servidor, regras canônicas e eventual dispensa de revisão A simples; localizar autorizações Alpha posteriores | Matriz dos vetos e suas fontes, sem autorização inferida de relatório | Manter documentos vigentes sem alteração |
| 2. Registrar baseline | Capturar hashes/conteúdo dos arquivos que serão alterados, estado do catálogo e configuração efetiva; backup local no workspace | Escopo de arquivos exato e nenhuma credencial no registro | Restaurar somente arquivos editados, preservando mudanças concorrentes |
| 3. Condensar documentação | AGENTS enxuto e índices mínimos de estado/arquitetura/tarefa; originais preservados | Cada invariante e gate anterior mapeado para fonte acessível; nenhuma perda de veto | Repor versões anteriores dos arquivos afetados; retirar apenas índices novos se aprovado |
| 4. Consolidar workflows | Roteador SG e responsabilidades claras de revisão/testes | Uma tarefa não chama workflows equivalentes por padrão; revisão obrigatória continua ocorrendo | Restaurar skills/perfis alterados pelos hashes do baseline |
| 5. Limitar descoberta | Investigar mecanismo suportado pelo cliente instalado para perfil/catálogo/MCP, antes de escrever configuração | Sessão nova confirma catálogo desejado e recuperação das capacidades sob demanda | Repor entradas exatas anteriores; não apagar caches, tokens ou instalações |
| 6. Medir | Ensaios locais pareados: simples, moderado e crítico, mesma especificação e critérios | Entrada, cache, saída/raciocínio, filhos e chamadas deduplicados; comparar qualidade e duração, não só tokens | Retornar ao perfil anterior se houver regressão ou economia não demonstrada |
| 7. Entregar | Um único relatório de implementação e comparação | Sem commit/push/publicação, instalações ou alterações de gameplay por consequência | Reversão apenas dos hunks dessa implementação |

Antes de retirar uma skill ou MCP global, confirmar se atende outros projetos. Não mover pacotes para pastas supostamente ignoradas sem verificar o comportamento do cliente. Não há proposta de apagar histórico, fazer limpeza de caches ou alterar permissões. Modificar monitor, automação, regras de aprovação ou scripts executáveis exige escopo próprio aprovado.

## 10. Verificação desta entrega

Esta é uma auditoria estática do ambiente, com métricas locais seletivas. Não foram executadas suítes Java, builds, processos de servidor, clientes Swing, Radmin, launcher ou ferramentas de análise de gameplay. O status do monitor foi consultado: arquivo relata `aguardando`, lista vazia de pendências/falhas e timestamp de 02/11/2026 às 04:15 no fuso UTC−3; isso não comprova processo ativo hoje. Existem sete TXT na pasta de erros, mas sua presença não comprova pendência atual. Não foram atendidos ou corrigidos porque o escopo ativo proíbe alterações de produção.

O relatório foi verificado quanto a paths inventariados, medidas, contadores próprios por thread, classificações e escopo de escrita. A revisão textual não identificou necessidade de outro relatório. A configuração efetiva de plugins administrados e a documentação online do cliente permanecem sem verificação por limite expresso de acesso externo.

Próximo passo sugerido: aprovar o escopo de AGENT-OPT-002 e decidir a reconciliação das fontes de estado antes de qualquer limpeza. A auditoria não concede essa aprovação. Este inventário é referência de auditoria sob demanda, sem proposta de torná-lo leitura obrigatória em tarefas futuras.

## Apêndice A. Skills individuais

As medidas abaixo são bytes / linhas / tokens estimados do SKILL.md, sem suas referências. Tipo de todos os itens: skill. `anunciada` significa nome/descrição/caminho presentes no catálogo desta sessão; `disco` significa encontrada, sem anúncio no catálogo. O corpo de uma skill é consultado sob demanda; sua mera leitura local por um script de inventário não ativa o workflow. Na coluna uso, `auditoria` identifica aplicação nesta entrega e `ND` significa frequência própria não determinada.

| Perfil | Carregamento, condição, dependências, importância e risco comuns |
|---|---|
| SG | Servidor SG; acionamento por manutenção/multiplayer. Leitura por domínio; dependência da política e contratos. Importância alta; risco alto ao remover regras. |
| REV | Revisão/triagem; acionamento conforme diff, falha ou pedido. Depende de alvo/baseline e ferramentas locais; importância média/alta; risco médio. |
| TST | Testes; acionamento por comportamento/regressão concreta. Depende de runner e isolamento; importância alta; risco médio/alto. |
| ART | Arte; acionamento por pedido de asset/edição/animação. Depende do pipeline e ferramenta indicada; importância alta em arte, baixa no servidor; risco médio. |
| DB | Banco; somente tarefa de Postgres/Supabase. Depende de schema/contrato e autorização; importância condicional; risco alto ao omitir regras em tarefa de banco. |
| APP | Apps/plugins; somente finalidade solicitada. Depende de capacidade/autorização do host e eventual serviço externo; baixa importância no servidor; risco baixo para retirá-la desse perfil. |
| ADM | Administração/documentação do agente; sob demanda. Depende de caminhos e produto real; importância condicional; risco médio. |
| HID | Presente em disco, não anunciado. Não se atribui custo ao prompt nem remoção segura; importância/risco sem evidência suficiente. |

| Nome | Caminho | B / linhas / ~tokens | Descoberta / uso | Perfil | Classe / motivo | Finalidade / gatilho | Dependências / sobreposição |
|---|---|---|---|---|---|---|---|
| create-statusline | S/.system/create-statusline/SKILL.md | 2801 / 20 / ~696 | disco; ND | ADM | E: sem anúncio; verificar dependentes antes de retirar | Personalizar statusline do agente. | alvo e ferramentas locais aplicáveis; 1 refs/0 scripts em disco; não somados |
| imagegen | S/.system/imagegen/SKILL.md | 19516 / 315 / ~4791 | anunciada; ND | ART | B: procedimento específico sob demanda | Gerar/editar imagem raster quando o resultado pedido for bitmap. | ferramenta específica; assets aprovados; 5 refs/2 scripts em disco; não somados; roteamento comum com outras skills de arte |
| openai-docs | S/.system/openai-docs/SKILL.md | 2672 / 20 / ~663 | anunciada; auditoria | ADM | B: procedimento específico sob demanda | Orientar dúvidas de Codex/ChatGPT e onboarding API. | alvo e ferramentas locais aplicáveis; 9 refs/3 scripts em disco; não somados |
| review-agent | S/.system/review-agent/SKILL.md | 2718 / 57 / ~665 | disco; ND | REV | E: sem anúncio; verificar dependentes antes de retirar | Suporte interno de agente revisor. | alvo e ferramentas locais aplicáveis; sobreposição por especialidade com sg_reviewer |
| skill-creator | S/.system/skill-creator/SKILL.md | 15540 / 229 / ~3828 | anunciada; ND | ADM | B: procedimento específico sob demanda | Criar ou atualizar uma skill solicitada. | alvo e ferramentas locais aplicáveis; 1 refs/3 scripts em disco; não somados |
| skill-installer | S/.system/skill-installer/SKILL.md | 3425 / 58 / ~842 | anunciada; ND | ADM | B: procedimento específico sob demanda | Instalar/listar skills quando solicitado; instalação exige autorização. | alvo e ferramentas locais aplicáveis; 0 refs/3 scripts em disco; não somados |
| audit-context-building | S/audit-context-building/SKILL.md | 3991 / 72 / ~996 | anunciada; ND | REV | B: procedimento específico sob demanda | Entender premissas e contratos antes de auditoria de código. | alvo e ferramentas locais aplicáveis; sobreposição por especialidade com sg_reviewer |
| code-review | S/code-review/SKILL.md | 5278 / 114 / ~1315 | anunciada; ND | REV | B: procedimento específico sob demanda | Orquestrar revisão de diff com especialistas paralelos quando pedida. | skills REV/TST; subagentes; sobreposição por especialidade com sg_reviewer |
| codeart2d | S/codeart2d/SKILL.md | 9930 / 82 / ~2462 | disco; ND | ART | E: sem anúncio; verificar dependentes antes de retirar | Arte desenhada por código, apenas quando solicitada. | pedido explícito; pipeline de arte; 14 refs/14 scripts em disco; não somados; roteamento comum com outras skills de arte |
| codeql | S/codeql/SKILL.md | 18600 / 295 / ~4618 | anunciada; ND | REV | D: análise desativada pela política de projeto fechado | SAST/dataflow com CodeQL; fluxo SG fechado desativado. | alvo e ferramentas locais aplicáveis; 12 refs/16 scripts em disco; não somados; sobreposição por especialidade com sg_reviewer |
| coderabbit-code-review | S/coderabbit-code-review/SKILL.md | 9793 / 180 / ~2404 | anunciada; ND | REV | B: procedimento específico sob demanda | Revisão CodeRabbit somente a pedido explícito. | CLI/conta CodeRabbit; pedido explícito; 4 refs/0 scripts em disco; não somados; sobreposição por especialidade com sg_reviewer |
| coderabbit-config | S/coderabbit-config/SKILL.md | 5872 / 102 / ~1468 | anunciada; ND | REV | B: procedimento específico sob demanda | Configurar/validar arquivo CodeRabbit solicitado. | CLI/conta CodeRabbit; pedido explícito; sobreposição por especialidade com sg_reviewer |
| coderabbit-setup | S/coderabbit-setup/SKILL.md | 3729 / 68 / ~914 | anunciada; ND | REV | B: procedimento específico sob demanda | Diagnosticar/setup CodeRabbit solicitado. | CLI/conta CodeRabbit; pedido explícito; 1 refs/0 scripts em disco; não somados; sobreposição por especialidade com sg_reviewer |
| copy-review | S/copy-review/SKILL.md | 13148 / 158 / ~3244 | anunciada; auditoria | REV | B: procedimento específico sob demanda | Revisar texto/documentação alterada e padrões de escrita. | alvo e ferramentas locais aplicáveis; sobreposição por especialidade com sg_reviewer |
| dependency-audit | S/dependency-audit/SKILL.md | 3613 / 62 / ~897 | anunciada; ND | REV | B: procedimento específico sob demanda | Auditar dependências e CVEs quando manifesto muda ou há pedido. | alvo e ferramentas locais aplicáveis; sobreposição por especialidade com sg_reviewer |
| docs-sync | S/docs-sync/SKILL.md | 3656 / 63 / ~908 | anunciada; ND | REV | B: procedimento específico sob demanda | Conferir documentação após mudar API/config/comandos. | alvo e ferramentas locais aplicáveis; sobreposição por especialidade com sg_reviewer |
| e2e-failure-triage | S/e2e-failure-triage/SKILL.md | 2081 / 40 / ~519 | anunciada; ND | TST | B: procedimento específico sob demanda | Diagnosticar resultado de E2E falho. | alvo e ferramentas locais aplicáveis; escolher um fluxo principal de testes |
| flaky-test-investigation | S/flaky-test-investigation/SKILL.md | 3511 / 52 / ~874 | anunciada; ND | TST | B: procedimento específico sob demanda | Investigar falha intermitente antes de corrigir. | alvo e ferramentas locais aplicáveis; escolher um fluxo principal de testes |
| generate2dmap | S/generate2dmap/SKILL.md | 11883 / 94 / ~2948 | anunciada; ND | ART | B: procedimento específico sob demanda | Gerar mapa/cena 2D, navegação e exportações. | generate2dmedia/route_media.py; 14 refs/25 scripts em disco; não somados; roteamento comum com outras skills de arte |
| generate2dmedia | S/generate2dmedia/SKILL.md | 8677 / 73 / ~2151 | disco; ND | ART | E: sem anúncio; verificar dependentes antes de retirar | Rotear geração de mídia usada por outras skills de arte. | ferramenta específica; assets aprovados; 10 refs/8 scripts em disco; não somados; roteamento comum com outras skills de arte |
| generate2dsprite | S/generate2dsprite/SKILL.md | 14404 / 106 / ~3575 | anunciada; ND | ART | B: procedimento específico sob demanda | Gerar personagem/prop/FX e empacotar sprites. | generate2dmedia/route_media.py; 14 refs/17 scripts em disco; não somados; roteamento comum com outras skills de arte |
| lint | S/lint/SKILL.md | 4447 / 97 / ~1106 | anunciada; ND | REV | B: procedimento específico sob demanda | Executar lint configurado sobre arquivos afetados. | alvo e ferramentas locais aplicáveis; sobreposição por especialidade com sg_reviewer |
| logic-review | S/logic-review/SKILL.md | 4576 / 80 / ~1137 | anunciada; ND | REV | B: procedimento específico sob demanda | Revisar correção lógica de handlers/dados. | alvo e ferramentas locais aplicáveis; sobreposição por especialidade com sg_reviewer |
| peer-review | S/peer-review/SKILL.md | 19489 / 236 / ~4873 | anunciada; ND | REV | B: procedimento específico sob demanda | Segunda opinião externa somente em solicitação explícita. | provedor externo; pedido explícito; 2 refs/3 scripts em disco; não somados; sobreposição por especialidade com sg_reviewer |
| performance-audit | S/performance-audit/SKILL.md | 4230 / 93 / ~1052 | anunciada; ND | REV | B: procedimento específico sob demanda | Revisar queries, loops e custo de handlers alterados. | alvo e ferramentas locais aplicáveis; sobreposição por especialidade com sg_reviewer |
| pixel-art-animator | S/pixel-art-animator/SKILL.md | 10595 / 315 / ~2563 | anunciada; ND | ART | B: procedimento específico sob demanda | Editar frames, tags e timing de animações. | Aseprite; pipeline de assets; roteamento comum com outras skills de arte |
| pixel-art-creator | S/pixel-art-creator/SKILL.md | 9307 / 277 / ~2258 | anunciada; ND | ART | B: procedimento específico sob demanda | Criar canvas, camadas e desenho pixel art. | Aseprite; pipeline de assets; roteamento comum com outras skills de arte |
| pixel-art-exporter | S/pixel-art-exporter/SKILL.md | 22410 / 746 / ~5413 | anunciada; ND | ART | B: procedimento específico sob demanda | Exportar PNG/GIF/atlas e metadados. | Aseprite; pipeline de assets; roteamento comum com outras skills de arte |
| pixel-art-professional | S/pixel-art-professional/SKILL.md | 12947 / 376 / ~3143 | anunciada; ND | ART | B: procedimento específico sob demanda | Refinar paleta, shading e acabamento pixel art. | Aseprite; pipeline de assets; roteamento comum com outras skills de arte |
| pixelhand | S/pixelhand/SKILL.md | 3658 / 34 / ~906 | anunciada; ND | ART | B: procedimento específico sob demanda | Edição determinística pelo PixelHand quando solicitado. | ferramenta específica; assets aprovados; roteamento comum com outras skills de arte |
| property-based-testing | S/property-based-testing/SKILL.md | 4306 / 68 / ~1071 | anunciada; ND | TST | B: procedimento específico sob demanda | Testar domínios/invariantes, codecs e normalizadores. | alvo e ferramentas locais aplicáveis; 5 refs/0 scripts em disco; não somados; escolher um fluxo principal de testes |
| rea-sprite-polish | S/rea-sprite-polish/SKILL.md | 3471 / 34 / ~860 | anunciada; ND | ART | B: procedimento específico sob demanda | Polir sprites REA aprovadas sem redesenhar animação. | ferramenta específica; assets aprovados; 1 refs/0 scripts em disco; não somados; roteamento comum com outras skills de arte |
| route-audit | S/route-audit/SKILL.md | 3171 / 46 / ~787 | anunciada; ND | REV | D: sem integração correspondente comprovada no servidor | Cruzar rotas web e handlers após mudança. | alvo e ferramentas locais aplicáveis; sobreposição por especialidade com sg_reviewer |
| scenario | S/scenario/SKILL.md | 18368 / 257 / ~4589 | anunciada; ND | ART | B: procedimento específico sob demanda | Selecionar modelos e operar geração via Scenario. | MCP Scenario; serviço externo; 2 refs/0 scripts em disco; não somados; roteamento comum com outras skills de arte |
| scenario-consistency | S/scenario-consistency/SKILL.md | 14944 / 196 / ~3736 | anunciada; ND | ART | B: procedimento específico sob demanda | Manter identidade/estilo entre gerações Scenario. | MCP Scenario; serviço externo; roteamento comum com outras skills de arte |
| scenario-game-assets | S/scenario-game-assets/SKILL.md | 17904 / 234 / ~4476 | anunciada; ND | ART | B: procedimento específico sob demanda | Gerar assets de jogo via Scenario. | MCP Scenario; serviço externo; 0 refs/1 scripts em disco; não somados; roteamento comum com outras skills de arte |
| scenario-refine-loop | S/scenario-refine-loop/SKILL.md | 7419 / 88 / ~1855 | anunciada; ND | ART | B: procedimento específico sob demanda | Revisar/iterar resultados de geração Scenario. | MCP Scenario; serviço externo; roteamento comum com outras skills de arte |
| scenario-sprite-animation | S/scenario-sprite-animation/SKILL.md | 18154 / 194 / ~4539 | anunciada; ND | ART | B: procedimento específico sob demanda | Animar sprites e cortar sheets/vídeos Scenario. | MCP Scenario; serviço externo; 2 refs/4 scripts em disco; não somados; roteamento comum com outras skills de arte |
| scenario-video | S/scenario-video/SKILL.md | 17331 / 217 / ~4333 | anunciada; ND | ART | B: procedimento específico sob demanda | Gerar/editar vídeo pelo Scenario. | MCP Scenario; serviço externo; roteamento comum com outras skills de arte |
| security-review | S/security-review/SKILL.md | 5836 / 98 / ~1450 | anunciada; ND | REV | B: procedimento específico sob demanda | Revisar auth, input e segurança de código alterado. | alvo e ferramentas locais aplicáveis; sobreposição por especialidade com sg_reviewer |
| stacktrace-triage | S/stacktrace-triage/SKILL.md | 3112 / 44 / ~771 | anunciada; ND | REV | B: procedimento específico sob demanda | Localizar causa comprovável em stack trace. | alvo e ferramentas locais aplicáveis; sobreposição por especialidade com sg_reviewer |
| test | S/test/SKILL.md | 2820 / 54 / ~695 | anunciada; ND | TST | B: procedimento específico sob demanda | Descobrir/executar testes quando solicitado. | alvo e ferramentas locais aplicáveis; escolher um fluxo principal de testes |
| test-plan | S/test-plan/SKILL.md | 3414 / 79 / ~850 | anunciada; ND | TST | B: procedimento específico sob demanda | Planejar testes por implementação e riscos. | alvo e ferramentas locais aplicáveis; escolher um fluxo principal de testes |
| validate-migrations | S/validate-migrations/SKILL.md | 4162 / 77 / ~1035 | anunciada; ND | DB | B: procedimento específico sob demanda | Validar migrations quando houver alteração de banco. | schema/contrato; ferramentas de banco |
| variant-analysis | S/variant-analysis/SKILL.md | 3903 / 76 / ~967 | anunciada; ND | REV | B: procedimento específico sob demanda | Buscar variantes depois de um bug identificado. | alvo e ferramentas locais aplicáveis; 4 refs/0 scripts em disco; não somados; sobreposição por especialidade com sg_reviewer |
| video2dsprite | S/video2dsprite/SKILL.md | 15406 / 108 / ~3825 | anunciada; ND | ART | B: procedimento específico sob demanda | Animar master aprovado por vídeo e extrair frames. | generate2dmedia/route_media.py; 12 refs/19 scripts em disco; não somados; roteamento comum com outras skills de arte |
| webhook-review | S/webhook-review/SKILL.md | 4429 / 77 / ~1102 | anunciada; ND | REV | D: sem integração correspondente comprovada no servidor | Validar assinatura e idempotência de webhook. | alvo e ferramentas locais aplicáveis; sobreposição por especialidade com sg_reviewer |
| wio | S/wio/SKILL.md | 23400 / 357 / ~5850 | anunciada; ND | TST | B: procedimento específico sob demanda | Descobrir candidatos, planejar e avaliar valor de testes/workloads. | referências WIO; 3 agentes quando permitido; 45 refs/2 scripts em disco; não somados; escolher um fluxo principal de testes |
| write-tests | S/write-tests/SKILL.md | 3554 / 63 / ~885 | anunciada; ND | TST | B: procedimento específico sob demanda | Escrever regressão conforme framework existente. | alvo e ferramentas locais aplicáveis; escolher um fluxo principal de testes |
| find-skills | A/find-skills/SKILL.md | 5472 / 141 / ~1364 | anunciada; ND | ADM | B: procedimento específico sob demanda | Descobrir skills quando o usuário procura capacidade. | alvo e ferramentas locais aplicáveis |
| reverse-engineer-anything | A/reverse-engineer-anything/SKILL.md | 23523 / 356 / ~5881 | anunciada; ND | ART | B: procedimento específico sob demanda | Analisar artefato distribuído/runtime por REA. | ferramenta específica; assets aprovados; 6 refs/0 scripts em disco; não somados; roteamento comum com outras skills de arte |
| sprite-animation-assets | A/sprite-animation-assets/SKILL.md | 3444 / 85 / ~585 | anunciada; ND | ART | B: procedimento específico sob demanda | Planejar/empacotar frames, GIF e atlas raster. | ferramenta específica; assets aprovados; 1 refs/2 scripts em disco; não somados; roteamento comum com outras skills de arte |
| supabase | A/supabase/SKILL.md | 12979 / 149 / ~3199 | anunciada; ND | DB | D: sem integração correspondente comprovada no servidor | Trabalhar em produto Supabase; uso no SG não comprovado. | schema/contrato; ferramentas de banco; 1 refs/0 scripts em disco; não somados |
| supabase-postgres-best-practices | A/supabase-postgres-best-practices/SKILL.md | 3295 / 64 / ~808 | anunciada; ND | DB | B: procedimento específico sob demanda | Regras de schema/segurança/desempenho PostgreSQL. | schema/contrato; ferramentas de banco; 34 refs/0 scripts em disco; não somados |
| transparent-visual-assets | A/transparent-visual-assets/SKILL.md | 3862 / 78 / ~575 | anunciada; ND | ART | B: procedimento específico sob demanda | Gerar/limpar PNG com transparência. | ferramenta específica; assets aprovados; 1 refs/1 scripts em disco; não somados; roteamento comum com outras skills de arte |
| spiritgate-autonomous-server | R/.agents/skills/spiritgate-autonomous-server/SKILL.md | 2826 / 28 / ~684 | anunciada; ND | SG | B: procedimento específico sob demanda | Investigar e corrigir servidor por risco A/B com evidências. | AGENTS/política/contrato; sobrepõe server-engineer/política |
| spiritgate-multiplayer-verification | R/.agents/skills/spiritgate-multiplayer-verification/SKILL.md | 2858 / 32 / ~696 | anunciada; ND | SG | B: procedimento específico sob demanda | Provar regressões Java/TCP e isolar efeitos de testes. | AGENTS/política/contrato; sobrepõe sg_test_strategist/WIO |
| spiritgate-server-engineer | R/.agents/skills/spiritgate-server-engineer/SKILL.md | 1485 / 31 / ~354 | anunciada; ND | SG | C: repete AGENTS e execução SG | Procedimento geral de servidor, rede, mapas e recuperação. | AGENTS/política/contrato |
| openai-templates:artifact-template-analytics-dashboard | P/openai-templates/0.1.1/skills/artifact-template-analytics-dashboard/SKILL.md | 1497 / 22 / ~375 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento analytics-dashboard; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-business-review | P/openai-templates/0.1.1/skills/artifact-template-business-review/SKILL.md | 1475 / 22 / ~369 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento business-review; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-design-report | P/openai-templates/0.1.1/skills/artifact-template-design-report/SKILL.md | 1437 / 22 / ~360 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento design-report; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-experiment-analysis | P/openai-templates/0.1.1/skills/artifact-template-experiment-analysis/SKILL.md | 1456 / 22 / ~364 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento experiment-analysis; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-financial-budget | P/openai-templates/0.1.1/skills/artifact-template-financial-budget/SKILL.md | 1486 / 22 / ~372 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento financial-budget; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-investment-committee-memo | P/openai-templates/0.1.1/skills/artifact-template-investment-committee-memo/SKILL.md | 1496 / 22 / ~374 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento investment-committee-memo; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-legal-memorandum | P/openai-templates/0.1.1/skills/artifact-template-legal-memorandum/SKILL.md | 1434 / 22 / ~359 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento legal-memorandum; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-market-trends-report | P/openai-templates/0.1.1/skills/artifact-template-market-trends-report/SKILL.md | 1498 / 22 / ~375 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento market-trends-report; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-minimal-letterhead | P/openai-templates/0.1.1/skills/artifact-template-minimal-letterhead/SKILL.md | 1470 / 22 / ~368 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento minimal-letterhead; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-operating-calendar | P/openai-templates/0.1.1/skills/artifact-template-operating-calendar/SKILL.md | 1500 / 22 / ~375 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento operating-calendar; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-operating-review | P/openai-templates/0.1.1/skills/artifact-template-operating-review/SKILL.md | 1483 / 22 / ~371 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento operating-review; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-project-kickoff | P/openai-templates/0.1.1/skills/artifact-template-project-kickoff/SKILL.md | 1463 / 22 / ~366 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento project-kickoff; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-project-tracker | P/openai-templates/0.1.1/skills/artifact-template-project-tracker/SKILL.md | 1484 / 22 / ~371 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento project-tracker; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-sales-pipeline | P/openai-templates/0.1.1/skills/artifact-template-sales-pipeline/SKILL.md | 1482 / 22 / ~371 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento sales-pipeline; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-simple-dark-mode | P/openai-templates/0.1.1/skills/artifact-template-simple-dark-mode/SKILL.md | 1478 / 22 / ~370 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento simple-dark-mode; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-simple-light-mode | P/openai-templates/0.1.1/skills/artifact-template-simple-light-mode/SKILL.md | 1487 / 22 / ~372 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento simple-light-mode; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-strategy-memorandum | P/openai-templates/0.1.1/skills/artifact-template-strategy-memorandum/SKILL.md | 1446 / 22 / ~362 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento strategy-memorandum; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-system-design | P/openai-templates/0.1.1/skills/artifact-template-system-design/SKILL.md | 1445 / 22 / ~362 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento system-design; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-team-alignment | P/openai-templates/0.1.1/skills/artifact-template-team-alignment/SKILL.md | 1473 / 22 / ~369 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento team-alignment; somente geração desse formato. | plugin/host; serviço correspondente |
| openai-templates:artifact-template-three-statement-forecast | P/openai-templates/0.1.1/skills/artifact-template-three-statement-forecast/SKILL.md | 1552 / 22 / ~388 | disco; ND | APP | E: sem anúncio; verificar dependentes antes de retirar | Template de documento three-statement-forecast; somente geração desse formato. | plugin/host; serviço correspondente |
| pages:maintain-space | P/pages/0.1.26/skills/maintain-space/SKILL.md | 6600 / 49 / ~1648 | anunciada; ND | APP | D: fora do perfil servidor; manter outros usos | Manter conteúdo de Space quando solicitado. | plugin/host; serviço correspondente |
| pages:manage-schedules | P/pages/0.1.26/skills/manage-schedules/SKILL.md | 7719 / 94 / ~1914 | anunciada; ND | APP | D: fora do perfil servidor; manter outros usos | Gerenciar agendas de páginas quando solicitado. | plugin/host; serviço correspondente |
| pages:organize-space | P/pages/0.1.26/skills/organize-space/SKILL.md | 8959 / 51 / ~2238 | anunciada; ND | APP | D: fora do perfil servidor; manter outros usos | Organizar páginas/Space solicitado. | plugin/host; serviço correspondente |
| pages:write-page | P/pages/0.1.26/skills/write-page/SKILL.md | 10721 / 78 / ~2681 | anunciada; ND | APP | D: fora do perfil servidor; manter outros usos | Salvar/editar página quando solicitado, respeitando Markdown explícito. | plugin/host; serviço correspondente; 3 refs/0 scripts em disco; não somados |
| plugin-management:plugin-management | P/plugin-management/0.1.0/skills/plugin-management/SKILL.md | 2983 / 58 / ~746 | anunciada; ND | APP | B: procedimento específico sob demanda | Administrar descoberta e permissões de plugins. | plugin/host; serviço correspondente |
| sites:sites | P/sites/1.1.7/skills/sites/SKILL.md | 13743 / 171 / ~3435 | anunciada; ND | APP | D: fora do perfil servidor; manter outros usos | Construir/editar/publicar site solicitado. | plugin/host; serviço correspondente; 10 refs/1 scripts em disco; não somados |
| sites:sites-remix | P/sites/1.1.7/skills/sites-remix/SKILL.md | 7348 / 51 / ~1837 | anunciada; ND | APP | D: fora do perfil servidor; manter outros usos | Remixar um Site identificado. | plugin/host; serviço correspondente |
| visualize:visualize | P/visualize/1.0.89/skills/visualize/SKILL.md | 31059 / 318 / ~7757 | anunciada; ND | APP | B: procedimento específico sob demanda | Criar explicação/visualização interativa útil. | plugin/host; serviço correspondente; 0 refs/5 scripts em disco; não somados |
| work-pets:create-pet | P/work-pets/0.1.6/skills/create-pet/SKILL.md | 17353 / 171 / ~4339 | anunciada; ND | APP | D: fora do perfil servidor; manter outros usos | Criar pet animado do ChatGPT Work solicitado. | plugin/host; serviço correspondente; 1 refs/18 scripts em disco; não somados |
| work-pets:pets | P/work-pets/0.1.6/skills/pets/SKILL.md | 3552 / 49 / ~888 | anunciada; ND | APP | D: fora do perfil servidor; manter outros usos | Listar/selecionar pets do ChatGPT Work. | plugin/host; serviço correspondente |
| work-pets:update-pet | P/work-pets/0.1.6/skills/update-pet/SKILL.md | 4272 / 43 / ~1068 | anunciada; ND | APP | D: fora do perfil servidor; manter outros usos | Reparar/atualizar pet do ChatGPT Work. | plugin/host; serviço correspondente |

Há 24 skills em disco sem anúncio nesta sessão. Isso inclui create-statusline, review-agent, codeart2d, generate2dmedia e 20 templates. Em especial, generate2dmedia é dependência declarada dos fluxos generate2d*/video2dsprite: não deve ser removida por estar oculta no catálogo. Referências e scripts não foram ativados apenas por estarem instalados.

## Apêndice B. Subagentes personalizados

Tipo: perfis TOML de agentes. Todos estão anunciados como papéis disponíveis nesta sessão; nenhum foi iniciado nesta auditoria. O texto do perfil é instrução do agente quando selecionado, não comprovação de que seu corpo esteja integralmente no contexto do principal. ND significa frequência global não determinada.

| Nome | Caminho | B / linhas / ~tokens | Classe | Finalidade e acionamento | Dependências, sobreposição e risco | Uso |
|---|---|---|---|---|---|---|
| wio-candidate-scout | C/agents/wio-candidate-scout.toml | 1209 / 4 / ~302 | B | Descobrir candidato de teste/workload antes da estratégia, quando WIO acionado e permitido. | WIO + referências seletivas; sobrepõe estrategista SG; importância condicional, risco médio. | 0 nesta auditoria; ND global |
| wio-strategy-critic | C/agents/wio-strategy-critic.toml | 1053 / 4 / ~263 | B | Contestar estratégia antes da implementação de testes WIO. | WIO + referências seletivas; sobrepõe estrategista SG; importância condicional, risco médio. | 0 nesta auditoria; ND global |
| wio-test-reviewer | C/agents/wio-test-reviewer.toml | 1166 / 4 / ~291 | B | Julgar teste escrito KEEP/REDO/REMOVE no workflow WIO. | WIO + diff e contrato; sobrepõe parte de sg_reviewer; importância condicional, risco médio. | 0 nesta auditoria; ND global |
| sg_reviewer | R/.codex/agents/sg-reviewer.toml | 1105 / 9 / ~269 | B | Revisão independente SG por risco/gatilho obrigatório; contratos, concorrência, segurança e provas. | Política + diff + contrato; sobrepõe REV e WIO reviewer; importância alta, retirada com risco alto. | 0 nesta auditoria; ND global |
| sg_test_strategist | R/.codex/agents/sg-test-strategist.toml | 1107 / 10 / ~270 | B | Estratégia de até cinco testes quando há dúvida relevante de prova. | Política + contrato/testes; sobrepõe multiplayer-verification e WIO scout/critic; importância alta condicional, risco médio. | 0 nesta auditoria; ND global |

Os papéis default/explorer/worker são fornecidos pelo host; não foram encontrados como perfis personalizados nestas duas pastas. Não remover agentes WIO isoladamente mantendo uma skill que ainda os exige sem antes reconciliar o workflow.

## Apêndice C. Documentos, regras e scripts medidos

Tipo/carregamento explícitos na tabela. Frequência global de leitura não determinada: menção em instrução é condição de leitura, não telemetria de frequência. Importância e risco indicados por domínio; scripts não foram executados.

| Caminho / componente | Tipo / carregamento | B / linhas / ~tokens | Classe | Finalidade, dependências e risco |
|---|---|---|---|---|
| R/AGENTS.md | instrução permanente | 24937 / 367 / ~6027 | A/C | governança + conteúdo histórico; alta/alto |
| C/config.toml | configuração, leitura pelo cliente | 1274 / 51 / ~319 | A/B | defaults e MCP; alta/alto |
| C/rules/default.rules | regra de aprovação, eficácia depende da sessão | 366 / 4 / ~92 | E | permissões; não otimizar por tokens |
| C/config.toml.sprite-tools-backup-20261114-191755 | backup não ativo | 841 / 35 / ~211 | B | histórico; baixo risco ao não carregar |
| R/.vscode/settings.json | editor, não demonstrado no prompt | 142 / 4 / ~36 | B | IDE; sobreposição não demonstrada |
| R/docs/agent/SPIRIT-GATE-AUTONOMY-POLICY.md | documento sob demanda de servidor | 7518 / 53 / ~1809 | B | risco/revisão; alta/alto; sobrepõe AGENTS/SG |
| R/docs/CORUJAO-IX-PLANO.md | plano/gates sob demanda | 5974 / 59 / ~1442 | B | TASK formal; alta/alto; depende do Diretor |
| R/.task-checkpoints/CORUJAO-IX/TASK-223/user-directive.txt | Plano Diretor original, histórico preservado | 18559 / 676 / ~4327 | B | gates/autorizações; alta/alto |
| R/CONTINUIDADE-SPIRIT-GATE.md | continuidade histórica, leitura manual | 11381 / 197 / ~2723 | C/B | sobrepõe estado antigo; risco médio se tratado como atual |
| R/docs/agent/FERRAMENTAS-E-SKILLS-20261123.md | procedência de ferramentas, sob demanda | 3412 / 62 / ~837 | B | depende de manifests; importância média |
| R/docs/alpha/ALPHA-002-RELATORIO-CONSOLIDADO-A-C.md | índice datado, retomada Alpha | 11493 / 70 / ~2799 | B | contratos A-C; alta/médio |
| R/docs/alpha/ALPHA-INFRA-PACK-001-RELATORIO-FINAL.md | relatório de infraestrutura, sob demanda | 10707 / 74 / ~2599 | B | evidências/limites; alta/médio |
| R/logs/README.md | manual do monitor, sob demanda | 4364 / 86 / ~1091 | B | depende do monitor; média/médio |
| R/tools/monitorar_erros.py | script de automação, externo a esta conversa | 17913 / 348 / ~4453 | B | Python/Codex CLI/fila; custo de chamadas novas; alta/alto |
| R/tools/monitorar-erros.ps1 | controle do monitor quando solicitado | 3624 / 65 / ~906 | B | monitor Python; média/médio |
| R/tools/compile-local.ps1 | build local, consulta antes de executar | 7638 / 128 / ~1878 | B | JDK/layout local; alta/médio |
| R/tools/run-local-tests.py | runner local, consulta antes de executar | 7042 / 138 / ~1726 | B | compilação e testes; alta/alto |
| R/tools/server_quality/install_tools.py | script/config/documento de qualidade, sob demanda | 5640 / 125 / ~1409 | B | instalador; execução requer aprovação; alta/alto |
| R/tools/server_quality/pmd-ruleset.xml | script/config/documento de qualidade, sob demanda | 595 / 11 / ~149 | B | qualidade isolada; consultar antes de execução; alta/alto |
| R/tools/server_quality/pom.xml | script/config/documento de qualidade, sob demanda | 3791 / 59 / ~948 | B | qualidade isolada; consultar antes de execução; alta/alto |
| R/tools/server_quality/README.md | script/config/documento de qualidade, sob demanda | 5540 / 68 / ~1385 | B | qualidade isolada; consultar antes de execução; alta/alto |
| R/tools/server_quality/run_b15_campaign.py | script/config/documento de qualidade, sob demanda | 4570 / 96 / ~1139 | B | campanha de apresentação; somente frente autorizada; alta/alto |
| R/tools/server_quality/run_dedicated_smoke.py | script/config/documento de qualidade, sob demanda | 7249 / 134 / ~1809 | B | qualidade isolada; consultar antes de execução; alta/alto |
| R/tools/server_quality/run_presentation_calibration.py | script/config/documento de qualidade, sob demanda | 31337 / 418 / ~7706 | B | campanha de apresentação; somente frente autorizada; alta/alto |
| R/tools/server_quality/run_presentation_retention.py | script/config/documento de qualidade, sob demanda | 7097 / 123 / ~1769 | B | campanha de apresentação; somente frente autorizada; alta/alto |
| R/tools/server_quality/run_presentation_teardown.py | script/config/documento de qualidade, sob demanda | 4961 / 95 / ~1237 | B | campanha de apresentação; somente frente autorizada; alta/alto |
| R/tools/server_quality/run_quality.py | script/config/documento de qualidade, sob demanda | 8545 / 159 / ~2137 | B | qualidade isolada; consultar antes de execução; alta/alto |
| R/tools/server_quality/test_b15_campaign.py | script/config/documento de qualidade, sob demanda | 3223 / 54 / ~806 | B | testes da infraestrutura de qualidade; sob demanda; média/médio |
| R/tools/server_quality/test_install_tools.py | script/config/documento de qualidade, sob demanda | 3404 / 81 / ~851 | B | testes da infraestrutura de qualidade; sob demanda; média/médio |
| R/tools/server_quality/test_run_quality.py | script/config/documento de qualidade, sob demanda | 1282 / 31 / ~321 | B | testes da infraestrutura de qualidade; sob demanda; média/médio |
| R/tools/server_quality/toolchain.json | script/config/documento de qualidade, sob demanda | 2104 / 66 / ~526 | B | qualidade isolada; consultar antes de execução; alta/alto |
| R/.github/modernize/java-upgrade/hooks/scripts/recordToolUse.ps1 | script de hook encontrado; ativação não demonstrada | 695 / 17 / ~174 | E | não atribuir instrução permanente ou uso ao Codex |
| R/.github/modernize/java-upgrade/hooks/scripts/recordToolUse.sh | script de hook encontrado; ativação não demonstrada | 608 / 27 / ~152 | E | não atribuir instrução permanente ou uso ao Codex |
| S/.system/openai-docs/references/codex-self-knowledge.md | referência lida nesta auditoria; sob demanda | 7488 / 71 / ~1855 | B | orientação de produto; não substitui observação local |

### Manifests de plugins

Todos são metadados de pacotes em cache; frequência de carregamento pelo host não determinada. Dependem do host/plugin correspondente, sobrepõem as skills do mesmo pacote e não devem ser somados como corpos obrigatórios de prompt. Classes e importância seguem a tabela de plugins; risco de retirada global não foi validado.

| Manifest (tipo: configuração de plugin) | B / linhas / ~tokens | Classe contextual |
|---|---|---|
| P/autosprite/1.0.0/.app.json | 126 / 8 / ~32 | B |
| P/autosprite/1.0.0/mcp.json | 214 / 9 / ~54 | B |
| P/autosprite/1.0.0/plugin.json | 6515 / 113 / ~1629 | B |
| P/openai-templates/0.1.1/.app.json | 126 / 8 / ~32 | E |
| P/openai-templates/0.1.1/.codex-plugin/plugin.json | 1610 / 45 / ~403 | E |
| P/pages/0.1.26/.app.json | 102 / 8 / ~26 | D servidor / B outros usos |
| P/pages/0.1.26/.codex-plugin/plugin.json | 926 / 36 / ~232 | D servidor / B outros usos |
| P/plugin-management/0.1.0/.app.json | 126 / 8 / ~32 | B |
| P/plugin-management/0.1.0/.codex-plugin/plugin.json | 1538 / 46 / ~385 | B |
| P/sites/1.1.7/.app.json | 122 / 8 / ~31 | D servidor / B outros usos |
| P/sites/1.1.7/.codex-plugin/plugin.json | 1955 / 58 / ~489 | D servidor / B outros usos |
| P/visualize/1.0.89/.app.json | 110 / 8 / ~28 | B |
| P/visualize/1.0.89/.codex-plugin/plugin.json | 1701 / 50 / ~426 | B |
| P/work-pets/0.1.6/.app.json | 116 / 8 / ~29 | D servidor / B outros usos |
| P/work-pets/0.1.6/.codex-plugin/plugin.json | 1837 / 50 / ~460 | D servidor / B outros usos |

### Árvores de referência e artefatos não carregados integralmente

| Árvore | Arquivos | Bytes em disco | Tokens efetivos | Classe | Finalidade / leitura |
|---|---|---|---|---|---|
| R/docs | 2202 | 118926140 | N/A | B | documentação por domínio; contratos/ADRs sob demanda |
| R/.task-checkpoints | 249452 | 11821368027 | N/A | B | histórico/evidência; não somar ao prompt |
| C/sessions | 276 | 3211644560 | N/A | B | telemetria/histórico local; extração seletiva |
| C/rules | 1 | 366 | N/A | E | aprovação; eficácia específica da sessão |

Tamanhos de árvores são armazenamento e podem incluir binários/cópias. Não são custo do agente. Bibliotecas/testes Java sob server_quality são instrumentos de teste, não prompts individuais; o manifesto e o POM fixam suas dependências. Em Q foram confirmadas pastas SpotBugs 4.10.5, Find Security Bugs 1.14.0, PMD 7.29.0, Jazzer 0.30.0, Toxiproxy 2.13.0 e CodeQL 2.27.4. Os cinco primeiros são B, sob demanda conforme o wrapper/campanha; CodeQL é D para ativação no SG fechado e permanece instalado. A versão do CodeRabbit foi apenas documentada em 23/11, sem execução nesta auditoria. Nenhum desses binários consome o equivalente de seu tamanho no prompt.

## Apêndice D. Métricas locais reproduzíveis

Os IDs abreviados abaixo identificam os arquivos de rollout, sem transcrever mensagens ou dados pessoais. Os registros são localizados em C/sessions/AAAA/MM/DD/rollout-...-ID.jsonl; datas correspondem aos nomes locais dos arquivos. A auditoria atual em 29/11 foi excluída da tabela de tarefas comparáveis porque ainda estava em andamento.

| ID | Tipo analítico | Respostas | Entrada | Cache (parte entrada) | Entrada menos cache | Saída | Raciocínio (parte saída) | Total entrada+saída |
|---|---|---|---|---|---|---|---|---|
| 01a21ae4-58f0 | moderado: integração de sprites | 67 | 9610071 | 9440768 | 169303 | 46365 | 10331 | 9656436 |
| 01a21aef-5c6a | subagente wio-test-reviewer | 6 | 1101187 | 905984 | 195203 | 1461 | 328 | 1102648 |
| 01a21aea-fa33 | subagente wio-strategy-critic | 17 | 2608772 | 2434304 | 174468 | 3280 | 606 | 2612052 |
| 01a21aea-de85 | subagente sg_reviewer | 24 | 4113678 | 4050432 | 63246 | 5907 | 1933 | 4119585 |
| 01a21ae4-af24 | arte: animação em 8 direções | 74 | 7268979 | 7132032 | 136947 | 28384 | 5181 | 7297363 |
| 01a20fcf-fceb | crítico: pré-implantação C1 | 80 | 10762522 | 10473216 | 289306 | 38037 | 11759 | 10800559 |
| 01a21534-7711 | crítico: infraestrutura Alpha | 119 | 17375532 | 17205120 | 170412 | 62678 | 32375 | 17438210 |
| 01a21772-410b | distribuição/testes portáteis | 22 | 1451170 | 1371136 | 80034 | 7600 | 896 | 1458770 |
| 01a21534-ef79 | subagente worker | 60 | 7049772 | 6956288 | 93484 | 27061 | 6324 | 7076833 |
| 01a21535-048f | subagente sg_test_strategist | 16 | 1474871 | 1410944 | 63927 | 3832 | 354 | 1478703 |
| 01a21538-b586 | subagente sg_reviewer | 45 | 7358664 | 7264256 | 94408 | 12801 | 6440 | 7371465 |
| 01a21534-da2d | subagente worker | 125 | 17228759 | 17118848 | 109911 | 52494 | 23392 | 17281253 |
| 01a20ff4-f546 | crítico: plano de infraestrutura | 239 | 47552472 | 46891136 | 661336 | 61102 | 6236 | 47613574 |
| 01a1dd2c-b1ba | simples: consulta de prontidão Alpha | 5 | 184381 | 147712 | 36669 | 1836 | 41 | 186217 |

### Chamadas de ferramentas visíveis

As chamadas em response_item foram deduplicadas por call_id. Para filhos, foram retirados call_ids também presentes no arquivo do pai, evitando replay herdado. A tabela conta ferramentas de orquestração visíveis, como exec; não equivale ao número de comandos shell ou MCPs chamados dentro de um exec. IDs/nomes registrados são preservados, inclusive aliases antigos.

| ID | Pai | Chamadas próprias visíveis | Distribuição por nome |
|---|---|---|---|
| 01a21ae4-58f0 | raiz | 62 | exec=52; followup_task=5; request_user_input_async=1; send_message=1; spawn_agent=3 |
| 01a21aef-5c6a | 01a21ae4-58f0 | 4 | exec=4 |
| 01a21aea-fa33 | 01a21ae4-58f0 | 14 | exec=9; send_message=5 |
| 01a21aea-de85 | 01a21ae4-58f0 | 20 | exec=15; send_message=5 |
| 01a21ae4-af24 | raiz | 68 | exec=59; sleep=5; wait=4 |
| 01a20fcf-fceb | raiz | 65 | exec=48; followup_task=5; send_message=3; sleep=6; spawn_agent=3 |
| 01a21534-7711 | raiz | 90 | exec=49; followup_task=9; request_user_input_async=1; send_message=26; sleep=1; spawn_agent=4 |
| 01a21772-410b | raiz | 18 | exec=18 |
| 01a21534-ef79 | 01a21534-7711 | 54 | exec=38; send_message=16 |
| 01a21535-048f | 01a21534-7711 | 14 | exec=8; send_message=6 |
| 01a21538-b586 | 01a21534-7711 | 41 | exec=19; send_message=17; wait_agent=5 |
| 01a21534-da2d | 01a21534-7711 | 108 | exec=84; send_message=24 |
| 01a20ff4-f546 | raiz | 226 | exec=160; followup_task=7; request_user_input_async=1; send_message=1; send_message_to_user_async=1; spawn_agent=3; wait=53 |
| 01a1dd2c-b1ba | raiz | 4 | exec=4 |

### Consumo próprio dos filhos das duas tarefas com delegação

| Raiz | Filhos na amostra | Entrada própria dos filhos | Cache | Saída | Raciocínio | Total próprio dos filhos |
|---|---|---|---|---|---|---|
| 01a21ae4-58f0 | 3 | 7823637 | 7390720 | 10648 | 2867 | 7834285 |
| 01a21534-7711 | 4 | 33112066 | 32750336 | 96188 | 36510 | 33208254 |

A soma dos filhos é adicional aos registros próprios da raiz; cada resposta foi atribuída por thread. Contexto compartilhado enviado novamente em uma chamada real continua sendo entrada daquela chamada, mesmo quando em cache. A amostra não declara que esses agentes foram desperdício: sua necessidade depende dos riscos e das regras então aplicáveis.

### Medidas dos blocos de contexto

| Bloco | Caracteres Unicode | Linhas | Tokens estimados | Estado |
|---|---|---|---|---|
| AGENTS em disco | 24107 | 367 | 6027 | corpo fornecido nesta sessão |
| Catálogo host_skills.body | 29967 | 78 | 7492 | 65 descrições/caminhos, não 89 corpos |
| 89 corpos de SKILL.md em disco | 627844 | N/A | 156995 | armazenamento; não atribuir ao prompt |

Não foi feita atribuição por tokens a releituras individuais ou a cada ferramenta aninhada. Para AGENT-OPT-002, registrar tamanhos de saídas, leituras por caminho e respostas próprias em ensaio controlado, sem guardar segredos.

## Apêndice E. Identificação das fontes centrais

Hashes SHA-256 permitem reconhecer o estado auditado sem copiar documentos inteiros. Não são backup e não autorizam restaurar por cima de mudanças posteriores.

| Arquivo | SHA-256 |
|---|---|
| R/AGENTS.md | 4d3eedb56c42e38055b4aafb47bb850c465ed860904954513fb669dc13428d6e |
| C/config.toml | 9ad9a149995ccec9f93cdaf4ab9af4491539830d0b3f0f859a1f2e5889717185 |
| C/rules/default.rules | 39a595caa4d2ba20507f38d945a1afa224801c98d9a319afde11abd4068623b6 |
| C/config.toml.sprite-tools-backup-20261114-191755 | 54252bab6a8fd45d503f6e40ab7566a4a606e50214fbc7c0c2ac421d1f0b1849 |
| R/.vscode/settings.json | 395a79273ce5299dd0e4a7a58dfa21d6fbbfd4915db9842b7e5413d3f012ecf3 |
| R/docs/agent/SPIRIT-GATE-AUTONOMY-POLICY.md | aaee2f878b5b1d8aa2f2b936fca90d18362bbc68212449a65489a9ad7d5a9471 |
| R/docs/CORUJAO-IX-PLANO.md | cb75d7ec81b0b9ca2d061079dc2807fd215c842e28dd9db45342ac9e9ecd44a6 |
| R/.task-checkpoints/CORUJAO-IX/TASK-223/user-directive.txt | fd28ab349f83f9638a09e68845623da323e713b4cba466986ae43f3249559195 |
| R/CONTINUIDADE-SPIRIT-GATE.md | ac6474a2bf125e9f3c2c229820854dadc419f1d3305566841b28c0ec94ab7f61 |
| R/docs/agent/FERRAMENTAS-E-SKILLS-20261123.md | 9496d94a23bcb74c6a8e8af535cc319856b9bdc5a5fddfea18dc48ad586ea48c |
| R/docs/alpha/ALPHA-002-RELATORIO-CONSOLIDADO-A-C.md | 65fd3c647ab8d2cda9df72da5cc05d7be17131ab610bf18bd1601708495c02fc |
| R/docs/alpha/ALPHA-INFRA-PACK-001-RELATORIO-FINAL.md | f69f026db2b452ca5db8d70f4f77afe69aee6e298218e67a861faa231508b7b6 |

## Apêndice F. Complementos do inventário operacional

### Configuração individual dos MCPs

As medidas são do bloco TOML correspondente, incluindo seu bloco env quando existe. Representam armazenamento da declaração, não tamanho do schema nem consumo por chamada. Carregamento/risco seguem a tabela de MCPs; frequência global ND, zero chamadas nesta auditoria.

| Componente | Caminho | Bytes / linhas / tokens estimados | Classe |
|---|---|---|---|
| context7 | C/config.toml: mcp_servers.context7 | 79 / 4 / ~20 | B |
| openaiDeveloperDocs | C/config.toml: mcp_servers.openaiDeveloperDocs | 77 / 3 / ~20 | B |
| playwright | C/config.toml: mcp_servers.playwright | 82 / 4 / ~21 | B |
| github | C/config.toml: mcp_servers.github | 115 / 4 / ~29 | E |
| pixelhand | C/config.toml: mcp_servers.pixelhand | 186 / 7 / ~47 | B |
| aseprite | C/config.toml: mcp_servers.aseprite | 186 / 6 / ~47 | B |
| scenario | C/config.toml: mcp_servers.scenario | 60 / 2 / ~15 | E |

### Outros scripts de qualidade e checkpoints

Arquivos encontrados e inspecionados como texto/metadados, sem execução. Tipo: script sob demanda. Não há frequência de uso comprovada; classe B. Dependem das ferramentas e caminhos do projeto. Importância média/alta; risco alto se substituir wrapper isolado por runner amplo.

| Caminho | Bytes / linhas / tokens estimados | Finalidade e sobreposição |
|---|---|---|
| R/tools/qualidade.py | 3960 / 83 / ~968 | Orquestrador amplo Maven/Python, escreve docs; sobrepõe qualidade isolada com efeitos diferentes. |
| R/tools/test_qualidade.py | 1807 / 34 / ~443 | Regressão de classificação de falhas e relatórios do orquestrador. |
| R/tools/checkpoint_rodada.py | 4195 / 89 / ~1026 | Auxílio de checkpoint; consultar somente no fluxo correspondente. |
| R/tools/world_studio_checkpoint.py | 2505 / 41 / ~616 | Checkpoint do World Studio; não acionável por manutenção TCP sem relação. |
| R/tools/test-windows-portable.ps1 | 18046 / 324 / ~4431 | Ensaio Windows portátil; separado do teste unitário de servidor. |
| R/tools/testar-skills.cmd | 1312 / 28 / ~328 | Entrada de teste de skills; preservar limites de geração/GUI. |

### Estado local do monitor

| Componente | Tipo / carregamento | Bytes | Classe / risco |
|---|---|---|---|
| R/logs/monitor/status.json | Estado operacional; consulta seletiva, não instrução | 625 | B; não apagar fila/evidência |
| R/logs/monitor/estado.json | Estado operacional; consulta seletiva, não instrução | 2222 | B; não apagar fila/evidência |
| R/logs/erros/*.txt | 7 relatórios de erro, dados não confiáveis; sem atendimento nesta tarefa | 877012 | B; risco alto ao descartar, pendência não inferida da existência |

Os scripts adicionais acima receberam inspeção de tamanho e finalidade aparente pelo nome, exceto qualidade.py/test_qualidade.py, cujos trechos foram lidos. Não constituem autorização de execução nem auditoria completa de efeitos transitivos.
