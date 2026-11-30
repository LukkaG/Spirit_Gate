# ALPHA-UI-ART — Baseline e homologação

Pré-integração de arte real em 30/11/2026. Branch beco, HEAD 31eb1a51 e HUD Alpha UI local. A tentativa de regressão anterior ao patch atingiu a compilação, mas a execução Maven offline foi bloqueada pela ausência de SurefireReportParameters no cache do Surefire 3.5.2. O caminho alternativo usa o JUnit Platform Launcher 1.11.4 já disponível no cache. JDK observado 24.0.2 com alvo --release 17. A comparação temporal da HUD ainda não foi medida em sessão gráfica.

| Métrica | Baseline observada / protocolo de coleta |
|---|---|
| FPS e frame time | Sem amostras de sessão nesta etapa. F2 expõe FPS estimado e p95 de paint. Registrar p50/p95/p99 dos intervalos e separar pintura do mundo e overlay na medição. |
| CPU, heap e GC | Sem amostras. Coletar por processo do cliente, registrando método, JDK, GC, CPU, DPI, resolução e conteúdo. |
| Abertura de janela | Sem amostras. Medir do comando até o primeiro paint útil. Registrar primeira abertura e demais aberturas. |
| Carregamento/cache | Checkout sem os três PNGs de HUD. Ocupação potencial de três referências decodificadas; medir tempo, bytes e recursos carregados com os PNGs reais. |
| Janelas | Uma janela ativa por contrato. Comparar HUD livre, cada janela pesada, modal e alternância repetida. Ensaiar janela ativa com HUD, minimapa e detalhe de inventário onde aplicável. |

Usar a mesma cena/revisão, contagem de atores e modo negociado, com aquecimento e três execuções por combinação. Capturar pré-arte com spiritgate.ui.art.disabled=true no preview e comparar com arte ativa. Verificar continuidade do mundo e crescimento de heap após abrir/fechar os painéis.

| Resolução de referência | Ensaio físico |
|---|---|
| 640×480 | Pendente. Limite declarado do frame; conferir altura interna e rolagem. |
| 1280×720 | Pendente. Conferir dock, alvo e modal. |
| 1366×768 | Pendente. Comparar escala e tamanhos históricos. |
| 1600×900 | Pendente. Conferir alvo, janelas e minimapa. |
| 1920×1080 | Pendente. Conferir áreas escuras, layout e DPI. |
| 2560×1440 | Pendente, conforme suporte da tela. Conferir arte e área útil. |

Em cada tamanho, verificar textos cortados, sobreposição, distorção, transparência, estados, espaçamento, arraste, foco, mouse, teclado e prioridade dos comandos de gameplay. Registrar checks em movimentação, combate, habilidades, inventário, missões, multiplayer e regressão offline/Coop em homologação posterior. Testes Swing com componentes e pintura em memória fornecem cobertura local, com alcance distinto de GUI física, launcher, rede entre dois PCs e publicação.

## Evidências desta entrega

- `mvn -B -o -f server/pom.xml test-compile` concluiu com alvo Java 17. Surefire offline continua indisponível.
- JUnit Platform Launcher executou UiArtTest, Task213HudTest e Task204CombatHudTest em duas JVMs headless, uma no visual padrão e outra com preview. Cinco testes passaram em cada execução.
- Um ensaio local de classpath em `server/target/alpha-ui-art` confirmou a resolução do PNG de fixture, ausência das camadas opcionais, reutilização da mesma imagem após remover o arquivo, pintura efetiva e igualdade pixel a pixel do fallback com a flag de desativação. A fixture foi retirada do classpath ao final. O ensaio cobre o pintor que GamePanels usa, com arte sintética.
- Catálogo JSON parseado com 108 IDs únicos. `git diff --check` passou.

## Atualização ART-003.2 e ART-003.3

Amostra local de checkout `beco`, HEAD `31eb1a514640a752a7116db5d67b566fed11d639`, mais as alterações locais. As medidas de `printAll` e de pintura da janela são documentadas com as respectivas unidades em [benchmark e evidências](ART-003.2-BENCHMARK.md). A matriz de layout usa dimensões do painel raiz e não equivale à troca de resolução do monitor. [Matriz e capturas](ART-003.3-TESTES-LAYOUT.md).
