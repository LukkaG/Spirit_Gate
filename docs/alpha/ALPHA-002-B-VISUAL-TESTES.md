# ALPHA-002-B-VISUAL — verificações da análise

Data: 19/11/2026. **Sem implementação; sem execução de Maven/JUnit, GUI ou TCP nesta frente.**

## Verificações executadas

Comandos de leitura executados no Projeto-K:

```powershell
git branch --show-current
git rev-parse HEAD
git status --short
git diff --stat
Get-Content docs/alpha/ALPHA-002-A-CONTRATO-VISUAL.md -Encoding UTF8
Get-Content docs/alpha/ALPHA-002-A-SERVER-RELATORIO.md -Encoding UTF8
Get-Content docs/alpha/ALPHA-002-A-SERVER-PENDENCIAS.md -Encoding UTF8
rg -n 'lightningFields|hidden|thunder_5' server/src/main/java/com/projetok/multiplayer/NetworkSkillPresentation.java
rg -n 'LightningField|void remove|void cancel|events.removeIf' server/src/main/java/com/projetok/rpg/RpgSkillEngine.java
rg -n 'record Event|record State' server/src/main/java/com/projetok/multiplayer/SkillProtocol.java
rg -n 'record Actor|record State' server/src/main/java/com/projetok/multiplayer/Protocol.java
rg -n 'thunder_5|thunder_2' assets/skills/rea-v1/manifest.properties
Get-Item assets/skills/rea-v1/thunder_5/*.png
```

Resultados: branch `beco`, HEAD `11f4cbe5cc4586e0ea2744f97951c671941f2491`; checkout inicialmente sem diferenças. Contrato e servidor presentes; ausência de evento de cancelamento confirmada. Manifesto de `thunder_5` REA com uma linha e seis frames por fase, arquivos presentes. Nenhuma imagem gerada, convertida ou alterada.

Verificação após escrever os entregáveis: `git status --short` mostrou somente os três documentos ALPHA-002-B novos; `git diff --exit-code` retornou 0 e `git diff --check` não apresentou saída. Esses dois comandos verificam arquivos rastreados, não o conteúdo dos documentos ainda não rastreados. Nenhum arquivo de produção rastreado foi modificado.

## Contagens e alcance da evidência

- Testes automatizados executados nesta frente: **0**. Não há contagem de dashes/cortes comprovada por teste novo.
- Leitura do servidor: laço de quatro impactos no terminal; não quatro impactos espaçados a cada oito ticks.
- Leitura do cliente: quatro cortes terminais com offsets de 70 ms; isso não comprova quatro dashes ou aceite visual.
- Os 242 casos reportados pela frente A são evidência histórica daquela entrega. Não foram reexecutados nem somados como testes desta frente.
- Nenhum ensaio em duas máquinas/Radmin, captura, teste de GUI, teste de resolução ou homologação visual foi realizado.

O gate impede implementar uma apresentação que alegue cancelamento seguro sem informação suficiente. Executar galerias existentes nesta etapa não resolveria o contrato e pode produzir arquivos de imagem, conforme incidente registrado pela frente A; nenhuma galeria foi executada.

## Matriz a executar após resolver o contrato

| Cenário | Evidência necessária |
| --- | --- |
| Execução válida | Corpo oculto somente na janela; coordenadas lógicas e minimapa preservados; quatro projeções e quatro cortes ordenados. |
| Retransmissão/atraso | Mesma execução não reinicia, terminal antigo não afeta a nova, evento expirado não oculta corpo. |
| Cancelamento com ator vivo | Confirmação autoritativa encerra ocultação e projeções antes do deadline, inclusive após transbordo do buffer. |
| Morte/saída/região/revisão/reconexão | Limpeza idempotente; contexto ou geração nova não herda ocultação. |
| Observador TCP | Mesma execução exibida sem depender de foco/input; delimitar suporte das aplicações 6/7. |
| Dano/paralisia | Somente eventos/estados autoritativos geram indicadores; animação não calcula contatos ou debuffs. |
| Redução de movimento e perda de frames | Quatro flashes limitados, expiração correta e nenhuma reprodução tardia em rajada. |
| Assets/direções | Seleção de linha de oito direções apenas onde suportada; fallback consistente para corpo/efeito sem essas linhas. |
| GUI e regressões | 1366×768, 1000×700, 640×480; foco/resize/fechamento, HUD/hotbar, demais 39 skills e fluxos relevantes. |

Planejar Maven/JUnit com JDK 17 e fontes/artefatos isolados antes da execução; selecionar testes sem exportadores de assets e sem acesso a saves/banco pessoais. Comandos de execução e resultados deverão ser registrados quando houver implementação autorizada. Homologação humana de timing/estética permanece necessária.
