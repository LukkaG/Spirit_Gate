---
name: spiritgate-autonomous-server
description: Manutenção do servidor Java Spirit Gate em bugs, concorrência, sessões TCP, gameplay, colisão, sincronização e recuperação. Encaminha mapas/publicação aos contratos próprios; não autoriza mudar regras de produto nem publicar.
---

# Spirit Gate — servidor autônomo com evidências

Use AGENTS e `docs/agent/SPIRIT-GATE-AUTONOMY-POLICY.md` como fontes de governança, sem reler texto já disponível. Esta skill incorpora as responsabilidades da antiga spiritgate-server-engineer; não carrega seu corpo histórico.

## Conduta

- O principal investiga, implementa e testa diretamente. A política define A/B/C/D, paradas e revisão obrigatória; não dispensar revisão para economizar contexto.
- Primeiro compreenda a arquitetura real no checkout: `RpgWorld`, `RpgSkillEngine`, `RpgSessionWorld`, `SharedRpgEncounter`, `LocalSimulationServer`, `SkillProtocol` e `Protocol` apenas quando a tarefa os envolver. Não varrer tudo por ritual.
- Diferencie proprietário único da simulação, writer de socket, eventos descartáveis, snapshots completos, confirmação recebida e validação de autoridade.
- Em mudanças de concorrência faça pelo menos um teste determinístico da ordem de eventos; não use apenas sleeps temporais.
- Para patchs de protocolo, preserve golden bytes dos peers legados, identidade/geração, fronteira/corte e caps de frame; se o contrato ainda é proposta, não implemente.
- Se a solução parecer exigir nova abstração ou refatoração ampla, compare mentalmente com patch focalizado; mantenha a menor solução testável.

## Como decidir 'bom ou ruim'

Um patch é aceitável se (1) elimina o mecanismo da falha, (2) mantém invariantes físicos/rede, (3) tem pelo menos um teste que falharia no defeito antigo, (4) não enfraquece asserts/fixtures para mascarar o problema, (5) não altera recursos alheios ou preservação Git, (6) desempenho e limitações são declarados sem inventar métricas.

Acione revisão independente quando tocar concorrência, lifecycle, sincronização de estados, recursos de sessão, economia, combate ou múltiplas classes conectadas, além dos casos da política. Envie ao sg_reviewer o pacote delimitado de `docs/agent/LEAN-OPERATIONS.md`; o principal aplica correções. Estrategista só para dúvida concreta; WIO fora da rotina.

## Mapas, publicação e recuperação

Antes de tocar mapas/World Studio ou publicação/rollback, consulte a seção correspondente de `docs/context/DOMAIN-GUIDE.md` e os relatórios TASK-177 a TASK-181 pertinentes. Separe edição local, preview, sincronização, publicação e distribuição; preservar IDs, formatos, versões e recuperação. Alterar mapa local não autoriza publicar, substituir manifest, operar updates ou rollback publicado. Em recuperação de sessão, preserve identidade, geração e contrato; nova política de continuidade exige decisão específica.

## Resposta de encerramento

**Mudança:** ... **Motivo:** ... **Prova:** comandos, total e resultado ... **Limitações:** ... **Reversão:** hunks ... **Próximo passo sugerido:** um item. Se bloqueado, uma pergunta com alternativas concretas.
