# ALPHA-UI-ART-001 — Plano Diretor

Evoluir a HUD multiplayer em Swing/Java2D pela integração incremental de arte original. O mockup azul neon de 1672×941 orienta proporções, hierarquia, contornos e luminosidade. Os painéis lado a lado na prancha demonstram estados da interface. No cliente, a janela ativa segue o contrato de GamePanels. Números, opções, equipamentos e entidades ilustrados dependem de dados e controles reais.

| Etapa | Entrega e critério |
|---|---|
| ART-001 | Auditar a implementação atual e entregar catálogo independente do código para a produção externa. |
| ART-002 | Resolver PNG no classpath, validar formato, tamanho e alfa, cachear e retomar a pintura atual quando necessário. |
| ART-003 | Pintar fundo, textura, borda/cantos e brilho no piloto de janelas, com conteúdo e interação Swing por cima. |
| ART-003.2 | Medir composição por camada, limitar cache por janela e antecipar leitura dos PNGs no worker do cliente. Registrar desempenho e fidelidade. |
| ART-003.3 | Estabilizar layout compacto, acompanhar carregamento de preferências e reproduzir foco e Escape com rastreamento de eventos. |
| ART-004 | Dock responsivo experimental com cinco grupos e atalhos reais. [Relatório](ART-004-RELATORIO.md). |
| ART-005 | Carregamento opt-in de moldura, slot e ícones por caminho e ID, com fallback. Produção externa e validação dos PNGs pendentes. [Relatório](ART-005-RELATORIO.md). |
| ART-006 | Especificar ficha, sprite existente, equipamentos suportados e XP. |
| ART-007 | Especificar inventário, habilidades, diário e configurações. |
| ART-008 | Avaliar minimapa estático por revisão e marcadores autorizados. |
| ART-009 | Avaliar viewport, janelas e mensagens. Decisão de câmera depende de aprovação. |
| ART-010 | Definir baseline e matriz de homologação em resolução, DPI e cena controlados. |

ART-001 a ART-003, incluindo ART-003.1, ART-003.2 e ART-003.3, estão autorizadas para execução. ART-004 e a infraestrutura de ART-005 estão autorizadas no cliente experimental. ART-006 a ART-010 têm autorização documental. A produção dos PNGs é externa. O aceite final depende de assets reais, comparação de desempenho e ensaio de interação. O cliente preserva suas rotas de comandos, dados confirmados e fluxos offline/Coop.

Referências locais. [Plano Diretor ALPHA-UI](ALPHA-UI-PLANO-DIRETOR.md) · [Design System](ALPHA-UI-DESIGN-SYSTEM.md) · [Adendo da HUD](../CORUJAO-VIII-ADENDO-HUD.md).
