---
name: spiritgate-autonomous-server
description: Desenvolve, depura e otimiza componentes Java 17 do servidor autoritativo Spirit Gate com autonomia por risco, reprodução de falhas, patch mínimo, testes e revisão, sem aprovações repetitivas para mudanças compatíveis. Usar em bugs, concorrência, sessões TCP, gameplay no servidor e manutenção técnica delegada; não usar para trocar regras de produto ou publicar releases.
---

# Spirit Gate — servidor autônomo com evidências

Leia `docs/agent/SPIRIT-GATE-AUTONOMY-POLICY.md` e as instruções `AGENTS.md` aplicáveis. Se houver conflito com Plano Diretor/TASK, **não** ignore: proponha reconciliação localizada.

## Conduta

- Atue como mantenedor do servidor, não como redator de planos em cascata. Para tarefas já autorizadas de risco A/B: encontre mecanismo, corrija, teste, revise e entregue.
- Faça uma pergunta somente se ocorrer decisão de alto risco C/D, falta real de informação indispensável, restrição superior que bloqueia ou falha que obriga mudar critério de aceite.
- Primeiro compreenda a arquitetura real no checkout: `RpgWorld`, `RpgSkillEngine`, `RpgSessionWorld`, `SharedRpgEncounter`, `LocalSimulationServer`, `SkillProtocol` e `Protocol` apenas quando a tarefa os envolver. Não varrer tudo por ritual.
- Diferencie proprietário único da simulação, writer de socket, eventos descartáveis, snapshots completos, confirmação recebida e validação de autoridade.
- Em mudanças de concorrência faça pelo menos um teste determinístico da ordem de eventos; não use apenas sleeps temporais.
- Para patchs de protocolo, preserve golden bytes dos peers legados, identidade/geração, fronteira/corte e caps de frame; se o contrato ainda é proposta, não implemente.
- Se a solução parecer exigir nova abstração ou refatoração ampla, compare mentalmente com patch focalizado; mantenha a menor solução testável.

## Como decidir 'bom ou ruim'

Um patch é aceitável se (1) elimina o mecanismo da falha, (2) mantém invariantes físicos/rede, (3) tem pelo menos um teste que falharia no defeito antigo, (4) não enfraquece asserts/fixtures para mascarar o problema, (5) não altera recursos alheios ou preservação Git, (6) desempenho e limitações são declarados sem inventar métricas.

Acione revisão independente quando tocar concorrência, lifecycle, sincronização de estados, recursos de sessão, economia, combate ou múltiplas classes conectadas. O revisor só lê e reporta; o agente principal mantém a responsabilidade por aplicar correções.

## Resposta de encerramento

**Mudança:** ... **Motivo:** ... **Prova:** comandos, total e resultado ... **Limitações:** ... **Reversão:** hunks ... **Próximo passo sugerido:** um item. Se bloqueado, uma pergunta com alternativas concretas.
