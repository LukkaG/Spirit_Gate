# ALPHA-002-B2/B3: consumidor e projeções opt-in

Data: 24/11/2026. Autorização explícita do usuário para continuar todos os B.

## Implementação local

`PresentationConsumer.java` reconcilia cortes completos em um único owner,
com identidade de execução/geração/contexto, terminais idempotentes, frescor
de 250 ms pelo recebimento original e restauração conservadora do corpo.
Duplicatas não renovam frescor. Prazo visual não inventa NORMAL/CANCELADA.

`LocalClient.java` oferece `presentationGame(...)`, exclusivamente opt-in.
Negocia Proof e aplicação 8 sem fallback automático. Reader remonta; EDT
adota G/K/P antes do ACK. O mailbox preserva o último elegível durante
pressão; ACK usa slot separado e intervalo mínimo de 34 ms. Um cabeçalho
aceito de contexto maior invalida a máscara anterior antes do baseline
completo. Repaint e aplicação respeitam esse fence.

`LightningProjectionRenderer.java` desenha somente a fase atual entre quatro
segmentos de oito ticks. Usa centro separado do ator, raio configurado,
até quatro ecos por participante e oito no total. Não reexecuta fases
perdidas. Movimento reduzido usa desenho estático, sem ecos móveis.
Reaproveita corpo/cosméticos em cache pelo EchoRenderer; não altera assets.

`RpgNetworkClientLauncher.java` integra aplicação na EDT e desenho apenas
para aplicação 8. Ocultação preserva nome/modelo/minimapa e não participa
do predicado de intangibilidade do RemoteTimeline. Defaults legados seguem
nas aplicações anteriores; nenhum rollout ou opção de produção foi ativado.

## Evidências

Novos testes: `PresentationConsumerTest`, `PresentationClientTest` e
`LightningProjectionRendererTest`: respectivamente 19, 4 e 14 casos.
Incluem relógio determinístico, codec real, TCP/EDT, pressão sem aplicação,
troca de contexto fragmentada com barreiras, resultados exatos, geometria,
movimento reduzido e isolamento Graphics2D. Imagens de teste ficam apenas
em memória, sem exportação.

Rodada `b23-final-01`: 445 testes, zero falhas/erros/ignorados. A revisão
posterior acrescentou verificação de aplicação durante o baseline parcial;
a rodada final está em `.task-checkpoints/ALPHA-002-B2-20261123/b23-final-03/`.
Resultado final: **454 testes, zero falhas, zero erros e zero ignorados**.
Seu `summary.json` e XMLs incluem regressões adicionais de SnapshotRefresh
e RemoteTimeline.

Os 18 goldens 6/7 foram serializados em `b23-final-01/legacy-6-7.hex`.
Revisão independente encontrou o fence inicialmente ausente; corrigido e
testado. Revisão final não encontrou P0/P1; revisão WIO retornou KEEP.
PMD nos quatro arquivos de produção: 99 alertas, zero erros de análise ou
configuração, em `pmd-b23.xml`. Não foi declarado lint limpo. Alertas de
mapas restritos ao owner, identidade de thread e nomes foram inspecionados;
não houve supressão geral ou refatoração alheia. `git diff --check` passou.

## Limitações e reversão

B1.5/T30 permanece sem aceite quantitativo integral, conforme relatório
próprio: a referência e o executor vazio excedem o limiar de agenda
historicamente proposto. Isso não foi apresentado como regressão do candidato.
Campanha completa, heap e soaks continuam pendentes.

Estes testes não homologam aparência com assets reais, conforto visual,
foco/redimensionamento, duas máquinas/Radmin ou launcher nativo. Nenhuma
publicação, persistência, save, dano, energia ou cooldown foi alterado.

Reversão localizada: conferir as cópias anteriores em
`.task-checkpoints/ALPHA-002-B2-20261123/before/`, retirar os hunks B2/B3 de
LocalClient/launcher e os dois novos componentes com seus testes. Preservar
B1, evidências e alterações posteriores; não usar reset/clean global.
