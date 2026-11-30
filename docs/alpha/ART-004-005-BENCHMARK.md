# ART-004/005 — Benchmark do dock

A é a HUD programática padrão. B é a ART-003.3 com preview e os três PNGs de janelas. C é o novo dock dentro do mesmo preview, usando fallback nos 14 caminhos novos. A revisão dos PNGs reais e a comparação artística completa permanecem pendentes.

## Pintura em janela Swing local

JDK 24 com classes compiladas para Java 17. Aplicação 7, sessão TCP local, mesma seleção de personagem e cenário, janela solicitada de 1000 × 650, desktop reportado de 1280 × 720 com 144 DPI e transformação de 1,5×. A sonda mede o tempo de `RepaintManager.paintDirtyRegions` quando o viewport está sujo, incluindo os outros componentes pintados naquela passagem. O ensaio aqueceu a sessão por pelo menos 20 ticks após o primeiro estado e aguardou 550 ms em cada cena. Foram duas rodadas, A–B–C e C–B–A, com janelas de coleta de 4,2 s por cena. Os dados agrupados de C são da campanha exploratória anterior ao ajuste final da moldura e do contador de poções.

| Variante | Interface | N | p50 (ms) | p95 (ms) | p99 (ms) | Pinturas/s | Bytes EDT/pintura |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| A | HUD | 102 | 67,43 | 156,71 | 250,50 | 12,20 | 672.096 |
| A | Inventário | 94 | 75,76 | 156,60 | 215,33 | 11,13 | 719.000 |
| A | Configurações | 68 | 114,06 | 212,07 | 333,13 | 8,29 | 783.428 |
| B | HUD | 73 | 86,83 | 268,38 | 442,47 | 8,73 | 682.560 |
| B | Inventário | 86 | 70,69 | 174,75 | 268,39 | 10,30 | 744.424 |
| B | Configurações | 57 | 135,46 | 243,18 | 379,92 | 6,85 | 742.784 |
| C | HUD | 87 | 88,98 | 170,40 | 204,67 | 10,33 | 668.168 |
| C | Inventário | 121 | 64,20 | 109,32 | 148,55 | 14,52 | 732.544 |
| C | Configurações | 121 | 67,70 | 94,52 | 129,14 | 14,40 | 730.128 |

Percentis por posto sobre as durações agrupadas, frequência média das rodadas pelo intervalo entre o primeiro e o último início de pintura e mediana de bytes da EDT durante a chamada via `ThreadMXBean`. As alocações incluem a cena e o Swing. A frequência mede pintura local. Cada pintura pode ser coalescida pelo Swing e o ensaio não instrumenta o compositor.

O p95 exploratório da HUD de C ficou 8,7% acima de A, enquanto o p50 ficou 32% acima. As inversões entre cenas e a variabilidade entre processos limitam a atribuição ao dock. A meta de engenharia continua aberta para a versão final com arte.

Dados brutos por rodada. [A1](ART-004-005-evidencias/native-1-A.txt) · [B1](ART-004-005-evidencias/native-2-B.txt) · [C1](ART-004-005-evidencias/native-3-C.txt) · [C2](ART-004-005-evidencias/native-4-C.txt) · [B2](ART-004-005-evidencias/native-5-B.txt) · [A2](ART-004-005-evidencias/native-6-A.txt).

Uma rodada adicional de C, já com o ajuste final, registrou os valores abaixo. A ordem e a diferença de carga entre processos limitam a comparação com A e B. [Rodada final de C](ART-004-005-evidencias/final-C.txt).

| Interface | N | p50 (ms) | p95 (ms) | p99 (ms) | Pinturas/s | Bytes EDT/pintura |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| HUD | 66 | 57,57 | 82,48 | 309,92 | 15,59 | 670.664 |
| Inventário | 74 | 50,54 | 90,88 | 95,66 | 17,84 | 750.184 |
| Configurações | 74 | 52,91 | 76,42 | 90,13 | 17,55 | 735.040 |

## Inicialização e abertura de painéis

Tempos em ms, mínimo e máximo das duas rodadas por variante. Preload mede apenas o método de preparo artístico, antes da abertura. EDT mede a chamada completa de abertura do cliente, incluindo a criação de Swing. Os tempos dos painéis vão do início de `doClick(0)` ao retorno desse callback, incluindo o trabalho síncrono. A apresentação do primeiro quadro e o término da leitura assíncrona das preferências exigem medição própria.

| Variante | Preload | Abertura do cliente na EDT | Inventário | Configurações |
| --- | ---: | ---: | ---: | ---: |
| A | 28,07–42,97 | 1.510,85–2.878,96 | 4,88–16,58 | 8,35–31,32 |
| B | 102,91–152,03 | 2.815,33–3.780,10 | 2,73–5,48 | 10,04–20,80 |
| C | 72,07–154,59 | 2.068,43–3.708,56 | 2,39–4,22 | 6,13–9,09 |

A rodada final de C mediu preload de 86,76 ms, abertura do cliente de 1.420,78 ms, Inventário de 8,07 ms e Configurações de 11,86 ms.

## Memória e resize

Com arte ausente, C adiciona até 342.496 bytes de pixels para o raster decorativo. Com o pacote completo, os pixels do dock e dos ícones ficam limitados a 628.592 bytes para uma sessão. Os orçamentos excluem decoração Swing e a memória de raster já usada pelos painéis. A memória retida real após carregar os novos PNGs ainda depende do pacote. [Orçamento e dimensões](ART-005-INTEGRACAO-ASSETS.md).

Uma passagem em buffer por variante mediu a chamada de redimensionamento lógico e layout recursivo na EDT. Os números excluem pintura, primeira recomposição do raster e escrita do PNG. [A](ART-004-005-evidencias/resize-A.txt) · [B](ART-004-005-evidencias/resize-B.txt) · [C](ART-004-005-evidencias/capturas.txt).

| Viewport | A (ms) | B (ms) | C final (ms) |
| --- | ---: | ---: | ---: |
| 640 × 480 | 18,76 | 9,97 | 8,82 |
| 1280 × 720 | 5,33 | 5,67 | 8,24 |
| 1366 × 768 | 2,79 | 5,29 | 5,21 |
| 1600 × 900 | 2,15 | 3,27 | 9,59 |
| 1920 × 1080 | 1,99 | 4,96 | 3,56 |
| 2560 × 1440 | 1,20 | 2,61 | 3,04 |

## Movimentação e combate

Com `-Dspiritgate.network.debug=true`, a sonda leu contadores acumulados do viewport após movimento com S e após TAB/SPACE. O p95 após movimento foi 116,84 ms em A, 98,15 ms em B e 119,38 ms em C. Após a tentativa de ataque, ficou em 104,95 ms, 97,78 ms e 113,23 ms, com 52, 42 e 43 medições acumuladas e cadência mediana estimada de 12,48, 10,33 e 10,27 pinturas/s. A e C registraram `HIT`. Em B, o alvo foi selecionado, mas esse disparo não registrou `HIT`. Em outra rodada sem telemetria, as três variantes registraram `HIT`. Como os contadores incluem pinturas anteriores e os deslocamentos variaram, os números descrevem as sessões executadas e não isolam o custo de um frame de combate. [A](ART-004-005-evidencias/gameplay-telemetria-A.txt) · [B](ART-004-005-evidencias/gameplay-telemetria-B.txt) · [C](ART-004-005-evidencias/gameplay-telemetria-C.txt).
