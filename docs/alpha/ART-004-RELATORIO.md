# ART-004 — Dock inferior experimental

O cliente multiplayer seleciona a nova HUD com `-Dspiritgate.ui.preview=true -Dspiritgate.ui.preview.dock=true`. O bloco esquerdo mostra o retrato da sessão, nome, nível, raça, HP, energia e XP. Na faixa central, a hotbar mantém dez posições quadradas e mostra as ações disponíveis para a aplicação negociada. As posições vagas têm apenas contorno. A navegação usa os botões Swing e callbacks existentes, com minimapa alternável no preview.

`NetworkDockLayout` calcula a geometria e `NetworkGameHud` posiciona os componentes atuais. `NetworkDockFrame` pinta a decoração numa camada própria. `NetworkCombatHud` preserva os valores confirmados, a suavização e o modo de movimento reduzido. `NetworkHotbar` mantém as regras de associação, recarga, bloqueio e consumo, com o contador de poções separado do atalho.

A revisão independente encontrou uma colisão de 2 px na transição de largura, espaço decorativo excessivo à direita e ausência da quantidade positiva de poções no slot. O patch ajustou o limiar, encurtou a moldura ampla e acrescentou o contador. [Geometria e capturas](ART-004-LAYOUT.md) · [Validação](ART-004-005-TESTES.md) · [Reversão](ALPHA-UI-ART-ROLLBACK.md).
