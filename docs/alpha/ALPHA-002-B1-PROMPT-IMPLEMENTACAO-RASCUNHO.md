# RASCUNHO — IMPLEMENTAÇÃO NÃO AUTORIZADA

ALPHA-002-B1 — servidor/protocolo de Quatro Relâmpagos. Preparado em20/11/2026. **NÃO EXECUTAR NESTA RODADA.** Este texto não é instrução ativa: só pode ser ativado por nova autorização explícita do responsável, identificando decisões aprovadas e escopo. C foi aprovada como direção arquitetural, não como aprovação de números/políticas aqui candidatos.

## Condições de ativação futura

O responsável deve aprovar ou substituir todas as decisões P0 do [relatório](ALPHA-002-B1-RELATORIO-PARA-APROVACAO.md), incluindo discriminadores/schema, identidades, formato4096/remontagem, terminal único, slots16+2, ledger32, ACK/inbox/rates, degradação/retomada, fallback e critérios de capacidade. Registrar escolhas, tolerâncias de desempenho, timeouts, destinos de logs/evidências e se as etapas B1.1–B1.5 estão autorizadas integralmente ou por gate. Sem aprovação completa de entrada B1.0, limitar-se a registrar bloqueios; não editar código nem rodar testes.

Os números8/23–26/schema1 e todos os limites novos são **CANDIDATOS, NÃO RESERVADOS**. Fazer nova busca de colisões no checkout antes de propor sua reserva. Não converter o texto deste arquivo em autorização implícita. Se o pedido futuro aprovar só parte, executar só essa parte.

## Reconhecimento obrigatório após ativação

Ler AGENTS/Plano Diretor real e os seis B1, quatro GATE e documentos A/B relacionados. Revalidar branch/HEAD/status/diff, nomes/métodos, logs/monitor e alterações preexistentes. Baseline de preparação foi `beco`, HEAD `11f4cbe5cc4586e0ea2744f97951c671941f2491`; não presumir que continua igual, não trocar branch nem descartar trabalho.

Aplicar skill spiritgate-server-engineer. Antes de escrever, explicar mudanças concretas/arquivos reais e preservar A. Se for necessário checkpoint fora dos caminhos aprovados, registrar seu mínimo e obter autorização expressa de escrita; não ampliar escopo automaticamente. Nenhum comando Maven/teste é autorizado só por ler este rascunho.

## Escopo técnico B1 quando autorizado

1. B1.0: registrar decisões fechadas e critérios de gate antes de código. Rever [contrato](ALPHA-002-B1-CONTRATO-DETALHADO-PROPOSTO.md), [wire/limites](ALPHA-002-B1-COMPATIBILIDADE-E-LIMITES.md) e [plano](ALPHA-002-B1-PLANO-SERVIDOR-PROTOCOLO.md).
2. B1.1: instrumentar execução/token e resultado único do engine sem mudar mecânica. NORMAL somente depois do laço dos quatro impactos, antes da limpeza; CANCELADA por invalidação real antes de apagar. Cobrir pending/work/remove/clear e token antigo sem tocar novo. Reter dívida fora do engine, sem log permanente.
3. B1.2: identidade/geração/contexto no owner; transições, roster e G/K/P capturados imutáveis após lifecycle/pós-step. Preservar mundo→encontro→engine, clocks de mundo separados do global, freeze e revisão retornando ao mesmo hash. Default opt-in sem suporte em SessionSimulation; preservar Coop.
4. B1.3: implementar somente app/tipos/schema aprovados, com golden bytes6/7 prévios. Novo layout explicitamente negociado; body≤4096, atores≤8, montagem limitada completa sem truncamento. Rever todos os checks7 para herança explícita, não comparação numérica. Hello/Welcome/envelope antigo mantidos.
5. B1.4: lote inteiro owner→writer, outgoing1+inFlight1, reservas antes de exposição e publicado só após write/flush completo. ACK separado da fila de combate e da sequência de comandos, validação exata por contexto/corte/descritor. Tratar corrida ACK/conclusão de write, substituição antes de envio, slots/ledger cheios, degradação explícita e recuperação só após drenagem/baseline.
6. B1.5: executar somente seleção autorizada de testes unitários/TCP loopback e capacidade em cópia isolada; registrar comandos/config/HEAD/XML/logs, resultados sem dupla soma e limitações. Parar diante de regressão P0. A aprovação de servidor/protocolo não homologa GUI/físico.

Arquivos de produção candidatos, a confirmar: RpgSkillEngine, consulta mínima RpgWorld, RpgSessionWorld, SessionSimulation, Protocol, codec novo dedicado, LocalSimulationServer e hooks mínimos de contexto em RevisionCoordinator se indispensáveis. SkillProtocol legado preservado. Não criar segunda arquitetura de sessão nem abstrações sem benefício demonstrado. Comentários/Javadoc Java úteis em português nas classes/métodos novos ou substancialmente modificados.

## Provas e isolamento

Seguir [T01–T32](ALPHA-002-B1-PLANO-TESTES.md). Criar somente classes novas de teste que o escopo autorizado comportar; nomes e fixtures candidatos ainda não existem. Harness novo em src/test prova negociação/content/proof/remontagem/aplicação/ACK e até dois peers. Não integrar LocalClient/GUI de produção para provar o wire. Se consumidor mínimo for indispensável, parar e solicitar ampliação específica com alternativa do harness.

Confirmar Java17/cache offline e revisar wrapper tools/server_quality/run_quality.py e POM antes de usar. Homes/logs/docs/saves sintéticos e outputs separados; sem acesso a bancos ou dados pessoais. Seleção por leitura dos efeitos, sem --mode all, galerias ou NetworkSkillPresentationTest exportador. Timeouts finitos, latches para concorrência, fronteiras determinísticas e métricas comparadas ao baseline. Não afirmar teste executado sem artefato/comando/resultado.

Não executar testes193–196, ORG-03, D33, exportadores de imagens ou laboratórios de recuperação/retirada por associação de nomes. Não instalar dependências automaticamente. Se faltar ferramenta/cache ou tolerância de capacidade, registrar bloqueio e aguardar decisão.

## Invariantes e proibições após eventual ativação

Corpo sólido/fixo; imunidade e controle só `[T,T+32)`; seleção/LOS/tangência/dano/ledger/energia40/cooldown270/XP e quatro impactos terminais preservados. Sem skillReappear para thunder_5, sem retirada de peer/prazo92/recuperaçãoB. Cancelamento/ACK e IDs públicos são apresentação, não autenticação, save ou prova de posse. Nenhuma perda silenciosa de recibo, fila de combate sacrificada, espera/I/O no owner ou cast cancelado por pressão visual.

Não alterar Actor, codecs/semântica6/7, capacidade dois, outras39skills, offline/Coop, persistência, saves, launcher ou publicação. Não implementar LocalClient/NetworkSkillPresentation/RemoteTimeline/EchoRenderer, ocultação, dashes, sprites ou minimapa. B2/B3/C exigem autorização própria; nenhuma etapa automática ao fim desta B1.

Sem commit/push/tag/release/updates, reset/clean/stash/checkout ou descarte alheio. Rollback só após encerrar ensaio/peers, por hunks B1, preservando A e formatos antigos; nada de troca de binário em socket ativo ou rollback de dados.

## Entrega e regra de parada

Entregar objetivo/resultado, arquivos/diffs, testes realmente executados e evidências, compatibilidade/invariantes, limites P0/P1, rollback e próximo passo proposto. Diferenciar injeção controlada em fixture de gatilho real e TCP loopback de duas máquinas. Deixar B2/B3/C e GUI/Radmin/launcher explicitamente pendentes.

**PARAR antes de B2. Nesta rodada documental, PARAR antes de qualquer etapa de implementação: este rascunho NÃO ESTÁ ATIVADO.**
