# ART-004/005 — Testes e limites

## Compilação e regressão

Na branch `beco`, HEAD `31eb1a51`, o build isolado usou `javac --release 17 -encoding UTF-8` no diretório `server/target/art-004-005/final`. O runner local `ArtJUnit` usou o JUnit Platform disponível no cache para executar `UiArtTest`, `Task213HudTest` e `Task204CombatHudTest`. A validação foi executada em JDK 24, com compatibilidade de build com Java 17. O runtime Java 17 dedicado continua fora da evidência desta rodada.

| Opções da JVM | Resultado |
| --- | --- |
| Padrão | 7 passaram |
| Preview e dock | 7 passaram |
| Preview e dock, com `-Dspiritgate.ui.art.disabled=true` | 6 passaram, 1 abortado pela precondição do teste de cache artístico |

O teste de layout verifica contenção, centralização, dimensões e ausência de colisão nas seis larguras solicitadas, na área interna de 626 px e entre 981 e 991 px ao redor da transição. Os testes existentes cobrem PNG inválido, alfa, dimensões, Nine-Slice, cache de janelas e proporções do viewport. A comparação visual em seis resoluções usa buffer Swing da aplicação 7. [Matriz de capturas](ART-004-LAYOUT.md).

## Entrada na janela Swing local

A sonda usou `java.awt.Robot` e registrou o roteador de produção da própria janela. Shift+Tab moveu o foco do viewport para `hudSkill3`. O clique nativo ocultou o minimapa, colocou o ataque em recarga e preservou o bloqueio de Shunpo por nível. Escape fechou os seis painéis em 12 de 12 tentativas, com foco restaurado nos 12 snapshots pós-tecla. Inventário, Missões e Menu abriram com I, J e Escape. Enter abriu Personagem, Habilidades e Configurações a partir do botão focado. TAB permaneceu dentro de cada painel. Configurações apresentou o escudo modal e aceitou o controle interno testado. [Rastreamento de entrada](ART-004-005-evidencias/input-C.txt).

O traço também verificou arraste por eventos sintéticos e a ação de Fechar nos seis painéis. O cenário usa aplicação 7 e viewport real no desktop local. Cobertura de resoluções maiores, uso em dois PCs e verificação física de controles continuam pendentes. [Pendências](ART-004-005-PENDENCIAS.md).

Na sonda de gameplay com foco confirmado no viewport, A, B e C avançaram com S, selecionaram o mesmo alvo com TAB, receberam um evento `HIT` após SPACE e reabriram Inventário dez vezes. A primeira tentativa tinha falhado antes da medição em A e não mostrou atividade em B e C. A repetição clicou no viewport, aguardou e confirmou o foco antes de enviar as teclas. [A](ART-004-005-evidencias/gameplay-foco-A.txt) · [B](ART-004-005-evidencias/gameplay-foco-B.txt) · [C](ART-004-005-evidencias/gameplay-foco-C.txt).
