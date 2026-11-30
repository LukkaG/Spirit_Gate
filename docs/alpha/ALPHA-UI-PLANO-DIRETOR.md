# SPIRIT GATE — PLANO DIRETOR ALPHA-UI

## Redesign completo da interface visual do cliente

### 1. Contextualização

Você está trabalhando no projeto Spirit Gate, um MMORPG 2D em desenvolvimento, utilizando Java 17, Maven, Swing/Java2D e arquitetura cliente-servidor.

Estamos iniciando uma nova frente de desenvolvimento dedicada exclusivamente à modernização da interface gráfica do cliente.

A imagem anexada a este prompt representa a referência visual oficialmente aprovada para a nova interface do Spirit Gate.

O objetivo é reproduzir, com o maior nível de fidelidade visual possível, os formatos, proporções, bordas, elementos decorativos, organização, transparências, efeitos luminosos e identidade artística presentes na referência.

Não queremos uma interface genérica apenas inspirada na imagem. Queremos uma implementação funcional que preserve suas principais características visuais.

A imagem é uma referência de design, não uma textura única a ser aplicada sobre o jogo.

---

## 2. Regras obrigatórias

Antes de realizar qualquer alteração:

- Leia o AGENTS.md e as diretrizes vigentes do projeto.
- Consulte o Plano Diretor e as decisões arquiteturais existentes.
- Identifique a branch atual e o estado do repositório.
- Identifique todos os componentes gráficos existentes.
- Identifique como a HUD é renderizada atualmente.
- Identifique os sistemas de input, foco, atalhos e navegação.
- Identifique as integrações entre interface, cliente e servidor.
- Preserve todas as funcionalidades já homologadas.
- Não descarte alterações locais existentes.
- Não modifique a arquitetura do servidor.
- Não modifique o protocolo de comunicação.
- Não altere regras de combate, movimentação ou persistência.
- Não introduza dependências externas sem justificativa e aprovação.
- Não misture esta frente com o Plano Organizacional ou outras frentes experimentais.
- Não invente funcionalidades de gameplay para preencher elementos da referência visual.

A modernização deverá ocorrer de forma incremental, mantendo o jogo executável durante todo o processo.

---

## 3. Identidade visual

Utilize a imagem anexada como fonte primária de referência.

### Paleta proposta

- Deep Ocean: #060F1D
- Ocean Navy: #0B1D32
- Deep Spirit: #12334F
- Ocean Blue: #247DAD
- Spirit Neon: #00BFFF
- Soul Cyan: #6CDEFF
- Spirit White: #EAF6FF

Compare essa paleta com as cores existentes na tela de login e consolide os valores em um tema centralizado.

### Diretrizes estéticas

- Azul oceano profundo como cor predominante.
- Azul neon e ciano para bordas e destaques.
- Painéis escuros semitransparentes.
- Bordas angulares e recortadas.
- Detalhes de energia espiritual nas extremidades.
- Elementos decorativos inspirados em ondas, cortes de espada e manifestações espirituais.
- Ícones claros, legíveis e consistentes.
- Tipografia moderna e limpa.
- Efeitos luminosos controlados.
- Identidade inspirada na atmosfera de Bleach, mantendo elementos originais do Spirit Gate.
- Não utilizar roxo como cor principal ou secundária do tema.
- Preservar cores funcionais necessárias à comunicação de estados, como vida crítica, raridade e alertas.

Preserve o formato da logo aprovada, adaptando-a à identidade azul do projeto.

Não reproduza personagens, nomes, mapas, organizações ou símbolos pertencentes diretamente à obra Bleach. Utilize os elementos originais do Spirit Gate.

---

## ALPHA-UI-001 — Auditoria da interface atual

Realize um inventário completo da implementação existente.

Identifique:

- Classes responsáveis pela HUD.
- Componentes Swing existentes.
- Renderizadores Java2D.
- Sistema de gerenciamento de janelas.
- Sistema de eventos.
- Sistema de input.
- Hotkeys.
- Gerenciamento de foco.
- Assets gráficos disponíveis.
- Fontes existentes.
- Sistema de escala e resolução.
- Interfaces já integradas aos dados do servidor.
- Pontos de acoplamento entre interface e gameplay.
- Possíveis gargalos de renderização.

Produza um diagnóstico técnico contendo:

- Arquivos que deverão ser preservados.
- Arquivos que poderão ser modificados.
- Componentes que poderão ser reutilizados.
- Componentes que precisarão ser criados.
- Riscos técnicos.
- Estratégia de migração.
- Proposta de organização dos novos assets.

Não implemente o redesign durante esta tarefa.

---

## ALPHA-UI-002 — Design System

Implemente uma camada visual centralizada e reutilizável.

Avalie a criação dos seguintes componentes conceituais, adaptando os nomes à arquitetura existente:

- SpiritTheme
- SpiritPanel
- SpiritButton
- SpiritIconButton
- SpiritSlot
- SpiritProgressBar
- SpiritTooltip
- SpiritWindow
- SpiritScrollBar
- SpiritTab
- SpiritToggle
- SpiritDropdown
- SpiritTextRenderer
- SpiritLayoutManager
- SpiritAssetCache

Esses nomes são sugestões, não uma obrigação de criar classes desnecessárias.

O Design System deverá centralizar:

- Cores.
- Fontes.
- Bordas.
- Transparências.
- Espaçamentos.
- Escalas.
- Estados de interação.
- Efeitos luminosos.
- Assets compartilhados.
- Comportamentos visuais.

Avalie o uso de técnicas como Nine-Slice para permitir o redimensionamento dos painéis sem deformar suas bordas.

Os componentes deverão possuir estados visuais consistentes:

- Normal.
- Hover.
- Pressionado.
- Selecionado.
- Desabilitado.
- Bloqueado.
- Focado.

Evite duplicação de código gráfico entre diferentes interfaces.

---

## ALPHA-UI-003 — Barra de habilidades

Recrie a barra de habilidades conforme a referência visual aprovada.

### Posicionamento

- Centralizada horizontalmente na parte inferior da tela.
- Independente da resolução utilizada.
- Integrada visualmente aos demais elementos inferiores.
- Sem ocupar espaço excessivo do cenário.

### Slots

Utilize inicialmente dez slots como referência visual, associados às teclas de 1 a 0, desde que compatíveis com o sistema atual de atalhos.

Cada slot deverá apresentar:

- Formato quadrado.
- Interior transparente ou semitransparente.
- Borda fina azul.
- Identificação da tecla.
- Ícone da habilidade ou item equipado.
- Indicador de cooldown.
- Indicador de indisponibilidade.
- Destaque quando acionado.
- Tooltip contextual.

Quando não existir habilidade ou item equipado, o slot deverá permanecer visualmente vazio.

Não utilize ícones fictícios para preencher slots vazios.

Preserve os sistemas de drag and drop, associação de habilidades e atalhos existentes. Caso algum desses sistemas não exista, documente a dependência antes de implementar novas regras.

### Moldura

Reproduza a moldura angular da referência, com:

- Energia espiritual azul nas extremidades.
- Emblema central original do Spirit Gate.
- Bordas luminosas.
- Fundo transparente.
- Simetria visual.

Os efeitos decorativos não poderão interferir na legibilidade dos slots.

---

## ALPHA-UI-004 — HUD de status

Recrie o painel inferior esquerdo.

Deverá apresentar, conforme os dados efetivamente disponíveis:

- Retrato do personagem.
- Nome.
- Nível.
- Classe ou raça.
- Vida atual e máxima.
- Energia espiritual atual e máxima.
- Experiência, caso aplicável.

A moldura do retrato deverá possuir acabamento angular ou circular inspirado na referência.

As barras deverão apresentar atualização visual suave, sem modificar os valores reais recebidos pelo cliente.

Não utilize valores estáticos de demonstração na versão integrada.

Não crie novos atributos sem aprovação.

---

## ALPHA-UI-005 — Barra de navegação inferior

Crie uma barra de ícones integrada à barra de habilidades.

Distribuição visual preferencial:

À esquerda da barra de habilidades:

- Personagem.
- Inventário.
- Habilidades.

À direita da barra de habilidades:

- Missões.
- Mapa.
- Configurações.

Outros ícones somente deverão ser incluídos caso correspondam a funcionalidades existentes.

Cada ícone deverá possuir:

- Estado normal.
- Estado hover.
- Estado pressionado.
- Estado ativo.
- Tooltip.
- Identificação do atalho correspondente.

O clique deverá abrir ou fechar a janela associada.

### Input e foco

Preserve a prioridade dos comandos de gameplay.

A navegação por TAB não poderá fazer com que a tecla SPACE acione indevidamente um botão selecionado quando deveria executar o ataque básico.

Respeite os contextos de digitação, navegação e combate já existentes.

---

## ALPHA-UI-006 — Inventário

Recrie a janela de inventário utilizando o padrão visual aprovado.

### Estrutura

- Cabeçalho com ícone e título.
- Botão de fechamento.
- Indicador de capacidade.
- Categorias de itens.
- Grade de slots quadrados.
- Área inferior para moedas e informações relevantes.
- Barra de rolagem estilizada, quando necessária.

### Categorias propostas

- Todos.
- Equipamentos.
- Consumíveis.
- Materiais.
- Itens de missão.
- Outros.

Utilize somente categorias compatíveis com o modelo de dados existente.

### Comportamentos

- Slots vazios transparentes.
- Ícones reais dos itens.
- Quantidade de itens empilhados.
- Tooltip de informações.
- Destaque de seleção.
- Indicadores de raridade, caso suportados.
- Drag and drop, caso já implementado.
- Integração com equipamentos existentes.

Não altere a capacidade real do inventário nem as regras de movimentação de itens.

---

## ALPHA-UI-007 — Informações do personagem

Recrie a janela de personagem seguindo a composição da referência.

### Organização

Menu lateral com seções compatíveis com o jogo:

- Visão geral.
- Atributos.
- Equipamentos.
- Habilidades.
- Progressão.
- Títulos, caso existentes.

Área central:

- Representação visual do personagem.
- Equipamentos atualmente utilizados.
- Identificação visual da classe ou raça.

Área de informações:

- Nome.
- Nível.
- Experiência.
- Vida.
- Energia espiritual.
- Ataque.
- Defesa.
- Velocidade.
- Demais atributos reais.

Avalie a utilização de um gráfico radial para representar os atributos, desde que exista uma normalização tecnicamente válida.

Não invente fórmulas de poder de combate ou estatísticas que não existam no projeto.

Utilize a representação atual do personagem e preserve a personalização existente.

---

## ALPHA-UI-008 — Habilidades

Crie uma janela independente para gerenciamento de habilidades.

A interface deverá possuir:

- Categorias de habilidades.
- Ícones.
- Nome da habilidade.
- Nível atual, quando aplicável.
- Descrição.
- Custo de energia.
- Tempo de recarga.
- Requisitos.
- Estado de desbloqueio.
- Associação com a barra de habilidades.

Utilize o catálogo de habilidades existente como fonte de dados.

Não crie novas habilidades nem altere seus parâmetros de combate.

Caso o projeto possua um sistema de progressão ou árvore de habilidades, recrie sua representação visual.

Caso não exista, produza somente uma proposta visual isolada, sem implementar novas regras de progressão.

---

## ALPHA-UI-009 — Missões

Recrie o painel de missões conforme a referência.

### Estrutura

Menu lateral:

- Missões principais.
- Missões secundárias.
- Missões concluídas.
- Outras categorias existentes.

Área principal:

- Nome da missão.
- Descrição.
- Objetivos.
- Progresso.
- Recompensas.
- Estado atual.

Utilize indicadores visuais para objetivos pendentes e concluídos.

Integre a janela ao sistema de missões existente.

Avalie também um rastreador compacto de missão durante a gameplay, sem prejudicar a visibilidade do cenário.

Não crie missões fictícias nem altere suas recompensas.

---

## ALPHA-UI-010 — Configurações

Recrie a janela de configurações.

Organize as opções existentes em categorias:

- Gráficos.
- Áudio.
- Controles.
- Jogabilidade.
- Interface.
- Idioma, quando suportado.

Utilize componentes padronizados:

- Seletores.
- Sliders.
- Toggles.
- Botões.
- Campos de configuração.

Preserve o sistema atual de armazenamento das preferências.

Opções que ainda não possuem implementação funcional não deverão aparecer como configurações disponíveis na versão de produção.

Inclua, caso tecnicamente viável:

- Escala da interface.
- Opacidade dos painéis.
- Intensidade dos efeitos luminosos.
- Redução de efeitos visuais da HUD.

Essas novas opções deverão ser avaliadas antes de alterar o formato de configuração existente.

---

## ALPHA-UI-011 — Mapa e minimapa

Modernize a interface do mapa existente.

### Mapa principal

- Moldura angular azul.
- Navegação entre regiões.
- Zoom.
- Movimentação da visualização.
- Localização do personagem.
- Marcadores de interesse.
- Legenda.
- Indicadores de missões e portais, quando disponíveis.

### Minimapa

Avalie a modernização ou criação da representação compacta utilizando os dados existentes do mundo.

Preserve:

- Coordenadas.
- Transformações espaciais.
- Integração com o editor de mapas.
- Identificação de regiões.
- Dados reais do mundo.

Não substitua o mapa funcional por uma imagem estática gerada artificialmente.

A referência artística deverá influenciar apenas a apresentação gráfica.

---

## ALPHA-UI-012 — Integração e otimização

Após a implementação dos componentes, realize uma avaliação completa.

### Renderização

- Evite carregamento de imagens a cada frame.
- Utilize cache de assets.
- Evite alocações desnecessárias durante a renderização.
- Reutilize componentes e recursos gráficos.
- Avalie BufferedImage para elementos estáticos.
- Avalie a necessidade de pré-renderização de efeitos.
- Evite aplicar filtros luminosos custosos continuamente.
- Não utilize animações decorativas que comprometam o frame time.

### Responsividade

Valide a interface nas resoluções suportadas pelo projeto, considerando inicialmente:

- 1280 × 720.
- 1366 × 768.
- 1600 × 900.
- 1920 × 1080.
- 2560 × 1440.

Verifique:

- Sobreposição de elementos.
- Alinhamento.
- Centralização.
- Legibilidade.
- Escala dos ícones.
- Proporção das molduras.
- Comportamento em modo janela.
- Comportamento em tela cheia.

### Regressão funcional

Valide:

- Movimentação.
- Combate.
- Ataque básico.
- Ativação de habilidades.
- Cooldowns.
- Atalhos.
- Navegação por TAB.
- Abertura e fechamento de janelas.
- Interação com o inventário.
- Sincronização multiplayer.
- Atualização dos atributos.
- Sistema de missões.
- Mapa.
- Configurações.
- Launcher.

### Desempenho

Registre uma baseline antes do redesign e compare com os resultados posteriores.

Avalie:

- FPS.
- Frame time.
- Consumo de memória.
- Utilização de CPU.
- Tempo de abertura das janelas.
- Impacto de múltiplos painéis abertos.

Não declare ganhos ou ausência de regressões sem evidências.

---

## 4. Organização dos assets

Avalie a estrutura existente antes de criar novos diretórios.

Estrutura conceitual sugerida:

```text
assets/
  ui/
    theme/
    frames/
    borders/
    icons/
    slots/
    buttons/
    effects/
    portraits/
    hotbar/
    inventory/
    character/
    skills/
    quests/
    settings/
    map/
    logo/
```

Priorize:

- PNG com transparência para elementos gráficos.
- Molduras reutilizáveis.
- Separação entre elementos estáticos e dinâmicos.
- Ícones isolados.
- Textos renderizados pelo cliente.
- Assets em resolução adequada.
- Padronização de nomenclatura.

Não recorte indiscriminadamente a imagem conceitual para utilizar como interface funcional.

Caso sejam necessários assets artísticos específicos, produza um inventário contendo:

- Nome do arquivo.
- Dimensões.
- Formato.
- Transparência.
- Descrição visual.
- Estados necessários.
- Componente de destino.
- Referência de posicionamento.
- Prioridade.

Esses assets poderão ser produzidos posteriormente por um agente especializado em arte.

---

## 5. Estratégia de implementação

Adote uma migração incremental.

Avalie a possibilidade de manter temporariamente a interface antiga e a nova sob um mecanismo de seleção local, permitindo comparação, testes e rollback.

Não remova a interface antiga antes da homologação da substituta.

Utilize componentes reais do projeto desde o início da integração.

Tome decisões técnicas locais e reversíveis de maneira autônoma quando estiverem dentro do escopo aprovado.

Solicite aprovação somente quando houver:

- Alteração arquitetural significativa.
- Mudança de contrato entre cliente e servidor.
- Nova dependência.
- Alteração de persistência.
- Mudança nas regras de gameplay.
- Risco de perda de funcionalidade.
- Operação irreversível.
- Exigência explícita do Plano Diretor.

Documente as decisões técnicas tomadas.

---

## 6. Entregáveis

Utilize o padrão documental existente no Spirit Gate.

Produza, quando aplicável:

- ALPHA-UI-PLANO-DIRETOR.md
- ALPHA-UI-001-AUDITORIA.md
- ALPHA-UI-DESIGN-SYSTEM.md
- ALPHA-UI-INVENTARIO-ASSETS.md
- ALPHA-UI-MATRIZ-INTEGRACAO.md
- ALPHA-UI-CRITERIOS-ACEITE.md
- ALPHA-UI-BASELINE-PERFORMANCE.md
- ALPHA-UI-PLANO-ROLLBACK.md

Para cada tarefa implementada, registre:

- Objetivo.
- Alterações realizadas.
- Arquivos modificados.
- Decisões técnicas.
- Testes executados.
- Evidências visuais.
- Resultados.
- Pendências.
- Riscos.
- Procedimento de rollback.

Utilize comentários e Javadoc em português, respeitando os padrões do projeto.

---

## 7. Autorização inicial

Neste momento, está autorizada exclusivamente a execução da ALPHA-UI-001, incluindo inspeção, auditoria, planejamento e documentação.

Não está autorizada a implementação das tarefas ALPHA-UI-002 até ALPHA-UI-012.

Após concluir a auditoria, apresente:

1. Diagnóstico da interface atual.
2. Avaliação da viabilidade de reprodução da referência visual.
3. Estratégia técnica recomendada.
4. Componentes reutilizáveis.
5. Inventário dos assets necessários.
6. Riscos identificados.
7. Estimativa de complexidade por tarefa.
8. Ordem de implementação recomendada.
9. Proposta de implementação da ALPHA-UI-002.
10. Pontos que necessitam de aprovação.

Não inicie modificações na interface antes da aprovação do diagnóstico.

O objetivo final é transformar a interface atual do Spirit Gate em uma HUD profissional, modular, performática e visualmente fiel à referência aprovada, preservando integralmente os sistemas funcionais do MMORPG.