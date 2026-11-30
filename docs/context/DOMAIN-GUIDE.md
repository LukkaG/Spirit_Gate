# Referências de domínio

Extração literal das seções de domínio do AGENTS anterior à AGENT-OPT-002. Leia apenas a seção aplicável. Regras de HUD, assets, publicação e entregas formais permanecem obrigatórias; fatos históricos não provam o estado atual. Para autorizações Alpha posteriores, consultar CURRENT-STATE.md.

Plano Diretor original: `.task-checkpoints/CORUJAO-IX/TASK-223/user-directive.txt`, preservado integralmente. Seu plano técnico e gates estão em `docs/CORUJAO-IX-PLANO.md`. Não reler todo o histórico por microcorreção.

## 2. Identidade e visão do produto

- **Nome:** Spirit Gate.
- **Gênero:** MMORPG 2D, com exploração, progressão, combate e sistemas interativos de mundo.
- **Referências visuais e de jogabilidade:** RPGs 2D como Tibia e Ragnarok; certas propostas artísticas também se inspiraram em cenários de anime. Referências são diretrizes de estilo, não autorização para copiar material protegido.
- **Foco técnico:** multiplayer autoritativo, consistência entre cliente e servidor, pipeline de assets 2D, HUD, mapas e ferramentas de criação/atualização de conteúdo.
- **Modos existentes no histórico:** multiplayer, offline e Coop. Alterações na experiência multiplayer **não** devem afetar offline/Coop por acidente.

A visão de longo prazo envolve um jogo extensível, com clientes e servidores bem separados, ferramentas próprias de edição de mundo e mecanismos seguros de publicação/atualização de conteúdo.

## 3. Stack e arquitetura — fatos históricos sujeitos a verificação

| Aspecto | Contexto conhecido | Conduta do Codex |
| --- | --- | --- |
| Linguagem | Java 17 | Confirmar JDK e configuração do projeto antes de compilar. |
| Build | Maven | Ler os `pom.xml`; não presumir módulos, profiles ou comandos específicos. |
| Namespace histórico | `com.projetok` | Identificar pacotes reais antes de criar classes. |
| Cliente visual | Java Swing / Java2D | Reutilizar estruturas existentes; não migrar a UI para outra tecnologia. |
| Rede | Cliente + servidor TCP com autoridade no servidor; uso histórico de Kryonet | Inspecionar transporte, mensagens e compatibilidade reais. |
| Persistência | PostgreSQL no histórico do projeto | Verificar esquema, configurações, migrations e responsabilidades. |
| Protocolo multiplayer | **V6** no estado registrado em 31/10/2026 | Não regredir para protocolos de fases anteriores. |
| Edição de conteúdo | World Studio / World Studio Live | Não publicar, sincronizar ou promover conteúdo automaticamente. |
| Distribuição | Launcher/atualizador e pipeline de publicação | Considerar separadamente do runtime multiplayer. |
| IDE/ambiente | VSCode em Windows | Preferir instruções compatíveis com PowerShell, quando adequado. |

**Não invente diretórios, classes, comandos Maven ou contratos de protocolo.** Procure-os no código. Quando houver discrepância, trate este texto como *memória do projeto*, não como prova do estado atual.

### Separação de responsabilidades

- **Servidor autoritativo:** valida e mantém o estado compartilhado; não transfira decisões críticas de jogo ao cliente por conveniência.
- **Cliente:** interface, renderização, entrada do usuário, apresentação e comunicação com o servidor segundo contratos existentes.
- **Persistência:** mantém dados e saves conforme a implementação real; evite mudança de esquema ou formatos sem plano de compatibilidade e recuperação.
- **Ferramentas e publicação:** World Studio, launcher, canais de conteúdo e atualizações são subsistemas distintos; mudanças em um não implicam autorização para alterar os outros.

## 4. Estado histórico mais recente (Corujão VIII)

**Última referência recuperada: relatório de 31/10/2026.**

- O **Corujão VIII** abrangeu **TASK-213 a TASK-222**, além de adendos de HUD e janelas/hotkeys.
- O trabalho foi reportado como **integrado localmente** na build privada `0.222.0-private`.
- A referência histórica do Git apontava para a **branch `beco`**, mas o agente deve consultar a branch e o HEAD atuais — **não trocar de branch automaticamente**.
- Naquele registro, **não havia commit, push, release nem publicação oficial** das mudanças do Corujão VIII. Não tratar o trabalho como distribuído em produção.
- Foram reportadas mudanças visuais no **multiplayer V6**, com preservação dos modos offline e Coop, launcher e World Studio.
- Permaneciam **pendentes a homologação física**, os testes em rede/Radmin e a validação do launcher nativo.
- O áudio não estava totalmente homologado. **Volume geral e mute** eram os controles efetivos conhecidos; **não afirmar que existem controles independentes de música/efeitos** sem conferir a implementação.

**Cuidado com cronologia:** planos/relatórios anteriores podem mencionar protocolos V4 ou builds precedentes. Consulte a revisão mais atual do repositório, e não reintroduza convenções antigas em um código V6.

### Linha histórica útil (não é lista de tarefas a executar)

- Primeiras tarefas do projeto: criação de bases do jogo, renderização e pipeline de sprites, com validação incremental.
- Tarefas posteriores: evolução de cliente/servidor, mapas, gameplay, World Studio e ferramentas de publicação.
- **TASK-180:** histórico de sincronização/publicação de conteúdo, testes e rollback; consultar os artefatos do repositório antes de intervir nesse fluxo.
- **Corujão VI / TASK-181–200:** histórico de melhorias do ecossistema e ferramentas. Referências antigas ao protocolo V4 **não se sobrepõem** ao V6 atual.
- **Corujão VIII / TASK-213–222:** reformulação visual e operacional de HUD e janelas no multiplayer.

Não presuma que todas as tarefas numeradas do histórico estejam presentes, concluídas ou homologadas no checkout local. **Procure os relatórios e compare com o código.**

## 6. HUD, janelas e experiência visual

O estado visual buscado no **multiplayer V6** usa **azul navy e ciano**, com transparência efetiva em painéis internos e integração visual com a área do jogo.

### Layout de referência

- O **mundo renderizado ocupa toda a área da janela**.
- **Minimapa:** região superior direita.
- **HP e energia:** região inferior.
- **Perfil e inventário:** conjunto à esquerda; inventário em grade.
- **Hotbar:** área central inferior.
- **Missões, menu e configurações:** conjunto à direita.

### Restrições de interface

- Painéis internos devem ter **navy com alfa real** e contornos/detalhes **ciano**, preservando a identidade visual.
- As HUDs internas **não devem parecer janelas independentes nativas do Swing**: sem barra de título, moldura padrão e ícone da aplicação típicos de `JFrame`/`JDialog` para painéis do jogo.
- Preferir a infraestrutura de **painéis internos já implementada**; não criar uma segunda arquitetura de janelas.
- Manter interações existentes: abrir, fechar, arrastar dentro dos limites, recuperar foco do jogo e respeitar hotkeys.
- **Hotkeys específicas têm prioridade apropriada** sobre eventos genéricos de TAB/seleção, conforme o comportamento validado no projeto.
- Testar redimensionamento, sobreposição, transparência, foco, input e compatibilidade com a renderização do mundo.
- Não aplicar a nova HUD a offline/Coop apenas para padronizar aparência, sem solicitação.

**Antes de alterar HUD:** localizar os componentes efetivos e os adendos/relatórios da TASK-213 a TASK-222. Se a implementação atual divergir do histórico, documentar antes de modificar.

## 7. Sprites, animação e assets 2D

### Diretrizes artísticas

- Estilo de **pixel art 2D**, perspectiva top-down/3/4 quando pertinente, alinhada ao RPG retro.
- Grid histórico de **64 × 64 px** para sprites do personagem-base; **não presumir que todos os tiles do jogo tenham esse tamanho**.
- Pixel art nítida: evitar anti-aliasing, blur e gradientes aplicados automaticamente aos sprites.
- Preservar proporção, pivô, direção, timing e leitura visual do personagem.
- Arquivos finais com transparência quando o pipeline exige; o fundo cinza `#808080` já foi usado **apenas como apoio para recorte/edição**, não como requisito universal do asset final.
- Não esticar ou interpolar sprites de maneira que destrua a grade de pixels.

### Conjunto histórico de animações do personagem-base

| Ação | Direções | Quadros por direção |
| --- | --- | --- |
| Idle | frente, costas, esquerda, direita | 1 |
| Walk | frente, costas, esquerda, direita | 4 |
| Run | frente, costas, esquerda, direita | 4 |
| Punch | frente, costas, esquerda, direita | 3 |
| Hit/Damage | frente, costas, esquerda, direita | 2 |

Há também registro de um **template visual específico de 59 posições de 64×64**, com metadados de ação, direção, frame, duração e pivô e importação estrita do Aseprite, além de **fallback do loader** em casos de assets ausentes ou corrompidos. **Não confundir esse formato histórico específico com toda spritesheet do jogo.** Inspecionar o template/manifest e seus testes antes de editar.

### Regras para manipular assets

- Não sobrescrever imagens aprovadas sem backup/versionamento e objetivo claro.
- Não presumir que girar ou espelhar uma imagem substitui adequadamente um frame desenhado para outra direção.
- Validar dimensões, canais alfa, número e ordenação dos quadros, transparência e animação no jogo.
- Manter compatibilidade com o pipeline e os caminhos reais de assets do repositório.

## 8. Mapas, World Studio e publicação de conteúdo

O histórico inclui um **editor de mapas/World Studio**, evolução para **World Studio Live**, missões, movimentação, tiles/sprites, sincronização cliente-servidor, publicação e rollback.

Ao atuar nessas áreas:

1. Separar com clareza **edição local**, **validação**, **sincronização de preview**, **publicação** e **distribuição pelo launcher**.
2. Considerar formatos, IDs, referências, versões e compatibilidade cliente/servidor.
3. Proteger conteúdo publicado e permitir recuperação de versão quando o código oferecer suporte a isso.
4. Nunca publicar no canal `updates`, substituir manifest, liberar release ou executar rollback automaticamente.
5. Antes de propor mudanças, localizar os documentos TASK-180, TASK-181 e demais relatórios relevantes **se estiverem disponíveis no repositório**.
6. Para rotinas críticas de publicação, exigir testes concretos e plano de reversão.

## 10. Padrão de documentação de TASKs e Corujões

Quando o desenvolvedor pedir a criação de uma nova TASK, preparar um Markdown com:

```md
# TASK-XXX — Nome objetivo

## Contexto e motivação
## Estado atual verificado
## Objetivo
## Escopo incluído
## Fora do escopo
## Arquivos/módulos envolvidos (confirmados)
## Pré-requisitos e dependências
## Plano de implementação incremental
## Critérios de aceite
## Plano de testes
## Riscos e compatibilidade
## Plano de rollback
## Entregáveis e relatório final
```

Quando o pedido for um **Corujão** (pacote de múltiplas TASKs):

- Organizar tarefas com ordem de dependências e checkpoints.
- Preferir unidades pequenas, testáveis e reversíveis.
- Identificar tarefas executáveis pelo desenvolvedor como exercício, quando apropriado.
- Não misturar refactor amplo, mudanças de protocolo, redesign de UI e publicação em uma única etapa não verificável.
- Não atribuir IDs de TASK nem marcar tarefas como concluídas sem consultar o histórico atual.
- **Planejar não significa executar.** Só implementar o que o pedido autoriza.

## 13. Primeira ação recomendada ao iniciar uma sessão no repositório

Ao receber o pedido **"Faça um diagnóstico inicial do Spirit Gate"**, efetue apenas uma auditoria de leitura, sem código novo:

1. Informar branch atual, estado do Git, último commit e alterações locais (sem descartá-las).
2. Inventariar módulos Maven e pontos de entrada reais de cliente, servidor, World Studio e launcher.
3. Identificar como cliente/servidor negociam o protocolo vigente e onde estão os contratos.
4. Mapear a organização atual das HUDs e o estado das TASKs 213–222 pelos arquivos disponíveis.
5. Encontrar os testes, scripts de build, pipeline de assets e documentação de tasks.
6. Informar divergências entre este contexto e o checkout.
7. Propor **até cinco prioridades** de trabalho, com riscos e critérios de aceite.
8. **Parar após o diagnóstico e aguardar uma task concreta** para realizar edições.

---

**Lembrete final:** o Spirit Gate já tem sistemas e decisões acumulados. Seu papel não é "começar de novo" nem "melhorar tudo". É **evoluir cuidadosamente um projeto vivo**, tornando cada alteração compreensível, verificável e segura.
