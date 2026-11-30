# ALPHA-UI-ART — Inventário de assets

A raiz de produção é `server/src/main/resources/rpg/ui/`. O JSON reúne caminhos, origem, faixa de renderização, estados, área segura, destino e descrição. As dimensões de destino são unidades lógicas. Os intervalos de estudo para encaixes ainda não existentes são propostas. PNGs sobrepostos precisam de pixels transparentes e visíveis. Os 15 primeiros arquivos da fila são apresentados abaixo.

| Ordem | Arquivo | Origem | Janela ou componente |
|---:|---|---:|---|
| 1 | `frames/window-frame.png` | 256×192 | GamePanels · janelas com piloto angular |
| 2 | `textures/window-texture.png` | 512×512 | GamePanels · por cima do degradê nativo |
| 3 | `frames/window-glow.png` | 256×192 | GamePanels · camada acima da borda |
| 4 | `hotbar/dock-frame.png` | 384×168 | NetworkGameHud · moldura do dock |
| 5 | `slots/skill-slot.png` | 64×64 | NetworkHotbar · fundo do slot |
| 6 | `icons/navigation/character.png` | 64×64 | NetworkGameHud · navegação |
| 7 | `icons/navigation/inventory.png` | 64×64 | NetworkGameHud · navegação |
| 8 | `icons/navigation/skills.png` | 64×64 | NetworkGameHud · navegação |
| 9 | `icons/navigation/quests.png` | 64×64 | NetworkGameHud · navegação |
| 10 | `icons/navigation/map.png` | 64×64 | NetworkGameHud · navegação |
| 11 | `icons/navigation/settings.png` | 64×64 | NetworkGameHud · navegação |
| 12 | `icons/navigation/menu.png` | 64×64 | NetworkGameHud · navegação |
| 13 | `icons/skills/racial-attack.png` | 64×64 | NetworkHotbar e painel Habilidades |
| 14 | `icons/skills/shunpo-offense.png` | 64×64 | NetworkHotbar e painel Habilidades |
| 15 | `icons/skills/shunpo-defense.png` | 64×64 | NetworkHotbar e painel Habilidades |

Os slots e os botões aproveitam o pintor existente para foco, hover, seleção, equipamento, bloqueio e recarga. Para a ficha, o retrato usa a sprite confirmada. O inventário diferencia equipamento suportado de item efetivamente cadastrado: a janela exibe quatro posições, e o catálogo atual traz arma e torso como equipamentos. PNGs de pernas ou acessórios são glifos de posição, sem representação de item inexistente.

[Catálogo completo](ALPHA-UI-ART-CATALOGO-ASSETS.json) · [Especificação visual](ALPHA-UI-ART-ESPECIFICACAO-VISUAL.md).

