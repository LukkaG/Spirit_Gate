# ART-004 — Layout da HUD inferior

O painel inferior tem 104 px lógicos. O centro da hotbar de 318 px coincide com o centro do viewport, com erro máximo de arredondamento de 0,5 px. Ela acomoda dez slots de 30 × 30 px com 2 px entre slots. Os botões de navegação têm 28 × 28 px e gaps de 4 px, em grupos de até 92 e 124 px. As posições são medidas a partir dos controles e das margens.

| Grupo | Distribuição |
| --- | --- |
| Personagem | Retrato de 40 × 54 px. Nome em uma linha e nível/raça na seguinte, com tooltips para leitura integral. Duas barras de 16 px e XP de 13 px. |
| Navegação esquerda | Personagem, Inventário, Habilidades, antes da hotbar no modo amplo. |
| Hotbar | Dez posições no centro, com indicação de atalho, recarga, bloqueio e quantidade de poções nos slots aplicáveis. |
| Navegação direita | Missões, Mapa, Menu e Configurações, depois da hotbar no modo amplo. |
| Decoração | Moldura angular de 88 px, contornos e linhas ciano. O raster é independente dos filhos Swing. |

A partir de 990 px úteis, os botões ficam na mesma faixa horizontal dos slots. Abaixo do limiar, os dois grupos de navegação ocupam a faixa auxiliar sobre a hotbar e o personagem conserva sua coluna. O cálculo acomoda também 626 px internos, que correspondem aos 640 px externos menos a moldura observada na janela nativa. O layout retém a geometria por largura e recompõe a moldura apenas quando mudam suas dimensões. Um redimensionamento somente em altura reposiciona a HUD.

Capturas em buffer, aplicação 7 em sessão TCP local, com retrato e dados reais da sessão e fallback para os novos PNGs.

| Resolução lógica | Captura |
| --- | --- |
| 640 × 480 | [HUD compacta](ART-004-005-evidencias/capturas/640x480.png) |
| 1280 × 720 | [HUD ampla](ART-004-005-evidencias/capturas/1280x720.png) |
| 1366 × 768 | [HUD ampla](ART-004-005-evidencias/capturas/1366x768.png) |
| 1600 × 900 | [HUD ampla](ART-004-005-evidencias/capturas/1600x900.png) |
| 1920 × 1080 | [HUD ampla](ART-004-005-evidencias/capturas/1920x1080.png) |
| 2560 × 1440 | [HUD ampla](ART-004-005-evidencias/capturas/2560x1440.png) |
