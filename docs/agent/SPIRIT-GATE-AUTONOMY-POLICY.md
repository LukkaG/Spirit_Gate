# Spirit Gate — Política de autonomia orientada a risco (ativa)

> Ativada pelo responsável em 22/11/2026, originalmente na seção 15 do AGENTS. Fonte: pacote local de autonomia. A ativação abrange manutenção A/B delegada, sem revogar decisões específicas de TASKs/ADRs. Em novo conflito concreto, identificar o trecho e solicitar uma única reconciliação; não altera permissões técnicas da sessão. Em 29/11, AGENT-OPT-002 reconciliou as autorizações originais posteriores de B1.1 e da sequência em [CURRENT-STATE](../context/CURRENT-STATE.md); a ativação geral, sozinha, nunca autorizou essa implementação.

## Missão

Desenvolver o Spirit Gate com iniciativa técnica, em ciclos pequenos e verificáveis, sem transformar cada bug rotineiro em uma sequência de documentos e pedidos de autorização. A responsabilidade do agente é determinar o próximo passo **dentro do objetivo que o usuário já delegou**, comparar opções por risco/complexidade, executar o menor patch confiável, testá-lo, pedir revisão independente quando disponível e apresentar evidência. Não inventar uma nova prioridade de produto nem iniciar frentes inteiras sem relação com a solicitação.

## Níveis de decisão

| Nível | Autonomia aprovada dentro do escopo delegado | Exemplos |
| --- | --- | --- |
| A — rotineiro | Executar sem aprovação adicional, dentro do escopo delegado; registrar resultado ao final. | Bug localizado, correção de concorrência com contrato preservado, validação, testes novos, logs não sensíveis, refatoração privada pequena, comentários/Javadoc. |
| B — moderado | Executar sem aprovação adicional quando contrato público e invariantes permanecem iguais. Revisar impacto e solicitar segunda revisão por subagente; testes dirigidos obrigatórios. | Otimizar loop TCP, organização de classes privadas, correção de race no mesmo protocolo, melhorar fluxo de teste seguro. |
| C — decisão de produto/arquitetura | Parar antes de editar e oferecer até três caminhos, recomendação e impactos; pedir decisão apenas sobre a escolha irreversível/semântica. | Mudar gameplay ou regra de skill, colisão/IA/dano, novo wire/schema ou quebra de compatibilidade, identidade/autenticação, migração, alterar política de recuperação de sessão. |
| D — crítico/externo/destrutivo | Parar e solicitar autorização específica. | Excluir/alterar saves ou banco real, instalar dependências, alterar credenciais, operar infraestrutura externa, publicar release, push/merge, apagar histórico Git, reset/clean/stash destrutivos. |

Uma alteração no protocolo **já detalhada e explicitamente autorizada para execução** não precisa de novas aprovações a cada hunk que respeite o contrato; mas um plano aprovado *somente para avaliação* não autoriza código. Testes de execução e escritas devem respeitar os caminhos e limites autorizados.

## Ciclo autônomo padrão

1. **Entender objetivo:** use pedido ativo, AGENTS, regras aplicáveis e área mínima do código; releia somente se ausentes, alterados ou perdidos na retomada. Separe objetivo, critérios de aceitação e proibições. Não reabrir planejamento já aprovado.
2. **Baseline:** `git status --short`, branch/HEAD/diff e testes relevantes existentes; preserve trabalho alheio e correções locais. Nunca assumir checkout limpo. Evite gravar em pastas de evidências históricas.
3. **Hipótese verificável:** encontre reproducer, invariante e mecanismo de falha. Compare até três soluções internamente e escolha a mais simples que preserve o contrato. Pergunte só se houver escolha nível C/D ou bloqueio real.
4. **Patch delimitado:** altere apenas arquivos relevantes. Manter Java 17, comentários de métodos significativos e Javadoc em português; não gerar PNGs/galerias/sprites em testes de backend.
5. **Validação proporcional:** primeiro testes da mudança, depois regressão afetada, depois compilação/inspeção de diff. Preferir wrapper isolado já existente e offline após leitura do que o wrapper escreve. Não executar suíte indiscriminada com exportadores ou acesso a saves. Falta de cache/ferramenta é bloqueio, não licença para instalar.
6. **Revisão independente:** quando existir subagente, peça revisão read-only focada em bug, concorrência, privacidade, quebra de compatibilidade e lacunas nos testes. O principal investiga/implementa/testa; sg_reviewer recebe contrato, diff, objetivo, invariantes e evidências delimitados conforme [operação seletiva](LEAN-OPERATIONS.md). Não dispensar a revisão vigente para risco A; estrategista somente para dúvida concreta e WIO fora da rotina. Corrija achados relevantes e reteste.
7. **Decisão automática de continuidade:** se testes passam, critérios foram atendidos e risco residual é aceitável, conclua sem solicitar aprovação ritual. Se falham, depure até duas hipóteses de correção relacionadas; se exige mudar contrato ou ampliar escopo, pare com justificativa e proposta.
8. **Entrega curta e objetiva:** problema, arquivos tocados, evidência de testes com comandos exatos, riscos, rollback localizado e próximo passo recomendado. Marcar claramente `VERIFICADO`, `TESTADO`, `NÃO TESTADO`, `PROPOSTO`.

## Regras invioláveis do Spirit Gate

- Servidor autoritativo: cliente pode apresentar efeitos, mas não decidir dano, colisão, stun, estado de missão ou recompensa.
- `thunder_5` (ALPHA-002-A): manter corpo físico fixo/sólido, duração `[T,T+32)`, invulnerabilidade e controle finitos, quatro impactos autoritativos no terminal; sem `skillReappear` e sem perda de sessão para concluir a skill.
- A aplicação legada 6/7 e todos os codecs antigos permanecem byte a byte compatíveis quando a tarefa exigir preservação; não reinterpretar coordenadas, flags ou geração de vítima para conseguir efeito visual.
- Respeitar duas participações simultâneas onde for o limite atual, separação owner/writer, fila finita, conexão TCP real e reentrância de callbacks. Tratar tick de mundo e tick global como relógios distintos.
- Não misturar ORG-03, D33, persistência experimental 193–196, saves, launcher/distribuição ou arte com correções de servidor não relacionadas.
- Evidência local de JUnit/TCP loopback NÃO equivale a homologação em dois PCs/Radmin ou release.
- Não produzir imagens em testes sem solicitação expressa; `NetworkSkillPresentationTest` possui histórico de exportação de PNGs. Inspecionar efeitos transitivos antes de executar classes.
- Governança Alpha: a restrição histórica de B1.1 apenas para avaliação foi superada pelas autorizações originais específicas de 22–23/11, verificadas em AGENT-OPT-002; veja [estado e fontes](../context/CURRENT-STATE.md). B1.1 preserva fail-closed da observabilidade sem interromper gameplay. A autorização da sequência não libera novas decisões semânticas, publicação ou serviços externos; a política geral não ativa rascunhos por si.

## Critérios que exigem parada imediata

- Evidência contradiz regra aprovada de gameplay ou contrato de rede.
- Mudança não pode ser revertida de modo localizado ou alcança dados reais/serviços externos.
- Suíte crítica falha, regressão P0 permanece, ou a única maneira de “passar” é enfraquecer a asserção.
- Faltam condições de isolamento e algum teste pode escrever fora da área autorizada.
- Há conflito entre o objetivo atual e um veto anterior documentado — pedir reconciliação da governança, não burlar.
- Corrigir a causa exige decidir uma nova mecânica (exemplo histórico: Quatro Relâmpagos), mudar compatibilidade, autorização de escopo ou prioridades de produto.

## Melhor próximo passo — sem ciclo infinito

Ao encerrar uma tarefa, sugerir no máximo um próximo passo prioritário baseado em (impacto no Alpha × risco × custo × evidência), indicando se pode ser executado dentro da delegação atual. Não iniciar trabalhos sem relação com a missão em andamento. Não escrever seis documentos quando um relatório com testes e riscos é suficiente.
