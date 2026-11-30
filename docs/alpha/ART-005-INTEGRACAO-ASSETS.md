# ART-005 — Integração de assets

Os caminhos na tabela são relativos a `/rpg/ui/`. Os destinos são pixels lógicos Swing.

| Caminho | Origem | Destino | Consumidor e chave |
| --- | --- | --- | --- |
| `hotbar/dock-frame.png` | 384 × 168 | 88 de altura, largura adaptativa até 973 | `NetworkDockFrame`, usado por `NetworkGameHud`. Corte 32 de origem, canto 16 lógico. |
| `slots/skill-slot.png` | 64 × 64 | 30 × 30 | `NetworkHotbar`, base das posições com botão visível. As vagas usam contorno. |
| `icons/navigation/character.png` | 64 × 64 | 24 × 24 | `GameHudStyle.Button`, `hudProfile` |
| `icons/navigation/inventory.png` | 64 × 64 | 24 × 24 | `GameHudStyle.Button`, `hudInventory` |
| `icons/navigation/skills.png` | 64 × 64 | 24 × 24 | `GameHudStyle.Button`, `hudSkills` |
| `icons/navigation/quests.png` | 64 × 64 | 24 × 24 | `GameHudStyle.Button`, `hudJournal` |
| `icons/navigation/map.png` | 64 × 64 | 24 × 24 | `GameHudStyle.Button`, `hudMapToggle` |
| `icons/navigation/settings.png` | 64 × 64 | 24 × 24 | `GameHudStyle.Button`, `hudSettings` |
| `icons/navigation/menu.png` | 64 × 64 | 24 × 24 | `GameHudStyle.Button`, `hudMenu` |
| `icons/skills/racial-attack.png` | 64 × 64 | 18 × 18 | `NetworkHotbar` via `GameHudStyle.Button`, `hudSkill0` e `skillInfo0` |
| `icons/skills/shunpo-offense.png` | 64 × 64 | 18 × 18 | `NetworkHotbar` via `GameHudStyle.Button`, `hudSkill1` e `skillInfo1` |
| `icons/skills/shunpo-defense.png` | 64 × 64 | 18 × 18 | `NetworkHotbar` via `GameHudStyle.Button`, `hudSkill2` e `skillInfo2` |
| `icons/items/potion.png` | 64 × 64 | 18 × 18 | `hudSkill3`, `skillInfo3` e grade de `NetworkInventoryPanel`, ID `potion` |
| `icons/items/small_sword.png` | 64 × 64 | 28 × 28 | Grade de `NetworkInventoryPanel`, ID `small_sword` |

Os 14 rasters normalizados retêm até 286.096 bytes de pixels por processo. A moldura composta retém até 342.496 bytes por HUD. O teto de pixels para uma sessão com o pacote completo é 628.592 bytes (cerca de 614 KiB), mais objetos Java2D e imagens transitórias durante carga ou resize. Na execução com os novos arquivos ausentes fica só o raster decorativo de fallback. O limite anterior de 4.800.000 bytes de pixels por janela interna continua aplicável à composição da ART-003.2. Ícones e slots são pré-redimensionados uma vez. A moldura usa Nine-Slice no tamanho da camada e mantém um raster por instância.

Os quatro encaixes abaixo ficam documentados para as etapas futuras.

| Recurso | Origem | Encaixe previsto |
| --- | --- | --- |
| `slots/inventory-slot.png` | 64 × 64 | ART-007, base de 56 × 56 da célula em `NetworkInventoryPanel`, atrás de ícone, quantidade e foco. |
| `portraits/portrait-frame.png` | 96 × 96 | ART-006, contorno no `NetworkPortrait` da ficha e possibilidade de reutilização no dock, com área interior transparente. |
| `character/spirit-platform.png` | 256 × 64 | ART-006, base sob os pés do sprite exibido por `NetworkPortrait` na ficha. |
| `character/portrait-background.png` | 288 × 320 | ART-006, fundo de 144 × 160 antes do sprite na ficha. |
