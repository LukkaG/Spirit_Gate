# ALPHA-002-C2: preparação da conectividade privada

24/11/2026, America/Sao_Paulo. Pacote ALPHA-INFRA-PACK-001. **PREPARADO EM DOCUMENTAÇÃO; ATIVAÇÃO NÃO AUTORIZADA NESTA ENTREGA.** O gate C1.1 deve ser atendido antes do acesso remoto. Nenhuma conta, túnel, rota, política, credencial ou instalação foi criada.

## Escopo e estado inicial

Inspeção da branch `beco`, HEAD `11f4cbe`, com alterações B1–C1 preexistentes preservadas. Referência funcional: `ALPHA-002-C1-RELATORIO.md`; novas medições pertencem ao relatório C1.1. Esta frente prepara a arquitetura, configuração e operação, sem homologar Cloudflare ou duas máquinas físicas.

O servidor dedicado já aceita `--bind`, `--port` e `--allow-lan`. O construtor de `LocalSimulationServer` recusa wildcard, endereço público e privado sem opt-in. A porta padrão é 54557; aplicações 6/7 dependem de `--baseline-content`; aplicação 8 permanece desligada nesse inicializador. Não há autenticação de contas. O baseline tem recompensas sintéticas e não representa automaticamente o mundo publicado.

## Modalidades consultadas

| Modalidade | Adequação e condição |
| --- | --- |
| A. `cloudflared access tcp` em cada cliente | Encapsula TCP em WebSocket e pode encaminhar ao `tcp://127.0.0.1:54557` do host. Mantém o listener Java em loopback, mas a documentação recomenda Client-to-Tunnel para conexões duradouras. Exige hostname publicado protegido por Access e `cloudflared` no cliente; não é um socket TCP binário exposto por um túnel HTTP comum. |
| B. Cloudflare One Client + rede privada + `cloudflared` | Recomendada para o primeiro ensaio controlado. Clientes inscritos alcançam somente uma rota de host `/32`, com políticas por identidade, IP e porta. A conexão pode cair se o conector reiniciar; medir essa trajetória e a reconexão de jogo. Exige destino privado alcançável pelo conector. |
| C. Cloudflare Mesh | Alternativa gratuita em beta, com TCP ponta a ponta. O nó exige Linux; o guia atual indica mínimo de 3 vCPU. Não encaixar essa alternativa silenciosamente nas propostas Lightsail de 2 vCPU. Avaliar separadamente se os ensaios de B mostrarem interrupções impeditivas. |

Fontes oficiais: [protocolos publicados](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/routing-to-tunnel/protocols/), [comparação de conectores](https://developers.cloudflare.com/learning-paths/replace-vpn/connect-private-network/connection-methods/), [plataforma Mesh](https://developers.cloudflare.com/mesh/platform/) e [requisitos Mesh](https://developers.cloudflare.com/mesh/get-started/). Consultados também via Context7 `/cloudflare/cloudflare-docs`.

O plano Zero Trust Free informa até 50 usuários, preço de USD 0 e retenção padrão de logs de até 24 horas. Isso confirma uma modalidade gratuita para preparação; não comprova elegibilidade/recursos de uma conta concreta, SLA, banda garantida ou desempenho do jogo. O servidor continua hospedado no computador do responsável. Domínio eventualmente necessário à modalidade A, energia e internet não estão incluídos nessa gratuidade. Não há contratação de Spectrum, Workers ou containers. [Planos Cloudflare](https://www.cloudflare.com/plans/).

## Arquitetura proposta e decisão de bind

```text
Jogador individual inscrito no One Client
  -> Cloudflare Gateway: identidade autorizada + TCP + IP_DO_ENSAIO:54557
  -> Cloudflare Tunnel outbound-only
  -> conector no ambiente isolado
  -> servidor Spirit Gate, aplicações 6/7, máximo de dois participantes
```

Na modalidade B, `127.0.0.1` do jogador é o próprio computador dele. Uma rota privada não transforma esse endereço no loopback do servidor. Portanto, preservar loopback exigiria uma adaptação de encaminhamento local a ser avaliada, ou escolher A com sua limitação de duração. A proposta mínima para B utiliza a opção de bind privado já implementada, em uma interface isolada existente, após autorização da ativação e revisão do firewall. Não se propõe alterar o protocolo ou permitir bind público.

Exemplo de planejamento: `10.254.77.2/32`. Esse IP não foi atribuído nem confirmado livre. O operador deve escolher um endereço RFC1918 realmente presente no ambiente isolado e verificar conflito com a rede dos convidados. Não anunciar `/24`, rede residencial, `0.0.0.0/0`, loopback ou redes de administração. Se não houver interface apropriada, registrar bloqueio e obter autorização antes de criá-la.

## Configuração reproduzível proposta

Após C1.1 e autorização específica para instalar e operar Cloudflare:

1. Criar ou selecionar organização Free sob controle do responsável, conferir cobrança e cadastrar identidades individuais pelo provedor de identidade escolhido. Usar MFA quando suportado pelo provedor. Inscrição de dispositivos deve permitir somente a lista explícita de convidados; nenhuma regra `Everyone`.
2. Criar um túnel exclusivo para o ensaio, com credencial de execução limitada a ele. Não publicar aplicações HTTP, SSH ou administração. Associar somente `IP_DO_ENSAIO/32` a esse túnel.
3. Ativar proxy TCP no Gateway e colocar somente esse `/32` no perfil de Split Tunnels Include dos convidados. Conferir DNS e dependências de autenticação do perfil conforme o guia; não copiar uma inclusão genérica de `10.0.0.0/8`.
4. Criar as políticas da tabela abaixo antes de iniciar o conector. Revisar políticas globais já existentes e sua precedência para evitar um Allow mais amplo acima das restrições.
5. Aplicar firewall no host/ambiente isolado que permita somente o caminho do conector para TCP 54557. Bloquear os demais acessos ao host. O servidor não autentica contas e pode receber tentativas locais fora do túnel se o host não estiver isolado.
6. Conferir listener e hash do JAR antes de conectar jogadores. Iniciar o conector somente depois da verificação local e dos testes de recusa.

| Ordem relativa no Gateway Network | Correspondência | Ação |
| --- | --- | --- |
| Primeira | Identidade em lista explícita de convidados E destino `IP_DO_ENSAIO/32` E protocolo TCP E porta 54557 | Allow |
| Seguinte | Todo destino privado do ambiente de ensaio, incluindo o `/32`, outras portas e serviços administrativos | Block |

Nenhum Allow deve abranger SSH, banco, World Studio, métricas ou a LAN residencial. O bloqueio final também alcança identidades não listadas e tráfego sem identidade. Não confiar apenas no filtro de inscrição: um usuário inscrito pode continuar não autorizado ao jogo. Como proteção adicional, não criar rotas para os outros hosts. Políticas Gateway não garantem ausência de um SYN ao destino; o firewall de origem e o isolamento permanecem necessários. [Configurar rota privada](https://developers.cloudflare.com/learning-paths/replace-vpn/connect-private-network/cloudflared/), [política explícita e catch-all](https://developers.cloudflare.com/learning-paths/replace-vpn/build-policies/create-policy/), [ordem de aplicação](https://developers.cloudflare.com/cloudflare-one/traffic-controls/order-of-enforcement/).

## Operação preparada, sem execução

Os comandos seguintes são exemplos para operador autorizado, em Linux isolado, com JAR e checksum gerados pelo smoke. Caminhos `/srv/spiritgate/...` são proposta de implantação, não diretórios existentes do checkout. Confirmar Java 17 e o checksum no diretório do artefato antes de iniciar:

```bash
sha256sum -c spiritgate-c1-test.jar.sha256
```

Prosseguir somente com retorno zero. Para B, após bind privado/firewall aprovados:

```bash
java -Xms64m -Xmx256m -XX:+UseG1GC \
  -Djava.awt.headless=true -Dfile.encoding=UTF-8 \
  -Duser.home=/srv/spiritgate/runtime/home \
  -Dspiritgate.logs.dir=/srv/spiritgate/runtime/logs \
  -jar /srv/spiritgate/current/spiritgate-c1-test.jar \
  --baseline-content --bind 10.254.77.2 --allow-lan --port 54557
```

Substituir o IP exemplificativo pelo endereço validado. As pastas de home/logs devem existir e ser exclusivas do usuário sem privilégios. Heap de 256 MiB é apenas ponto de partida de ensaio herdado de C1, sem dimensionamento comprovado. `--run-seconds 30` pode limitar o smoke, mas não é adequado às sessões C3 de 15/60 minutos. Não usar `--no-synthetic-rewards` junto do baseline, combinação recusada no código.

Para conector previamente instalado, versão com `--token-file` suportado e túnel remoto já aprovado:

```bash
cloudflared tunnel --metrics 127.0.0.1:20241 run \
  --token-file /srv/spiritgate/secrets/tunnel-token
```

O arquivo deve ser legível somente pelo usuário do conector. Nunca copiar seu conteúdo para a linha de comando, Git, relatório, captura ou log. `--token-file` exige cloudflared 2025.4.0 ou posterior; conferir o binário realmente instalado. Métricas ficam em loopback. [Parâmetros oficiais](https://developers.cloudflare.com/tunnel/reference/run-parameters/) e [observabilidade](https://developers.cloudflare.com/tunnel/observability/).

Rotina de saúde: verificar processo Java vivo, mensagem baseline/aplicação8, listener exatamente no IP autorizado:54557, ausência de falha do owner e conexão funcional por peer compatível; TCP conectado sozinho não prova bootstrap saudável. Conferir conector saudável no painel e endpoint local de métricas. Em Linux, `ss -ltnp` permite conferir listeners; no Windows, `Get-NetTCPConnection -State Listen` serve à inspeção. Guardar logs separados do Java e conector em diretório da rodada, com tokens e identidades redigidos antes de compartilhar.

Falha do conector: suspender convites, preservar logs e medir impacto nos dois peers antes de reiniciar; não reiniciar indefinidamente. Falha do owner: encerrar Java, confirmar saída e porta liberada, preservar logs e reiniciar somente o mesmo artefato verificado em rodada nova. A política de progresso continua descartável neste baseline; restart não promete recuperação de personagens.

Revogação: retirar a identidade do Allow e da inscrição, revogar dispositivos/sessões associados e testar nova tentativa. Como não foi comprovado que uma alteração encerra imediatamente fluxos já estabelecidos, encerrar o conector e as sessões do jogo quando a revogação exigir efeito imediato. Para incidente de token, parar todas as réplicas, rotacionar a credencial pelo painel, substituir o arquivo protegido e revalidar recusa antes de retomar. A rotação e as operações no painel precisam de autorização.

## Endpoint gráfico: limitação real

`LocalClient.gameplay` e `LocalClient.skillGame` recebem endereço/porta externamente e aceitam LAN privada com opt-in; não exigem recompilar para trocar esses parâmetros. Porém, o `main` de `RpgNetworkClientLauncher` escolhe os caminhos legados de coop/cosméticos/combate/revisão e não oferece uma entrada CLI de criação 6/7. Os launchers gerados por `tools/build-world-studio.ps1` têm argumentos de exemplo fixos. `RadminSessionPanel` oferece IP/porta na UI, mas exige `26.x.x.x` e adaptador Radmin para a entrada de skills. `tools/launch-local.ps1` não acrescenta configuração de endpoint para esse fluxo.

Consequência: o transporte pode ser ensaiado headless pelos factories existentes; a entrada gráfica 6/7 via Cloudflare permanece pendente. Preparar configuração externa para ela exige mudança focalizada posterior, preservando o modo Radmin; não basta orientar o convidado a executar o main antigo ou informar um IP Cloudflare na tela Radmin. Nenhum launcher ou Java foi alterado nesta frente.

## Plano de aceite, revisão e reversão

Execuções remotas ainda pendentes: dois convidados distintos; identidade inscrita sem permissão; identidade revogada; dispositivo não inscrito; tentativa em porta diferente de 54557; tentativa em outro host/serviço; sessão de 15 minutos; proximidade dos 30 minutos atuais; 60 minutos operacionais com reconexão prevista; interrupção do conector; retorno sem estado visual residual. Registrar RTT/jitter do jogo e hashes sem confundir saúde do túnel com saúde do owner. Não testar portas de redes alheias.

Nesta frente foram feitas inspeção estática e consulta de fontes oficiais. Zero conexões Cloudflare e zero homologações físicas executadas. Revisão independente desta documentação fica registrada no fechamento do pacote; a publicação do documento não equivale à aprovação da arquitetura em produção. O critério de gratuito está documentado; acesso restrito efetivo, recusa, revogação, TCP remoto e configuração operacional reproduzida permanecem **NÃO TESTADOS**.

Rollback futuro: bloquear acesso no Gateway, parar conector e clientes, enviar SIGTERM ao processo Java específico, aguardar e confirmar listener fechado. Remover somente rota `/32`, regras e inscrição específicas do ensaio após preservar evidências. Retornar bind ao loopback antes de retomar testes locais. Não apagar organização, políticas compartilhadas, logs ou serviços de terceiros.

Arquivo criado nesta frente: somente este relatório. Reversão documental: remover apenas este arquivo se não houver trabalho posterior dependente; preservar evidências. **Gate C2: PREPARADO; ATIVAÇÃO BLOQUEADA POR C1.1 E AUTORIZAÇÃO EXPLÍCITA.**

## Retomada local de 25/11/2026

**IMPLEMENTADO LOCALMENTE; CLOUDFLARE NÃO ATIVADA.** O diagnóstico de entrada gráfica pendente acima descreve o checkpoint anterior. Agora `PrivateClientEndpoint` lê arquivo UTF-8 externo; `RpgNetworkClientLauncher --endpoint-config arquivo.properties` usa os factories6/7 existentes. `iniciar-cliente-alpha.cmd` encaminha ao modo `PrivateClient` de `tools/launch-local.ps1`. Radmin continua pela entrada existente. Aplicação8, endereço público, DNS, opções desconhecidas e porta remota diferente de54557 são recusados. Loopback aceita porta efêmera para testes. O endpoint é configuração de conexão, sem autenticação interna.

Copiar `tools/private-client.properties.example` para arquivo local, preencher `host` com o IPv4 real aprovado e nome individual. O modelo deixa host vazio para impedir conexão acidental. `application=6` ou `7`; os demais campos usam catálogos atuais. Executar da raiz:

```powershell
.\iniciar-cliente-alpha.cmd caminho\cliente.properties
```

O launcher de desenvolvimento conserva o cache por fingerprint de fontes/recursos de `compile-local.ps1`. Alterar somente o properties não recompila. Esse fluxo ainda depende de checkout/classes/JDK; não é evidência de pacote portátil limpo. Não foi aberta GUI durante os testes.

Validação inicial: `python -B tools/server_quality/run_quality.py --mode test --offline --tests PrivateClientEndpointTest,FinalNetworkIsolationTest,RadminAccessTest --output .task-checkpoints/ALPHA-INFRA-RETOMADA-20261125/c2-tests-02`: **6 testes, zero falhas/erros/ignorados**. Inclui bootstrap TCP simultâneo6/7, recusas de configuração e regressões Radmin/isolamento. Sintaxe PowerShell conferida. Não somar a repetição01 ao total final. Revisão independente identificou necessidade de cobrir preparo de recursos do main gráfico; o resultado final está no consolidado de retomada.

Depois da revisão, `prepareConnection` passou a ser o caminho comum ao SwingWorker e ao teste headless. Catálogo opcional ausente permite somente seleção `none` com aviso de fallback; acessórios selecionados exigem catálogo, e um catálogo instalado inválido não é ignorado. Nova rodada com a mesma seleção de classes e destino `c2-tests-03`: **8 testes passaram, zero falhas/erros/ignorados**. Este é o total final da C2 nesta retomada; as rodadas anteriores não são somadas. Recursos e TCP6/7 foram exercitados sem janela Swing, portanto a apresentação física continua pendente.

`tools/alpha_private_prepare.py` prepara offline políticas, tabela nftables para revisão, script de startup e encerramento por Ctrl+C/SIGTERM, além de checksums dos arquivos gerados. Recebe `--config` e `--output`, sem executar comandos de rede ou instalar dependências. Modelo `tools/alpha-private.config.example.json` tem endereços/caminhos/identidades vazios. Preencher somente depois de identificar interface isolada, IP real atribuído, origem efetiva do conector, identidades individuais e SHA do JAR aprovado. `route` deve ser exatamente `serverIp/32`; porta exclusiva54557. Saída deve ser diretório novo. Nunca inserir token no JSON; informar apenas caminho protegido para arquivo do token.

O gerador produz `policies-review.json` como especificação para revisão humana, não payload API. A política Allow é identidade explícita E IP/32 E TCP E54557, seguida de Block para RFC1918. Rever regras globais e IPv6; não criar rotas para outros hosts. Split Tunnels inclui somente o /32. O proxy TCP Gateway deve estar ativo para as políticas terem efeito. Fontes oficiais reconferidas em25/11 via Context7 e web: [políticas](https://developers.cloudflare.com/learning-paths/replace-vpn/build-policies/create-policy/), [proxy](https://developers.cloudflare.com/cloudflare-one/traffic-controls/proxy/), [token-file](https://developers.cloudflare.com/tunnel/reference/run-parameters/).

`firewall-review.nft` restringe entrada/forward na interface isolada e destino do servidor em qualquer interface; precisa de revisão/sintaxe no host antes de qualquer aplicação autorizada. Não substitui isolamento de saída do conector nem bloqueio de IPv6/rede residencial no ambiente hospedeiro. Condição de ativação: conector em VM/namespace/interface com isolamento efetivo, sem rota utilizável para LAN residencial/administração; não usar diretamente a LAN doméstica. Se o IP de origem observado diferir do configurado, corrigir a configuração antes da ativação. Nenhum nft/sysctl/rota do host foi alterado.

O script gerado exige `--activation-authorized`, checksum correto, token600 pertencente ao usuário, endereço atribuído à interface e suporte `--token-file`. Inicia Java sem aplicação8 e aguarda confirmação humana `ORIGIN_VERIFIED` de bootstrap/listener/firewall/políticas antes de iniciar conector; encerra ambos quando um sai ou por Ctrl+C. A flag não concede autorização: somente usar depois de C1.1 aprovada e autorização específica real. Heap256MiB continua ponto inicial de ensaio, sem dimensionamento comprovado. Nenhum script gerado foi executado com conector real.

Negativas obrigatórias antes de convidados: identidade não permitida/ausente/revogada; dispositivo não inscrito; TCP em porta diferente54557; UDP para destino; outro destino privado; serviço administrativo e LAN residencial inacessíveis. Testar somente alvos do ensaio autorizados, sem varredura. Guardar decisão Gateway, horário, resultado de tentativa e observação na origem; SYN observado sozinho não prova bypass, pois o proxy estabelece conexão própria antes de filtrar. Refazer tentativa nova após revogação e observar também sessão já aberta. Para revogação imediata, remover Allow/inscrição, revogar sessões/dispositivo e encerrar conector/jogo; não prometer que editar uma regra isolada elimina todo fluxo existente.

**Pendências reais:** escolher IP/interface/isolamento e identidades; aprovação C1.1; autorização específica para instalação, organização, túnel e acesso; aplicar/revisar firewall/políticas e executar negativas. Zero desses itens foi rotulado como testado por existirem templates. Reversão local: somente arquivos/hunks novos de endpoint e preparação; preservar histórico, Radmin e demais alterações anteriores.
