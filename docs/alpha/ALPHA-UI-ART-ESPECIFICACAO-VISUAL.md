# ALPHA-UI-ART — Especificação visual

Use azul oceano e navy como fundos (#060F1D, #0B1D32), #12334F para superfícies secundárias, #247DAD para linha de estrutura, #00BFFF e #6CDEFF em acentos, #EAF6FF para texto no piloto. Preserve os tokens consolidados nos controles existentes. Direção do mockup anexo “Mockup de UI Spirit Gate em azul neon.png”. Priorize contornos angulares, névoa discreta, ondas e cortes espirituais originais. Preserve contraste das letras e a semântica de HP vermelho, foco e alertas. Exporte arquivos separados com alfa real, sRGB, sem sombras externas cortadas, números, labels ou personagens embutidos.

## ART-003 · janela modular

```text
PNG 256×192               destino Swing
┌─32─┬──192────┬─32─┐     ┌16┬────largura variável────┬16┐
│32  │ topo    │    │     │  │                       │  │ 16
├────┼─────────┼────┤  →  ├──┼───────────────────────┼──┤
│128 │ centro  │    │     │  │ conteúdo + controles  │  │ altura variável
├────┼─────────┼────┤     ├──┼───────────────────────┼──┤
│32  │ base    │    │     │  │                       │  │ 16
└────┴─────────┴────┘     └──┴───────────────────────┴──┘
```

Borda e brilho compartilham cortes. Cantos ocupam a área externa e preservam proporção; deixe 4 px de origem de folga fora do halo. Laterais devem casar com cantos nas linhas de corte. Centro transparente nos dois PNGs. A textura de 512×512 repete em blocos lógicos de 256×256, com escala uniforme, sem costuras e recortada pelo contorno do fundo. Conteúdo mantém os insets atuais, 14 px no topo e 18 px nas laterais e base.

## ART-004 · barra inferior

```text
Amplo       [A status] [B navegação] [C slots centralizados] [D navegação]
Compacto                                [B e D em faixa auxiliar]
             [A status compacto]       [C slots centralizados]
E decoração no fundo, separadores entre grupos e emblema central opcional
```

Partir do centro geométrico da área útil. Medir a soma de largura de status e botões antes de ativar laterais. Como referência atual, 10 slots com gaps de 2 px usam até 320 px, e 3/4 botões de 28 px com gaps de 4 px somam 92/124 px. Com 170 px de texto e 48 px de retrato, o lado esquerdo demanda pelo menos 310 px antes dos gaps entre grupos e da margem. Em tela estreita, manter faixa auxiliar e rótulos no tamanho comprovado; decidir o limiar com teste de hitboxes. Posicionar Personagem, Inventário e Habilidades à esquerda e Missões, Mapa, Menu e Configurações à direita conforme espaço e disponibilidade. Preservar bindings base e de domínio e os estados existentes; posições vazias são decorativas.

## ART-005 a ART-007 · ícones e janelas

Usar ID de item de ItemCatalog, ID de definição de RpgSkillCatalog ou nome técnico do controle. O ícone de Poção pode servir à ação e ao item. Versão PNG base mais camadas de foco, hover, selecionado, equipado, recarga, bloqueio e indisponível. Usar cores e símbolos juntos. Os slots da ficha representam weapon, torso, legs e accessory; ícones de posições vazias são genéricos até haver item confirmado. Compor janela em navegação lateral, retrato real central com nearest-neighbor, slots, atributos e XP real. Brasões dependem dos IDs raciais e da aprovação da identidade. Reserve plataforma e textura atrás da sprite.

- Inventário: grade de 56 px, raridade por pintura, ícone e detalhe vinculados ao item, busca e filtros existentes. Categorias e ações usam os controles atuais.
- Habilidades: card, ícone, texto, requisito, estado de domínio e recarga consultam as fontes atuais. Em apresentação 8, respeitar a prioridade do ícone da apresentação negociada ao definir o fallback gráfico.
- Missões: progresso e recompensa confirmados, NPC quando identificado no diário; ícone e ilustração opcionais. A arte da missão deve aceitar texto longo no lado dos detalhes.
- Configurações: tema local para slider, seletor e toggle. Preserve controles com foco e ações existentes de áudio, vídeo, controles e acessibilidade. Valide leitura com foco de teclado e contraste no modo reduzido.

## ART-008 · minimapa

WorldContent.Prepared dá acesso à revisão, dimensões, camadas, recortes, elementos e portais usados por StudioMapRenderer. Candidato: raster simplificado a partir de camadas visíveis do documento da região recebida, reduzindo caminhos, piso, construções e obstáculos percebidos a classes de cor. Não usar hitboxes internas como descoberta de segredos. Chave de cache proposta: hash da revisão, região, dimensões raster e variante de contraste. Invalidar na troca de revisão/região e limitar às regiões ativas ou recentes. Pintar projeção de câmera, jogador, aliados e inimigos a partir do snapshot filtrado; exibir NPC/portal/objetivo somente quando os dados autorizados permitirem identificar e localizar o marcador. Sem alteração no editor ou arquitetura do mundo.

## ART-009 · viewport, janelas e mensagens

ArenaViewport.immersive limita a vista a min(tela, mundo×zoom) e centraliza a área resultante. Assim, excesso de tela acima do mapa projetado pode gerar margens escuras com escala constante. O caminho fit legado usa canvas com escala inteira e letterbox, motivo distinto. Registrar região, dimensão do buffer real, zoom, modo de viewport, DPI e tamanho da superfície antes de atribuir a causa de uma captura específica. Alternativas para aprovação futura: tratar as margens com fundo decorativo sem ampliar a área interativa, revisar o preenchimento com a câmera constante, ou avaliar zoom adaptativo com testes de pixel art e transformação de mouse. Zoom e câmera exigem aprovação.

GamePanels centraliza a primeira abertura e limita arraste com margem e reserva do dock no preview. Configurações usa escudo modal, e o detalhe de inventário tem fechamento contextual. Verificar ordem, margens, rolagem e foco nas seis resoluções. Separar feedback de ação/conexão, dicas contextuais de mira e controles, rótulos experimentais e telemetria de F2. A produção deve reservar o centro inferior a feedback acionável e transitório; diagnósticos como RTT, tick/ACK, buffer e repaint permanecem acessíveis em desenvolvimento.

## Revisão documental ART-004 e ART-005

| Arquivo em /rpg/ui | Exportação | Uso e área segura |
| --- | --- | --- |
| `hotbar/dock-frame.png` | 384 × 168 | Nine-Slice com 32 px de origem reservados por canto. Centro sem texto, símbolos fixos ou divisórias que definam hitboxes. |
| `slots/skill-slot.png` | 64 × 64 | 8 px de folga de origem por lado. Centro discreto. Destino candidato 23–30 px lógicos. |
| `icons/navigation/character.png` | 64 × 64 | Personagem, esquerda |
| `icons/navigation/inventory.png` | 64 × 64 | Inventário, esquerda |
| `icons/navigation/skills.png` | 64 × 64 | Habilidades, esquerda |
| `icons/navigation/quests.png` | 64 × 64 | Missões, direita |
| `icons/navigation/map.png` | 64 × 64 | Mapa, direita |
| `icons/navigation/settings.png` | 64 × 64 | Configurações, direita |
| `icons/navigation/menu.png` | 64 × 64 | Menu, direita |

Ícones de navegação usam margem de 8 px na origem, escala proporcional dentro de 18–24 px lógicos e o botão existente como hitbox. A faixa de respiro entre ícone e limite do botão deve permanecer livre para foco. Exportação PNG RGBA sRGB. Testar normal, foco, hover, pressionado, selecionado e desabilitado. Slots preservam sinalização textual ou por símbolo para bloqueio, recarga e seleção. Bindings, ícones da apresentação negociada e tooltips mantêm as prioridades vigentes.

Com status à esquerda, centralizar geometricamente a faixa de habilidades na área útil, incluindo posições decorativas vazias na geometria. Medir os grupos esquerdo e direito pela largura real dos controles, margens e gaps. Se qualquer faixa invadir a barra central, mover a navegação para faixa auxiliar respeitando ordem, foco e hitboxes, com status compacto. Ensaiar primeiro 640 × 480 e testar DPI antes de fixar o limiar. O emblema central é opcional. A máscara do mockup antigo fica fora desta especificação. A produção de PNG e a implementação são posteriores à aprovação.
