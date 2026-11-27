# ALPHA-002-B1.5: calibração e bloqueio de agenda

Data: 23/11/2026. Branch `beco`, HEAD `11f4cbe`, alterações locais
preservadas. Estado: **limiar proposto não atendido; aceite quantitativo e campanha T30 integral pendentes**.

## Autorização e resultado

O usuário autorizou expressamente continuar todos os B. B1.5, B2 e B3
continuam autorizadas; não é necessária outra confirmação para executar
suas subetapas compatíveis. A autorização não transforma medições
incompletas em homologação.

Foi preparado um harness isolado e executada a primeira calibração de
agenda. A referência anterior à B1.4 excedeu o limite de lag p99 de 3,33 ms
proposto na seção 5 do adendo B1. O mesmo comportamento apareceu num executor vazio,
sem mundo, sockets ou clientes. Não há comparação de desempenho com o
candidato concluída, nem evidência para atribuir a falha à B1.4.

Os 292 arquivos Java de produção foram comparados com a cópia da rodada
final B1.4: nenhuma diferença. Nenhum cliente, renderer, asset, save,
persistência ou configuração de produção foi alterado nesta etapa.

## Arquivos e método

Arquivos novos:

- `server/src/test/java/com/projetok/multiplayer/PresentationLoadProbe.java`:
  até 120.000 amostras primitivas, janela integral delimitada, quantis
  nearest-rank e sinalização de overflow/deadline inválido.
- `server/src/test/java/com/projetok/multiplayer/PresentationCalibration.java`:
  TCP N/N com dois personagens, bootstrap real, comandos de movimentação
  e tentativas de cast sem alterar cooldown/energia; controle adicional do
  mesmo agendador sem jogo ou sockets.
- `tools/server_quality/run_presentation_calibration.py`: prepara cópias
  independentes e instrumentadas; compila com JDK existente, registra
  comandos, hashes e resultados, sem instalar dependências.

Sondas são injetadas somente nas cópias de ensaio. O runtime original não
depende delas. Início/fim abrangem comandos, step, captura e oferta de
snapshots do owner. O lag usa `-ScheduledFuture.getDelay(NANOSECONDS)`
dentro da invocação corrente, antes da atualização para o próximo prazo.
Leitura dos arrays ocorre após encerramento do executor e awaitTermination.

Cada processo usa Java Temurin 17.0.20.1, G1, heap inicial/máximo de 256 MiB,
modo headless, 10 s de aquecimento e 60 s medidos a 30 Hz. Homes/logs ficam
na cópia isolada. A calibração TCP mantém dois peers normais e valida
progresso do mundo, conexão dos leitores e atualidade dos snapshots.
As contagens dos clientes abrangem também o aquecimento; os quantis
abrangem somente os 60 s medidos. Servidor e consumidores compartilham JVM.

A referência é a B1.3 preservada antes da B1.4, não um baseline anterior
a toda a B1. As sete fontes anteriores restauradas e todas as fontes
compartilhadas foram verificadas pelos hashes históricos antes da segunda
calibração. A ordem prevista alterna referência7, candidato desligado7 e
candidato opt-in8 em JVMs separadas. Um gate não atendido interrompe a
sequência; por isso o candidato ainda não foi medido.

## Resultados executados

Evidências sob `.task-checkpoints/ALPHA-002-B15-20261123/`:

| Rodada | Carga | Amostras | Tick/tarefa p99 | Lag p99 | Resultado |
| --- | --- | --- | --- | --- | --- |
| `calibration-01` | Referência B1.3, aplicação 7, N/N | 1.800 | 0,5897 ms | 17,4034 ms | Gate não atendido; âncora conservadora anterior à chamada do agendador. |
| `calibration-02` | Mesma referência, deadline real do future | 1.800 | 0,5774 ms | 15,5408 ms | Gate não atendido. |
| `scheduler-control-01` | Executor vazio, sem jogo/socket | 1.800 | 0,0093 ms | 15,0703 ms | Gate não atendido. |
| `scheduler-highres-01` | Executor vazio, flag JVM de alta resolução | 1.800 | 0,0159 ms | 15,0754 ms | Gate não atendido. |

Nenhuma rodada teve overflow, e as três rodadas com deadline real não
tiveram deadline inválido. Nenhuma registrou três ciclos consecutivos com
lag superior a 33,33 ms. O limite de custo do tick foi atendido na
referência; o limite de lag não foi. Não somar essas rodadas como amostra
de uma célula aprovada ou como repetições completas da matriz.

Comandos executados:

```powershell
python -B tools/server_quality/run_presentation_calibration.py --repetitions 3 --output .task-checkpoints/ALPHA-002-B15-20261123/calibration-01
python -B tools/server_quality/run_presentation_calibration.py --repetitions 3 --output .task-checkpoints/ALPHA-002-B15-20261123/calibration-02
python -B tools/server_quality/run_presentation_calibration.py --scheduler-only --repetitions 1 --output .task-checkpoints/ALPHA-002-B15-20261123/scheduler-control-01
python -B tools/server_quality/run_presentation_calibration.py --scheduler-only --high-resolution-timer --repetitions 1 --output .task-checkpoints/ALPHA-002-B15-20261123/scheduler-highres-01
```

Os JSONs/logs são preservados. As rodadas encerraram após o primeiro gate
não atendido, apesar de `--repetitions 3`. A versão inicial do runner
retornava zero com estado `GATE_NOT_MET`; esse retorno não foi tratado como
aceite. O runner foi corrigido para retornar 2 nessa situação e registrar
`PROCESS_FAILED` para falhas do processo. Não sobrescreve evidência anterior.

`-XX:+ForceTimeHighResolution` foi conferida entre as flags do JDK local
e usada apenas no processo de controle. O tratamento dessa opção pode ser
consultado no [código Windows do OpenJDK 17u](https://github.com/openjdk/jdk17u/blob/master/src/hotspot/os/windows/os_windows.cpp).
A rodada não demonstrou melhora suficiente e nenhuma flag foi aplicada
ao servidor de produção, launcher, ambiente global ou inicialização do usuário.

A revisão WIO somente leitura retornou KEEP para a calibração restrita.
O revisor conferiu também o código do executor no src.zip do JDK local:
o próximo deadline é atualizado após o retorno do Runnable. O custo de
consulta da sonda acrescenta pequeno viés positivo comum às variantes.
Python foi validado por parsing sem gerar cache; ambas as árvores Java
instrumentadas compilaram. `git diff --check` passou. Nenhum resultado novo
foi somado aos 408 testes funcionais da entrega B1.4.

## Diagnóstico, pendências e continuidade

O controle vazio reproduz lag próximo ao observado com o jogo, enquanto
o custo da tarefa permanece muito menor que o período. Isso aponta para
o agendamento deste ambiente/JVM; não identifica sozinho a causa exata no
Windows nem demonstra regressão do engine. Trocar o deadline de referência
da sonda eliminou parte do viés inicial, sem resolver a violação do gate.

Não foram executadas a matriz 10/15/30 Hz N/N, N/L, N/P, L/L, P/P e N/R,
as três repetições completas, os soaks críticos, o orçamento de memória
alcançável nem os 100 ciclos de teardown. Captura, codec puro, write,
saturação física e heap pós-GC ainda precisam da instrumentação e campanha
específicas. A janela antiga de 256 amostras não substitui essas medições.

B2 e B3 permanecem autorizadas para desenvolvimento isolado e desativado
por padrão. A revisão da governança confirmou que a seção 5 rotula esses
limiares como PROPOSTOS; não foi demonstrada regressão P0 ou falha de suíte
crítica que impeça desenvolver o consumidor. O aceite quantitativo B1.5
continua pendente, assim como a escolha final de perfil/cadência. Não foi
alterado o limiar proposto nem declarada homologação por comparação incompleta.
A campanha deve qualificar a agenda e comparar referência/candidato de
forma equivalente. Não foi modificada a arquitetura do agendador.

Reversão: remover apenas os três arquivos de harness acima e este relatório,
após conferir alterações posteriores. Não há hunk de runtime para reverter.
Preservar evidências, B1.1–B1.4 e demais trabalho local; sem reset/clean,
commit, push ou publicação.
