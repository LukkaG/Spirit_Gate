# Bases REA e acessórios de teste

Integração local em 26/11/2026, branch `beco`, a partir de `11f4cbe` e das alterações locais preexistentes. Sem commit ou publicação.

## Comportamento

- Multiplayer e treino de skills: Human, Reaper e Aetheri usam a base masculina aprovada, nas oito direções nativas.
- Spirit usa o idle próprio de `Character_Studies/Bases_Aprovadas_v1/SPIRIT`.
- A base feminina está somente no provador local, conforme escolha do desenvolvedor.
- Foram adicionados 88 cabelos, 66 peças de roupa e 17 conjuntos, como opções de teste.
- Human, Reaper e Aetheri mantêm o idle orientado durante deslocamento. O Spirit recebeu posteriormente a animação descrita no adendo abaixo. Não foi criada roupa animada.

Abra `assets/dev/rea-characters-v1/PROVADOR.html` no navegador para conferir as duas bases, as oito vistas, cabelo, roupa, fundo e guia de registro. Para experimentar no jogo, use a criação multiplayer ou `tools/testar-skills.cmd`, com cliente e servidor atualizados localmente. As peças e conjuntos compartilham o seletor de roupa existente; somente uma opção de roupa é selecionada por vez.

## Assets e registro

O pacote `assets/dev/rea-characters-v1` contém 1.392 PNGs RGBA de 64×64: 24 idles e 1.368 camadas cosméticas. Os PNGs foram copiados sem alteração dos pixels ou das fontes externas. `provenance.json` registra origens e hashes. O manifesto confere SHA-256 antes de decodificar os PNGs no cliente; o servidor lê somente definições para validar os IDs.

A ordem é `N, NE, E, SE, S, SW, W, NW`. As fontes cosméticas usam nomes em português e são relacionadas por nome, sem espelhar direções. Pivô de apresentação `(32,63)`, sem mudança de colisão. A partir do guia cosmético antigo `(20,14,23,23)`, foram usados deslocamentos inteiros de cabelo `(2,1)` no masculino e `(2,3)` no feminino, e roupa `(2,-1)`. Não há escala aplicada aos assets. A composição desenha corpo, roupa e cabelo, nessa ordem.

`registration-check.json` verifica que as 2.736 combinações de modelo, opção e direção não ultrapassam o canvas. As folhas `review-hair-male.png` e `review-hair-female.png` e o provador permitem inspeção visual. Limites, hashes e igualdade de pixels não comprovam qualidade anatômica nem aprovação artística de cada combinação.

## Código envolvido

- `ReaCharacterAssets`: carregamento limitado, validação, direções e composição residente.
- `RpgPlayerSprites.staticIdle` e `NetworkPlayerVisuals.forSession`: adaptação dos idles sem modificar os loaders offline.
- `CosmeticCatalog.session`: acrescenta IDs REA ao catálogo da sessão, preservando o catálogo legado.
- `SessionCharacterCreation`, `RadminSessionPanel`, `RpgNetworkClientLauncher` e `SkillsLocalPreview`: seleção, prévia e apresentação.
- `LauncherSession` e `LocalSimulationServer`: carregamento do catálogo da sessão no servidor.
- `Protocol.compatibleReaperCosmetics` e o filtro de aparência em `RpgSessionWorld`: permitem somente IDs REA de teste ou `none` no Reaper; disponibilidade ainda é validada no catálogo autoritativo.

Nenhum campo foi acrescentado aos DTOs, nem houve mudança na serialização ou negociação. O protocolo atual transporta os IDs de cabelo e roupa existentes. Saves, gameplay, offline/Coop e distribuição permanecem fora desta integração. Um cliente antigo não conhece os novos assets; os dois lados devem usar o catálogo local atualizado para testar as novas opções.

## Verificação

Comandos executados sem instalar dependências:

```powershell
python tools/import_rea_characters.py --source C:/Users/lucas/OneDrive/Desktop/REA
python -m py_compile tools/import_rea_characters.py
powershell -NoProfile -ExecutionPolicy Bypass -File tools/compile-local.ps1 -PassThru
javac --release 17 -encoding UTF-8 -cp server/target/classes -d build/rea-characters tools/SkillsLocalPreview.java
mvn -o -f server/pom.xml '-Dtest=ReaCharacterAssetsTest,ReaCharacterCreationTest,Task202RaceSpritesTest,SessionCharacterSelectionTest,SessionCharacterCreationTest,NormalizedCosmeticLayersTest,RpgPlayerSpritesTest,ReaperSpritesTest,PrivateClientEndpointTest' test
git diff --check
```

Resultado final: 39 testes aprovados, zero falhas, erros ou testes ignorados. Compilação local das 296 fontes Java e da ferramenta de treino aprovada; sintaxe Python/JavaScript e `git diff --check` sem erros.

Os testes novos comparam os pixels compostos contra PNGs importados em oito direções e dois modelos, verificam o masculino no multiplayer, Spirit sem acessórios, recusa de hash divergente, fallback de manifesto inválido, opções na UI e admissão/troca de cosméticos entre dois clientes TCP reais. Os testes existentes preservam golden bytes e loaders anteriores. Os testes não exportam imagens nem acessam saves pessoais. A revisão independente não deixou pendências P0/P1/P2 nos deltas desta integração; os testes novos receberam veredito KEEP.

O provador também foi exercitado no Microsoft Edge instalado, em modo headless e perfil dentro de `build/rea-characters`: 346 trocas, sem falhas de imagem, com os seletores desabilitados no Spirit. Evidência local em `build/rea-characters/browser-check.json` e `fitting-interactive.png`. O conector Playwright não encontrou o Chrome configurado; foi usado o Edge existente, sem instalação.

Pendente: homologação visual interativa no jogo e em dois PCs/Radmin. Cabelos volumosos, franjas, chapéus, mangas e conjuntos podem precisar de ajuste artístico específico; roupas estáticas não constituem animações de equipamento.

## Reversão localizada

Retirar somente os loaders `session`/`forSession` dos pontos integrados restaura a seleção anterior. O pacote é adicional e os assets legados foram preservados. Para uma reversão completa, remover apenas os hunks e arquivos desta entrega após conferir o diff, mantendo as mudanças locais preexistentes. Não restaurar globalmente `Protocol`, `RpgSessionWorld` ou o launcher de rede, que já continham trabalho local.

Próximo passo sugerido: conferir no jogo as combinações escolhidas pelo desenvolvedor antes de aprovar roupas e cabelos para uso definitivo.

## Adendo de 27/11/2026: deslocamento do Spirit

Por solicitação do desenvolvedor, `output/spirit_run_8_direcoes_v1` foi integrado ao deslocamento do Spirit no multiplayer e no treino local. O pacote chama a ação de `run`; no jogo ela apresenta o andar/deslocamento existente, sem alterar velocidade, colisão ou regras. São 25 quadros por direção, 200 PNGs originais de 64×64, com durações de 93/94 ms e ciclo exato de 2.333 ms. A parada retorna ao idle anterior, e as demais raças conservam sua apresentação.

`tools/import_spirit_walk.py` copia os PNGs, confere formato e preserva os bytes. O addon reside em `assets/dev/rea-characters-v1/walk`, com `walk.properties` e `walk-provenance.json`. O importador das bases anteriores não remove esse addon. Se ele estiver ausente ou inválido, o carregador mantém o idle e os demais assets, registrando a recusa.

Os pivôs normalizados da fonte foram convertidos uma vez para coordenadas inteiras de 64×64: N `(35,53)`, NE `(40,52)`, E `(40,53)`, SE `(41,56)`, S `(35,57)`, SW `(23,56)`, W `(25,53)`, NW `(25,52)`. Cada pivô permanece fixo ao longo da sequência; não há reenquadramento por silhueta de cada quadro.

`RemoteSpriteAnimation` passou a aceitar durações acumuladas. `NetworkPlayerVisuals`, o desenho principal, os ecos de skills e o overlay de diagnóstico usam esse relógio no Spirit. Os limites do nome e do diagnóstico F2 usam a mesma vista, quadro e pivô nativos do desenho, incluindo as diagonais. O adaptador cardinal também recebe os quadros reais de movimento. Não houve alteração de campos de protocolo, servidor autoritativo ou saves nesta etapa.

Validação executada:

```powershell
python tools/import_spirit_walk.py
python -m py_compile tools/import_spirit_walk.py
powershell -NoProfile -ExecutionPolicy Bypass -File tools/compile-local.ps1 -PassThru
mvn -o -f server/pom.xml '-Dtest=SpiritWalkSpritesTest,ReaCharacterAssetsTest,RemoteSpriteAnimationTest,Task202RaceSpritesTest,ReaCharacterCreationTest,SessionCharacterSelectionTest' test
git diff --check
```

Resultado: 19 testes aprovados, zero falhas. Os três testes novos comparam os 200 quadros contra os PNGs da fonte, a tabela independente de pivôs e os limites medidos nos pixels; verificam os limites de 93/94 ms, o fechamento do ciclo em 2.333 ms, retorno ao idle ao parar e expiração do movimento após 500 ms sem snapshots; também comprovam fallback para idle se um PNG do addon estiver corrompido.

Limitação visual: a fonte declara uma interpretação animada nova, com cabeça diferente em pixels do idle. A integração preserva essa arte fornecida; não redesenha a cabeça nem equivale a homologação artística no jogo. Não foram executados testes físicos/Radmin nesta etapa.

Reversão localizada: retirar somente `walk.properties` desativa o addon e recupera o deslocamento com idle anterior; os idles e as opções cosméticas continuam instalados.
