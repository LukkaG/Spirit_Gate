# ALPHA-UI-ART — Reversão

Para desativar os PNGs e manter o visual angular do piloto, inicie o mesmo cliente com -Dspiritgate.ui.art.disabled=true. O carregador é inicializado por processo, então reinicie para cada troca de PNG. As duas propriedades de preview existentes continuam controlando a variante visual.

Para desfazer o patch de ART-002/003 em fonte, reverta somente o construtor artístico de GamePanels, os campos e o ramo de pintura adicionados a SpiritWindowStyle e retire os dois arquivos UiArtAssets.java e UiNineSlice.java e seu teste UiArtTest.java. Faça a reversão por hunks, pois GamePanels e SpiritWindowStyle já tinham trabalho local. Remova recursos /rpg/ui adicionados pelo pacote artístico específico se houver. Os documentos podem ficar como registro. Recompile e compare o fallback padrão e angular nas janelas de inventário, personagem, habilidades, diário e configurações.

## ART-003.2 e ART-003.3

Para comparar novamente a composição direta, reinicie com `-Dspiritgate.ui.art.cache.disabled=true`. A flag desativa o raster composto e mantém os PNGs. A flag de arte existente continua disponível separadamente.

Para desfazer só a ART-003.2, retire os hunks de cache de `SpiritWindowStyle`, o pré-carregamento em `RpgNetworkClientLauncher` e `RadminSessionPanel` e a regressão de cache em `UiArtTest`. Para desfazer a ART-003.3, reverta os hunks de opacidade local em `SpiritWindowStyle` e os ajustes de `NetworkSettingsPanel`, `NetworkHotbar` e `NetworkInventoryPanel`. Use o diff sobre a cópia de trabalho prévia e conserve os demais hunks e os três PNGs da ART-003.1.

## ART-004 e ART-005

Reinicie sem `-Dspiritgate.ui.preview.dock=true` para voltar à ART-003.3 com o preview ligado. Para testar a nova geometria com arte opcional desligada, mantenha as duas opções de preview e acrescente `-Dspiritgate.ui.art.disabled=true`. Reinicie o processo ao trocar o classpath. O controle de cache da ART-003.2 continua aplicável às janelas internas.

Para reversão em fonte, retire `NetworkDockLayout` e `NetworkDockFrame` e isole os hunks desta etapa em `NetworkGameHud`, `NetworkCombatHud`, `NetworkHotbar`, `GameHudStyle`, `NetworkInventoryPanel`, `UiArtAssets`, `RpgNetworkClientLauncher` e `UiArtTest`. Se a produção externa tiver chegado ao classpath, use a tabela de integração para identificar os recursos desta etapa. Preserve os hunks locais da ART-003.3 e os três PNGs originais. Após recompilar, compare o modo padrão e o preview desligando apenas a opção adicional.
