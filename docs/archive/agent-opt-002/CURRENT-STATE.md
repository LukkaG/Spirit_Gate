# Estado de referência do Spirit Gate

Verificado em 29/11/2026, branch `beco`, HEAD `a10335e0`. É índice de fontes, não autorização para retomar implementação. Revalidar Git ao iniciar tarefa.

## Baseline e experimento

- Java 17, módulo Maven `server/pom.xml`, Swing/Java2D e sockets TCP do JDK no código atual. `Protocol.VERSION=1` é versão do envelope; aplicações 6 (gameplay) e 7 (skills) são contratos legados. A referência histórica a multiplayer V6 não descreve todo o protocolo atual.
- `PresentationProtocol.APPLICATION=8`, schema 1: extensão experimental de apresentação. Os construtores comuns de `RpgSessionWorld` deixam o opt-in desligado. Existir implementação/codec não comprova ativação, distribuição ou homologação.
- A–C e B1.1–B1.5 têm entregas locais registradas em [consolidado A–C](../../alpha/ALPHA-002-RELATORIO-CONSOLIDADO-A-C.md). Não somar resultados históricos a testes novos.
- Ensaio remoto/abertura da Alpha continuam pendentes conforme [checkpoint de infraestrutura](../../alpha/ALPHA-INFRA-PACK-001-RELATORIO-FINAL.md): aceite integral B1.5, memória/GC/teardown, políticas privadas, dois PCs, decisões de identidade/progresso/conteúdo e launcher limpo. Testes locais/WSL não substituem homologação física.

## Reconciliação das autorizações

As ordens originais foram localizadas no rollout `01a205f4-5a3b-7741-a120-0a335282db03`, mensagens do usuário nas linhas 124, 233 e 423. Extratos literais, timestamps UTC e hashes foram preservados em `.task-checkpoints/AGENT-OPT-002/authorizations.json` (cópia local ausente neste checkout).

Em 22/11, às 23:38 e 23:44 (UTC−3), o responsável autorizou continuar B1.1 e sua política **FAIL-CLOSED DA OBSERVABILIDADE, SEM INTERROMPER O GAMEPLAY**. Receptor síncrono/opcional/desativado por padrão; falha de RuntimeException restrita à notificação, diagnóstico finito, transições/limpeza idempotentes e combate preservado. Sem retries, filas, persistência, reconexão, reativação automática ou captura indiscriminada de falhas fatais. Requisitos detalhados e prova: [execução B1.1](../../alpha/ALPHA-002-B1-1-EXECUCAO.md).

Em 23/11, às 00:21 (UTC−3), a ordem foi: “pode iniciar b1.2 e subconsequentemente todas as outras”. Isso supera a proibição de iniciar a sequência apenas pela política geral; não transforma essa ordem em licença para novas decisões semânticas, serviços externos, instalação, publicação ou expansão fora dos contratos aprovados. Consultar contrato e autorização específica da frente atingida.

O veto geral de B1.1 somente para avaliação é histórico e foi superado nesse escopo. Permanecem proteção de ORG-03/D33, saves, persistência experimental, assets e launcher contra alterações por consequência. Contratos/ADRs específicos e gates pendentes continuam aplicáveis.
