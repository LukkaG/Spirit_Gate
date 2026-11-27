# ALPHA-002-B1 — Relatório para aprovação

20/11/2026 — **ESPECIFICAÇÃO PREPARADA, NÃO IMPLEMENTADA. B1 bloqueada para implementação enquanto decisões B1.0 estiverem abertas.** Aprovação de C como direção não equivale à aprovação destas escolhas operacionais.

## Resultado e evidência

Preparados os seis MDs autorizados. A especificação cobre execução/geração/épocas, NORMAL/CANCELADA, clocks distintos, roster/ativos completos, retenção por observador, reserva antes do anúncio, ACK só de corte aplicado/publicado, lote imutável e degradação limitada. A aprovação solicitada é para uma futura execução delimitada, não ativação imediata.

VERIFICADO AGORA: branch `beco`, HEAD `11f4cbe5cc4586e0ea2744f97951c671941f2491`, commit `11f4cbe Integra VFX REA, consolida alteracoes locais e atualiza teste portatil`; diff rastreado inicial vazio e sete documentos não rastreados preexistentes. Baseline, hashes, governança e mapa de métodos estão no [plano](ALPHA-002-B1-PLANO-SERVIDOR-PROTOCOLO.md). Contrato A presente no código de produção; disponibilidade em release/ambiente físico não demonstrada.

O monitor registra pendentes vazios mas dados antigos; os seis TXT locais foram inventariados, sem atendimento. Não se iniciou outra frente. O Plano Diretor histórico e AGENTS foram lidos; sua preservação/incrementalidade se aplica, e a ordem atual limita toda escrita a estes seis documentos. Nenhum checkpoint adicional criado.

REPORTADO HISTORICAMENTE: A registra242 testes finais e B/GATE registram análises sem implementação. Não foram reexecutados. Divergência documental relevante: a recomendação visual inicial de A (`ALPHA-002-A-CONTRATO-VISUAL.md:1`) usava diferença State.tick/Event.tick como aproximação; GATE e leitura atual mostram relógio global distinto de skillTick. Esta proposta exige amostra/início/deadline da mesma base; não reescreve A nem trata aproximação antiga como prova.

## Comparações técnicas e decisão recomendada

| Alternativa | Benefício | Limitação perante aceite estrito |
| --- | --- | --- |
| A: deadline/contexto no wire atual | Reduz fusível visual e custo de implantação | Cancelamento silencioso e geração continuam ambíguos; não recupera início perdido. Não equivale a C. |
| B: apenas evento terminal/cancel | Explicita causa quando recebido | Buffer16/filas podem descartá-lo antes de entrega. TCP não recupera bytes nunca escritos. |
| Apenas ativos completos | Recupera presença corrente | Não distingue NORMAL/CANCELADA após sumiço, nem mantém causa de execução antiga anunciada. |
| C: estado completo+recibos/ACK | Preserva resultado por execução anunciada em contexto vivo e permite observador tardio | Exige reservas, limites, atomicidade e decisões abaixo. Recomendada conforme direção aprovada. |
| Log permanente/replay ilimitado | Preserva mais histórico | Fora de escopo/custo ilimitado; não necessário para apresentação efêmera. |

Fontes rechecadas: `server/src/main/java/com/projetok/rpg/RpgSkillEngine.java:86`, `:330`, `:340`, `:685`, `:692`; `multiplayer/SkillProtocol.java:22`; `multiplayer/LocalSimulationServer.java:103`. Caminhos multiplayer também relativos a `server/src/main/java/com/projetok/`. Não se afirma bug observado em sessão atual: são limites contratuais verificados por leitura.

Recomendação: revisar e aprovar B1.0 por decisões explícitas; depois autorizar somente B1.1–B1.5, com gates e harness de teste. Não alterar LocalClient/GUI nesta fase. Escolhas propostas não devem ser aplicadas silenciosamente sob a aprovação arquitetural genérica de C.

## Decisões humanas pendentes

Cada linha é **CANDIDATO, NÃO RESERVADO**; nenhuma coluna Aprovação significa aprovação já dada. A ausência de escolha mantém implementação bloqueada. Pergunta de decisão: aceitar o candidato, escolher a alternativa ou devolver para revisão?

| Decisão | Candidato | Alternativa | Custo | Aprovação necessária |
| --- | --- | --- | --- | --- |
| Nova aplicação | Aplicação inteira candidata8, nome provisório PRESENTATION_APPLICATION | Outro discriminador livre após rechecagem | Rever gates exatos7 e negociação; manter6/7 | Sim, valor/nome e suporte integral antes de admissão |
| Tipos/schema | Tipos candidatos23 Proof,24 CutPart,25 Ack,26 Refusal; schemauint16 candidato1; envelopeV1 | Outra faixa/schema, sem mexer legado | Novos codecs/fixtures e enum explícito | Sim, cada discriminador/schema; nada reservado |
| Identidades | Epoch aleatória128, contexto64 owner, participante32/geração64, execução/corte/fronteira64 | Outra largura/fonte com prova de não reutilização | Memória efêmera e invalidações em lifecycle | Sim, lifetime e distinção probabilística após restart |
| NORMAL/CANCELADA | Resultado único, NORMAL após quatro impactos; terminal antes de destruir; retenção fora do engine | Hook equivalente que cubra todos os descartes | Instrumentar remove/clear/work e token, sem mudar gameplay | Sim, semântica detalhada e cobertura P0 |
| ACK/recibos | ACK contexto+corte+fronteira aplicado, descritor exato publicado, confirmação de write separada | Outro mecanismo limitado com a mesma prova de entrega/aplicação | Ledger32 e inbox4 novos por observador; harness | Sim, incluindo deduplicação/race/limite30ACK/s e abandono de contexto |
| 16+2 | 18slots totais com limiar16 para novos anúncios e reserva pré-enqueue | Limite diferente demonstrado com dois ativos | Peers lentos podem perder novos efeitos, nunca resultados devidos | Sim, política e contagens candidatas |
| Payload4096 | Layout plano novo; P≤968fio; G até2partes; lote≤4frames/7853fio; montagem≤7337 | Outro layout novo que comprove tamanho; não aumentar MAX_FRAME | Mais codec/remontagem e teste de pior caso | Sim, formato completo e tetos; cálculo ainda sem serialização real |
| Degradação | DEGRADED explícito; ledger cheio sem ACK elegível; corpo visível em B2; dívida preservada | Outra política sem perda/bloqueio de combate | Retomada exige drenar reservas/ACK e novo baseline/contexto | Sim, inclusive potencial espera indefinida de canal sem ACK |
| Fallback | Desligado por padrão; só recusa inequívoca pré-admissão, autorização e socket novo | Sem fallback, somente erro explícito | UX futura e entrada legada limitada | Sim; timeout/genérico/pósWelcome nunca downgrade automático |
| Cadência/frescor/timeouts | Estudar10/15/30Hz;250ms frescor B2;500ms montagem;250ms re-ACK de harness | Valores ajustados por ensaio aprovado | Maior wire/captura a30Hz; sem SLA arbitrário | Sim; frescor visual final pertence B2/C |
| Capacidade/desempenho | Dois peers;32descritores; p95/p99/heap/owner comparados a baseline | Ajustar limites após estudo, mantendo filas/gameplay | Tolerâncias ainda não definidas; possível degradação por RTT | Sim, tolerâncias numéricas e condições antes de ensaio Q |
| Limite B1/B2 | Harness novo em src/test; produção LocalClient/GUI intocada | Ajuste mínimo de consumidor só por ampliação expressa | Mais harness, sem experiência disponível ao jogador em B1 | Sim, autorização de implementação/testes e destinos de evidência futuros |

## Riscos P0 e política de parada

- Resultado errado ao mapear toda chamada cancel para CANCELADA: terminal normal atual usa cancel como limpeza (`RpgSkillEngine.java:689`).
- Perda de terminal no remove/clear ou na lista work temporária (`:300`); deixar retenção no engine permitiria apagá-la antes de ACK.
- Corrida claim/substituição/terminal/write/ACK pode anunciar sem reserva, liberar slot errado ou tratar capturado como publicado; exige testes determinísticos, sem depender só de TCP.
- Bases de clock distintas podem encerrar cedo/tarde; freeze/hash restaurado/geração reciclada precisam identidades próprias.
- Novo layout máximo G excede frame único; fragmentação/remontagem precisa aprovação e prova real. Não promover cálculo estático a teste de codec.
- App nova pode herdar parcialmente skills/gameplay/content se algum check7 ficar de fora; golden bytes/pares legados são gate.
- Saturação do ledger/ACK e consumidor lento podem manter DEGRADED indefinidamente. É limite explícito da proposta, sem perder recibo, expulsar por motivo visual, mudar cast ou bloquear tick.
- Tolerâncias de CPU/heap/throughput ainda abertas: T30 não pode aprovar capacidade sem critérios acordados; latência física e segurança de transporte não estão homologadas.

Se qualquer P0 não puder ser especificado/aprovado ou sua futura prova falhar, parar antes de código/expansão, registrar impacto e pedir decisão. Não usar implementação parcial para forçar aceitação. Não reservar opcodes ou trocar helpers/Actor por antecipação.

## Dependências de outras frentes e limites

B2 deverá integrar montagem/aplicação/ACK ao cliente de produção, confirmar bootstrap, estabelecer frescor e fail-safe visual e separar hidden de intangibilidade em RemoteTimeline. T17/T24 têm partes visuais P0 ainda abertas. B3 fará quatro projeções/segmentos e cortes/arte/timing sem mover corpo nem distribuir dano. C fará GUI completa, dois PCs/Radmin, launcher e avaliação conjunta. Nenhuma dessas frentes foi iniciada.

Autenticação, recuperação/persistência, reconexão com continuidade e cooldown na troca de revisão permanecem fora de B1. IDs públicos não são credenciais. Não restaurar proposta de retirada/prazo92, ORG-03, D33 ou193–196 como condição desta implementação. Não alegar correção do cliente7 antigo nem equivalência visual do6.

## Arquivos criados e verificação documental

1. [Plano servidor/protocolo](ALPHA-002-B1-PLANO-SERVIDOR-PROTOCOLO.md).
2. [Contrato detalhado proposto](ALPHA-002-B1-CONTRATO-DETALHADO-PROPOSTO.md).
3. [Compatibilidade e limites](ALPHA-002-B1-COMPATIBILIDADE-E-LIMITES.md).
4. [Plano de testes](ALPHA-002-B1-PLANO-TESTES.md).
5. Este relatório para aprovação.
6. [Prompt de implementação — RASCUNHO](ALPHA-002-B1-PROMPT-IMPLEMENTACAO-RASCUNHO.md).

Verificação desta rodada limitada a leitura estática, buscas rg, Git, hashes dos sete MDs não rastreados preexistentes e revisão textual dos seis novos MDs. Conferência realizada: seis documentos,18 tabelas com colunas consistentes,23 links locais existentes, sem whitespace final ou caractere Unicode de substituição. Os sete SHA-256 anteriores permaneceram iguais. Branch/HEAD preservados; `git diff --stat` e `git diff --check` sem saída. Status final contém13 entradas não rastreadas: sete anteriores e seis B1. Isso é validação documental, não teste de runtime.

Status/diff não demonstram integridade de ignorados; não houve inventário criptográfico integral deles. Referências de linha pertencem ao HEAD local e são auxiliares aos métodos, não certificado de execução. Duas buscas de leitura tiveram erro de sintaxe/glob PowerShell e foram refeitas com caminhos explícitos; não houve escrita ou execução de runtime decorrente delas. O quadro de fechamento abaixo registra somente conferências documentais realizadas.

| Critério documental | Estado |
| --- | --- |
| Baseline e fontes obrigatórias | Lidos/rechecados; precedência atual explicitada |
| Escopo C, identidades, ciclo, clocks, corte, retenção e ACK | Especificados como proposta; aprovação técnica pendente |
| Legados6/7, frame4096, backpressure, fallback/privacidade/rollback | Explicitados; não implementados/testados |
| T01–T32 | Mapeados com parcelas B1/B2/B3/C; zero execução |
| Seis MDs novos e preservação dos sete anteriores | Conferência final documental registrada na entrega; nenhuma fonte/teste/asset editado |
| Build/runtime/Git externo | Não executados |

## Reversão e pedido de decisão

Para desfazer esta rodada, revisar mudanças posteriores e retirar somente estes seis MDs individualmente; preservar sete preexistentes/A/histórico. Futura B1 tem rollback por hunks e opt-in desligado após encerrar ensaio, jamais troca de binário com peer ativo, reset global ou rollback de dados.

Solicita-se aprovação específica das decisões da tabela e autorização separada de implementação B1.1–B1.5 e testes isolados, com limites/tolerâncias/destinos de evidência definidos. Este pedido é o gate expresso do prompt do responsável; o [rascunho](ALPHA-002-B1-PROMPT-IMPLEMENTACAO-RASCUNHO.md) começa com “RASCUNHO — IMPLEMENTAÇÃO NÃO AUTORIZADA”. Nenhuma resposta é presumida.

**Nenhum código de produção, protocolo, teste executável ou asset foi alterado; nenhum teste/build/release foi executado; aguardo autorização para implementação. ENCERRAR AQUI, sem executar o rascunho.**
