# ART-005 — Infraestrutura para ícones e slots

`UiArtAssets` lê os recursos opcionais de `/rpg/ui/` e valida PNG, tamanho e alfa útil. O worker usado pelas entradas standalone e Radmin prepara apenas o grupo de janelas e, com o opt-in adicional, o grupo do dock. O cache guarda a ausência por processo. `GameHudStyle.Button` resolve os ícones ao construir os controles. Nas técnicas de domínio, o ramo existente para o ícone da apresentação negociada conserva prioridade.

Os estados ficam nos componentes atuais. A arte local substitui o desenho do glifo quando disponível. Hover, pressionado, foco, seleção, disponibilidade e recarga continuam como sinais do cliente. A grade do inventário conserva quantidade, foco e seleção. A arte de itens entra na grade, enquanto o detalhe e a ficha continuam usando os glifos existentes.

Os 14 caminhos da etapa têm consumidores. Os arquivos externos estão pendentes e o cliente usa os desenhos de fallback. [Mapa de integração e orçamento](ART-005-INTEGRACAO-ASSETS.md) · [Pendências](ART-004-005-PENDENCIAS.md).

Os três PNGs de janelas presentes no classpath têm os mesmos bytes que os do JAR local `server/target/art-003.2/art-003.2-final.jar`. O catálogo atualizado continua com 108 registros.
