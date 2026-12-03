# Guia por domínio

Use o [índice](INDEX.md) para localizar contratos e evidências do recorte. Consulte o [guia detalhado histórico](../archive/agent-opt-002/DOMAIN-GUIDE.md) na seção pertinente.

## HUD e assets

HUD multiplayer preserva mundo em tela inteira, navy com alfa/ciano, minimapa superior direito, HP/energia inferiores, perfil/inventário à esquerda, hotbar inferior central e missões/menu/configurações à direita. Reuse painéis internos, sem moldura nativa. Preserve arraste limitado, foco, hotkeys específicas sobre TAB genérico, transparência e resize. Valide input, sobreposição e renderização. Consulte adendos/TASK-213–222. Preserve offline/Coop.

Pixel art nítida, sem interpolação, blur ou antialiasing automático. Preserve pixel grid, pivô, proporção, direções e timing. Verifique frames, alfa e animação. Grid 64×64 e template de 59 posições são referências específicas do personagem/pipeline. Confira manifest e importação Aseprite. Preserve assets aprovados com backup/versionamento antes de substituição autorizada.

## Mapas e distribuição

Separe edição, validação, preview/sincronização, publicação e launcher. Preserve IDs, formatos, versões e recuperação. Consulte TASK-180/181, [atualizador](../ATUALIZADOR.md) e os gates aplicáveis. Publicação, troca de manifest e rollback publicados exigem autorização, testes concretos e reversão.

## Tarefas formais e diagnóstico

TASK inclui contexto verificado, objetivo, limites, arquivos, dependências, etapas, aceite, testes, riscos/compatibilidade, reversão e entregáveis. Corujão inclui ordem de dependências, checkpoints e gates. Consulte o plano formal e verifique IDs e histórico. Plano não ativa execução.

Diagnóstico inicial é leitura. Verifique Git, módulos/entradas, negociação, HUD, testes, build, assets e fontes das TASKs. Registre divergências e até cinco prioridades com risco/aceite. Aguarde tarefa concreta.
