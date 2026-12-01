# ALPHA-RESUME-PACK-001 — Retomada da Operação Alpha

01/12/2026 · SERVER/CRÍTICO · AGENT-OPT-002 · branch `beco` · HEAD `60312c0caa173738f3a015095443185569b9ef5b`.

## Escopo e preservação

Retomada local autorizada pelo pacote fornecido nesta sessão. Meta de produto: Alpha para 20–30 pessoas, 50 em estresse. **Capacidade operacional permanece TCP 2**; meta não é capacidade demonstrada. Aplicação 9/schema 1/revisão 2, NOT_DESTINED, contextos individuais, aplicações 6/7 e opt-in 8 preservados.

O checkout começou com alterações em `run_scale005_2.py`, `run_presentation_calibration.py`, os modelos/oráculos/testes 005.2/005.3 e três relatórios Alpha não rastreados. Foram preservados. `CURRENT-STATE` e `ACTIVE-TASK` ainda descreviam AGENT-OPT-002 e HEAD histórico; prevalecem o Git conferido e esta autorização. O status disponível do monitor não apresentava pendências/falhas; é registro histórico, sem comprovação de monitor ativo. Não foi iniciado/configurado monitor.

Evidência nova exclusivamente em `.task-checkpoints/ALPHA-RESUME-PACK-001/`. Referência congelada `SCALE-005.2-LOCAL/60312c0c`, reprovações antigas e fonte B1.3 original não foram editadas. Não houve instalação, infraestrutura externa, acesso a saves/banco pessoal, geração de arte, publicação ou operação Git de escrita.

| Task | Resultado desta retomada |
|---|---|
| 01 SCALE-005.4 | Instrumentos integrados e testados em diagnóstico; custo inconclusivo e N/P reprovado. Instrumento definitivo e campanhas bloqueados. |
| 02 B1.5/C1.1 | Reprodução temporal concluída em 7/8; gates locais atendidos em uma JVM por variante. Aceite integral permanece pendente. |
| 03 B2/B3 | Integração existente verificada e testes locais passaram; roteiro físico preparado. |
| 04 C2 | Endpoint existente verificado; especificação privada offline complementada e testada. Infraestrutura não ativada. |
| 05 C3 | Roteiro para LAN/Radmin/Cloudflare preparado; dois PCs não executados. |
| 06 C4 | Jornada técnica exercitada; staging e aceite portátil preparados em roteiro. Build Alpha portátil/launcher limpo não homologados. |

## TASK 01 — SCALE-005.4

### Implementação local

- `ScaleBoundaryHistogram`: 253 buckets, bordas exatas `L+1` para limites inclusivos e `33333000` para owner estrito. Formato `contract-boundary-v1` com bordas no payload; opção `spiritgate.scale.alignedHistogram`. Caminho histórico de 256 buckets permanece padrão no laboratório comum.
- `ScaleObservation`: buffer finito de 32768 registros, overflow explícito, identidade completa de contexto/destino; captura, lote real de codec, ciclo do owner, dívida, avanço de recibos e perda individual. Exportação pela supervisão, sem arquivo/rede no owner.
- `ScaleEventStream.diagnosticRecoveryStart`: leitura do início absoluto D, sem renovar/expirar recuperação. A expiração existente continua D+5 s.
- `ScaleEpisodeSimulator`: JVM servidora separada, owner existente 30 Hz; capturas 10/15/30 Hz; planos 3/2/1 episódios. Primeiro aquecimento saudável de 10 s antes da coleta global de 60 s; novos episódios aquecem dentro dessa mesma coleta. Ativação com barreira, duas identidades novas por episódio, exposição de 6 s para observar perda/continuidade e quiescência de 5 s com JVM viva. Não estende a coleta para completar cobertura.
- P deixa de ler após a barreira; R lê/valida frames e suspende aplicação/ACK de apresentação/páginas; L preserva leitura/aplicação/recibos e amostra apresentação a 2 Hz. Nenhum desses controles altera o cliente comum por padrão.
- Comandos `CLOCK`/`OBSERVE` pertencem somente aos pipes privados do processo de laboratório. **Nenhum opcode foi criado.** Cada CLOCK registra envio/retorno no gerador e marca monotônica do servidor: offset é intervalo, não igualdade entre nanoTime de JVMs distintas. Comprovantes e skew efetivo são preservados. O envelope de âncoras deve ser inspecionado; não é prova universal de ausência de deriva de relógio.
- `scale0054.py` e `run_scale0054.py`: análises por episódio e processo, mínimos 20/100 para p95/p99; composição serial restrita a P/R do mesmo perfil/fase/métrica/processo/versão. N/L conservam cobertura por episódio/identidade. Falhas individuais permanecem; soma usa dois participantes distintos no mesmo ciclo. Três réplicas são JVMs distintas, nunca três episódios da mesma JVM. Ausência, overflow, quiescência desconhecida e cobertura insuficiente bloqueiam aceite.

O caminho novo é diagnóstico e não emite autorização de campanha. O gate de custo permanece explícito até avaliação end-to-end. O runner histórico não foi convertido silenciosamente para o novo formato.

### Validação e reaproveitamento

Testes de bordas incluem vizinhos de cada corte, extremos inteiros e 10000 durações determinísticas. Testes Python verificam cobertura mínima, limites, relógios, incompatibilidade de histogramas, overflow e evidência ausente.

N/N e N/L 10 Hz históricos continuam válidos **nas condições e versão originais**. Não foram convertidos para 253 buckets, agregados com dados novos ou usados como prova automática de equivalência. Recortes de custo e episódios desta retomada não apagam reprovações anteriores. Reuso em novo aceite exige equivalência demonstrada entre observadores de referência e candidato; custo isolado não basta.

**Custo end-to-end: INCONCLUSIVO; instrumento não definitivo.** Foram executados três pares independentes N/N10Hz, ordem alternada, 10 s + 60 s, mesmos bytecodes/carga/JDK17 Linux, G1/heap256MiB/ActiveProcessorCount4. Controle com histograma antigo/observação desativada versus alinhado/observação ativada. Não se misturaram bins: `analyze_scale0054_cost.py` confronta intervalos separados.

| Par | p99 owner antigo, intervalo ms | p99 alinhado observado, intervalo ms | Orçamento relativo existente |
|---|---|---|---|
| 1 | [1,048576;1,310720) | [1,048576;1,310720) | Atendido conservadoramente |
| 2 | [1,048576;1,310720) | [1,310720;1,572864) | **Inconclusivo** |
| 3 | [1,048576;1,310720) | [1,048576;1,310720) | Atendido conservadoramente |

A ambiguidade relativa no segundo par não é resolvida pelos cortes absolutos do histograma novo. Diferenças de média do owner foram −10,3 / +9,8 / +31,2 µs; são descritivas, não estimativas causais do custo. Alocação adicional medida no owner: aproximadamente 0,55–1,64 MB por janela. Não descontar esse custo de resultados antigos.

Após a revisão, chamadas de observação passaram a ter guarda externa `if (ENABLED)`, e o buffer desativado não reserva 32768 posições. Esse reforço do caminho desativado foi compilado/testado na rodada final; **não foi reexecutado o controle de custo após esse hunk**. Logo os pares anteriores não certificam equivalência da revisão final, nem viram aprovação do instrumento.

**Diagnóstico N/P10Hz: FALHOU; expansão interrompida na primeira JVM.** Os três episódios couberam na coleta, com identidades próprias, dívida D observada, perdas individuais DEADLINE, aquecimento e quiescência observáveis. Na análise final:

- p99 de captura de P: **1,0367 ms**, 152 amostras equivalentes, acima de 1 ms; p95 0,4960 ms. Falhas de episódios 1/2 foram preservadas.
- Soma de captura: p99 1,1673 ms, 152 ciclos válidos; esse resultado não compensa falha individual.
- Codec P: **8 lotes**; p95/p99 inconclusivos. Pausar leitura reduz a observabilidade dos lotes reais; não fabricar lotes/amostras a partir de ticks.
- Captura N: 52/50/50 amostras por identidade/episódio; p99 permanece inconclusivo, sem juntá-las para preencher cobertura adversa ou saudável alheia.
- Owner global e lag p99 atenderam seus limites, mas houve sequência de atraso que reprovou o gate de `lagStreaks`. Continuidade completa de aplicação/comando/recibo após perda não foi demonstrada.
- Três quiescências de pelo menos 5 s tiveram contadores zerados e identidades de threads/sockets equivalentes à base. Não houve overflow do observador.

As perdas foram observadas aproximadamente D+5,0497 / D+5,0335 / D+5,0004 s. São instantes de observação, com atraso de agenda/coleta; **não estabelecem nova tolerância de 5 s + tick**. O prazo interno absoluto e seus testes determinísticos permanecem inalterados; tempestividade não foi homologada por esses timestamps.

O plano exige três réplicas independentes; aqui há **uma JVM com três episódios**, interrompida por reprovação. Réplicas restantes, células15/30Hz e soaks não foram executados. Evidências: `cost-01/`, `cost-analysis.json`, `episodes-10-NP-01/`, `episodes-final-analysis.json`.

## TASK 02 — B1.5 / C1.1

Adicionado `PresentationTemporalProbe` exclusivamente em fontes de teste. `--temporal-diagnostic` injeta o mesmo observador em cópias B1.3/candidato, sem tocar a referência original. Cada captura registra participante, ciclo do owner, início/fim monotônicos e CPU da thread quando disponível; eventos JFR finitos (teto 120000, overflow explícito). O intervalo JFR envolve a captura; seu instante de commit não é confundido com início do trabalho. JFR de perfil conserva eventos de GC/JIT para cruzamento temporal. Ausência de CPU retorna -1.

O runner registra `diagnosticOnly=true`; diagnóstico temporal não combina soak/teardown/scheduler. A preparação inicial detectou a diferença real entre B1.3 (um ponto de captura) e candidato (dois); recusou a âncora incompatível antes de compilar/medir. Tentativa preservada, corrigida com contagem específica por versão e destino novo `b13-temporal-02`.

Não há mudança no limite absoluto de captura de 1 ms, na aplicabilidade do gate ou na política própria das aplicações 7/8. **DEADLINE app9 não foi importado.** Diferença parede−CPU indica tempo não contabilizado em CPU, mas não identifica sozinha preempção, GC ou JIT. Atribuição causal exige coincidência dos intervalos e permanece limitada pela resolução do observador. Diagnóstico instrumentado não é benchmark de aceite.

**Diagnóstico temporal v2 concluído; calibração integral ainda pendente.** A preparação v1 permaneceu congelada, sem medição: o reforço CPU v2 mudou a assinatura de opções e o runner recusou sua retomada. Foi criada cópia nova `b13-temporal-v2`; apenas a ordem do callback diagnóstico e seu helper foram recompilados nas duas variantes. Fontes/classes/recursos são conferidos por hash antes da retomada; origem efetiva das classes foi verificada nos logs de carregamento.

O probe v2 registra bordas monotônicas antes/depois das leituras CPU e de `Event.begin`, permitindo distinguir o intervalo de CPU do intervalo físico da captura. JFR/CPU não são usados para subtrair pausas do gate de parede.

| Variante, uma JVM por linha | Captura peer1 p99 ms | Captura peer2 p99 ms | Gates locais do recorte |
|---|---:|---:|---|
| B1.3/app7 | 0,5054 | 0,3523 | Atendidos |
| Candidato/app7 | 0,5592 | 0,3636 | Atendidos |
| Candidato/app8 opt-in | 0,6401 | 0,4073 | Atendidos |

Cada processo produziu 1800 ciclos do owner e 1200 eventos de captura completos na janela medida, sem overflow. Duas capturas do peer2 B1.3 ultrapassaram 1 ms, insuficientes para reprovar seu p99 nesta rodada:

| Ciclo owner | Parede captura | CPU no intervalo delimitado | Intervalo sem CPU | Pausa GC sobreposta |
|---|---:|---:|---:|---:|
| 794 | 6,2827 ms | 0,4015 ms | [5,8816;5,8884] ms | 5,6996 ms |
| 2057 | 2,8565 ms | 0,2718 ms | [2,5848;2,5895] ms | 2,4459 ms |

Há correspondência temporal **nesta reprodução** e valores compatíveis com pausa, mas coincidência não prova causalidade exclusiva. Não há trace do escalonador do SO para atribuir preempção. GC/JIT disponíveis foram conservados no JFR; ausência de sobreposição registrada não exclui eventos que o perfil JFR não registrou. O analisador exclui capturas fora do início/fim dos 60 s e mantém CPU indisponível como desconhecida.

Isso **não explica retrospectivamente** as nove capturas históricas do peer1, nem elimina a reprovação histórica p99=1,0943 ms. A nova referência não repetiu a reprovação do p99 nesta única JVM; portanto não há evidência nova de reprovação persistente que sustente mudar a aplicabilidade do gate agora. A recomendação é **manter a política absoluta atual**, sem elevar 1 ms ou converter a referência em caracterização histórica. Eventual mudança de aplicabilidade permanece decisão humana separada se reprovações persistirem em recorte de aceite comparável. Não foram executadas matriz completa, soaks, heap prolongado ou homologação C1.1.

## TASK 03 — B2 / B3

Estado atual confirmado: `PresentationConsumer`, `PresentationChannel`, `LocalClient.presentationGame`, `RemoteTimeline`, `LightningProjectionRenderer` e integração no `RpgNetworkClientLauncher` já existem. Não foi criado segundo caminho gráfico ou sprite novo. Aplicação 8 continua experimental/opt-in.

Testes locais automatizados selecionados exercitam consumidor, TCP/EDT, coerência G/K/P, geometria dos quatro segmentos, movimento reduzido e autoridade Quatro Relâmpagos. Desenho em memória/headless comprova contratos automatizados; **não comprova homologação visual**.

Roteiro gráfico preparado para janela física, em rodada separada por aplicação:

| Cenário | Procedimento e evidência esperada |
|---|---|
| Movimento/interpolação | Dois participantes caminham, param e mudam direção; registrar estado recebido, apresentação remota, correções e continuidade. |
| Snapshots | Conferir o mesmo contexto/revisão e aplicação coerente do corte; após troca de região, não reapresentar máscara/corte antigo. |
| Combate/animações | Ataque básico e habilidades; animação corresponde ao evento autoritativo, sem dano decidido pelo cliente. |
| Quatro Relâmpagos | Conferir quatro fases de oito ticks, corpo físico fixo/sólido, intervalo [T,T+32), invulnerabilidade/controle finitos, reaparecimento no centro e quatro impactos autoritativos no terminal. Ocultação visual não equivale a intangibilidade. Não inventar `skillReappear`. |
| Movimento reduzido | Ativar opção existente; apresentação estática sem ecos móveis, preservando resultado e timings autoritativos. |
| HUD | Abrir/fechar painéis, hotkeys, recuperar foco, arrastar e redimensionar; observar transparência navy/ciano e mundo em toda a janela. |
| Regressão local | Abrir offline/Coop em rodada própria e conferir entradas/HUD já existentes. |

Campos de registro: build/hash, aplicação, revisão/contexto, cenário, resultado esperado/observado, evidência, responsável e horário. ART/UI deve reservar os mesmos componentes antes de editar HUD/assets; esta retomada não fez alterações nesses componentes. Janela física, conforto visual, foco real e dois PCs ficam **NÃO TESTADOS**.

## TASK 04 — C2

Verificado caminho existente `PrivateClientEndpoint` → factories 6/7 → `RpgNetworkClientLauncher --endpoint-config`. `iniciar-cliente-alpha.cmd`/`launch-local.ps1 -Mode PrivateClient -EndpointConfig ...` usam arquivo externo sem recompilar por troca de endpoint. Entrada Radmin permanece própria. App8 não é habilitada por esse arquivo; app9 não foi integrada ao launcher.

Preparador offline existente `tools/alpha_private_prepare.py` foi complementado com especificação revisável de aplicação privada: identidades individuais, MFA no provedor, revogação de dispositivos/sessões, encerramento do conector/jogo quando revogação imediata for necessária, destino /32 exclusivo TCP54557, bloqueio de identidades ausentes, demais destinos/portas, sem hostname público, IPv6 ou acesso a LAN residencial/SSH/banco. Isso é **especificação para revisão**, não payload API, firewall aplicado ou prova de bloqueio real.

Referência oficial consultada nesta retomada: [aplicações privadas](https://developers.cloudflare.com/cloudflare-one/access-controls/applications/non-http/self-hosted-private-app/) e [políticas de rede](https://developers.cloudflare.com/learning-paths/replace-vpn/build-policies/create-policy/). Não foi consultada/modificada conta Cloudflare. IP/interface isolada, identidades, matrícula/dispositivos e políticas efetivas não foram inventados.

Antes de ativação especificamente autorizada: demonstrar MFA, negar identidade ausente/não permitida/revogada, dispositivo não inscrito, outra porta/protocolo/destino, IPv6, rede residencial e serviços administrativos; verificar também fluxo já aberto após revogação. Validar regras anteriores e isolamento de saída do conector. Não executar varredura. **C2 permanece preparado offline; execução remota bloqueada por C1.1 e infraestrutura autorizada/validada.**

## TASK 05 — C3

Roteiro reproduzível preparado; nenhuma participação humana ou segunda máquina foi simulada.

1. Criar registro de rodada com data/fuso, modalidade, branch/HEAD/diff incluído, hashes servidor/cliente/assets, SO e JVM/runtime dos PCs A/B, revisão, aplicações, endpoint/porta e condições da rede. Identidades ficam no registro privado autorizado, nunca credenciais/token.
2. Conferir gates C1.1/C2 aplicáveis, dois computadores disponíveis e mesmo conteúdo. Selecionar **LAN**, **Radmin** ou **Cloudflare privado**; não misturar modalidades no resultado.
3. Entrar com dois participantes; conferir movimento de ambos, colisão nas duas telas, ataque, habilidades e quatro impactos; morte/respawn por meios legítimos, troca de região, retorno, desconexão e nova sessão. Não prometer continuidade de personagem/persistência na nova sessão.
4. Medir RTT da aplicação e distribuição p50/p95/p99, variação entre respostas/intervalos e continuidade. Usar diagnóstico existente com timestamps/nonce da aplicação; se não disponível na aplicação escolhida, marcar NÃO MEDIDO. ICMP pode descrever rede, nunca substituir latência de gameplay.
5. Registrar comportamento visual/foco/HUD, falhas de protocolo, desconexões previstas/inesperadas e revisão/contextos. Primeiro smoke; depois roteiro físico de 15 minutos; ensaios mais longos somente com gates correspondentes aprovados. Respeitar limites existentes de conexão, sem removê-los para alcançar duração.
6. Encerrar peers/processos da rodada, conferir listener/recursos e preservar logs. Não apagar saves, logs ou histórico. Repetir outra modalidade em nova rodada equivalente somente quando autorizada/disponível.

LAN/Radmin exigem dois PCs reais e infraestrutura existente; Cloudflare exige também autorização específica de ativação e negativas C2. **C3: NÃO EXECUTADO fisicamente.**

## TASK 06 — C4

Jornada existente confirmada no teste `Task210QuestJourneyTest`: entrada com dois personagens; região `forest`; viagem a `village`; interação com `elder`, missão `coop_slime`; retorno a `forest`, combate; progresso/recompensa individuais; retorno ao NPC, entrega, recusa de replay e continuidade da sessão. Teste usa fixture de conteúdo sintético e TCP real, não homologa o conteúdo visual da build portátil. A ordem real das regiões substitui a suposição de uma aldeia inicial.

O pedido atual autoriza progresso descartável no ensaio técnico; não requer decidir contas reais ou persistência experimental. Não foram integrados saves pessoais ou recuperação persistente.

Distribuição preparada por inspeção dos scripts existentes: `build-windows-portable.ps1` monta arena; `build-rpg-portable.ps1` cobre RPG offline; `build-coop-portable.ps1` cobre Coop; `build-world-studio.ps1 -Multiplayer` monta World Studio com launchers legados. **Esses pacotes não comprovam, por si, um Alpha portátil 6/7 com endpoint externo.** Não foi rebatizada build antiga. O launcher/updater fica em `tools/updater/`; nenhum canal updates foi escrito.

Preparação para staging local após os gates: diretório novo e versionado, runtime Java17 compatível, entrada cliente 6/7 e endpoint externo, servidor dedicado baseline técnico, recursos reais selecionados pelo pipeline existente e manifest de caminho/tamanho/SHA256. Conferir `jlink`/`jpackage` e módulos exigidos pelo pacote específico antes da geração; laboratório de medição/JFR não precisa ser distribuído ao jogador. Não executar scripts que escrevam em updates/publicação por consequência.

Aceite físico da distribuição ainda necessário: PC sem checkout/VSCode/Maven, extração limpa, abertura nativa, verificação de integridade (incluindo arquivo alterado), conexão/jornada, atualização local entre duas versões de ensaio, recusa de pacote inválido e rollback com peers encerrados. Preservar progresso descartável e conteúdo aprovado. **Launcher nativo, instalação limpa, atualização e rollback: NÃO TESTADOS nesta sessão.** Nenhuma build foi distribuída externamente.

## Comandos e evidências

Da raiz do workspace:

```powershell
python -B -m unittest discover -s tools/server_quality -p 'test_scale*.py' -q
python -B -m unittest discover -s tools -p test_alpha_private_prepare.py -v
python -B -m unittest discover -s tools/server_quality -p test_presentation_temporal.py -v
python -B -m unittest discover -s tools/server_quality -p test_b15_campaign.py -q
python -B tools/server_quality/run_quality.py --mode test --offline --tests ScaleBoundaryHistogramTest,ScaleEventStreamTest,ScaleTcpTest --output .task-checkpoints/ALPHA-RESUME-PACK-001/quality-01
python -B tools/server_quality/run_quality.py --mode test --offline --tests ScaleBoundaryHistogramTest,ScaleTcpWorkloadTest,ScaleTcpDeadlinesTest,ScaleConsumerIsolationTest,ScaleProtocolTest,PrivateClientEndpointTest,PresentationConsumerTest,PresentationClientTest,LightningProjectionRendererTest,Alpha002LightningTcpTest --output .task-checkpoints/ALPHA-RESUME-PACK-001/quality-02
python -B tools/server_quality/run_quality.py --mode test --offline --tests Task210QuestJourneyTest,Task208ProgressionTest,Task225ProjectileTcpTest,PrivateClientEndpointTest,Alpha002LightningSessionTest,PresentationTransportTest,PresentationProtocolTest,ScaleBoundaryHistogramTest --output .task-checkpoints/ALPHA-RESUME-PACK-001/quality-03
wsl -d Ubuntu -- bash .task-checkpoints/ALPHA-RESUME-PACK-001/prepare-linux.sh
wsl -d Ubuntu -- bash .task-checkpoints/ALPHA-RESUME-PACK-001/run-linux.sh
python -B .task-checkpoints/ALPHA-RESUME-PACK-001/prepare-temporal-v2.py
wsl -d Ubuntu -- bash .task-checkpoints/ALPHA-RESUME-PACK-001/run-temporal-v2.sh
python -B tools/server_quality/analyze_presentation_temporal.py .task-checkpoints/ALPHA-RESUME-PACK-001/b13-temporal-v2
python -B tools/server_quality/run_quality.py --mode test --offline --tests ScaleBoundaryHistogramTest,ScaleTcpTest,ScaleTcpDeadlinesTest,ScaleConsumerIsolationTest,ScaleReadWithoutApplyingTest --output .task-checkpoints/ALPHA-RESUME-PACK-001/quality-final
python -B .task-checkpoints/ALPHA-RESUME-PACK-001/final-checks.py
git diff --check
```

Resultados JVM: quality-01 **24**, quality-02 **72**, quality-03 **162**, quality-final **26**, todos zero falhas/erros/ignorados. Há testes repetidos entre seleções; não somar como casos distintos. Python SCALE: **47 passaram**; analisador temporal **3**; controlador B1.5 **3**; preparador privado **2**. O teste TCP novo de R comprova leitura real, aplicação congelada, dívida preservada e progresso do peer saudável, por condições observáveis, sem sleeps como prova de ordem.

Não foi executada suíte indiscriminada, exportador de imagens, persistência ou saves. AST Python e compilação Java17 dirigidas verificadas. PMD7.29 em onze arquivos Java selecionados: **213 alertas**, zero erros de análise/configuração; não é lint limpo. Alertas de volatile/threads, mapas confinados e utilitário de teste foram inspecionados; não houve supressão ou refatoração ampla. `git diff --check` passou. As árvores congeladas candidato/referência/driver foram reconferidas: **1037/1037/14 arquivos**, hashes íntegros.

Medição SCALE usou overlay recompilado do simulador após reforçar aborto de aquecimento, com base quality-03; a proteção de custo desativado foi testada depois em quality-final. As tentativas de preparação/retomada recusadas estão preservadas, não contadas como benchmark ou teste aprovado. Comandos que criam evidência recusam destinos usados; para reproduzir, escolher diretórios novos e ajustar os scripts correspondentes.

## Dependências, promoção e reversão

SCALE é independente das frentes B/C. SCALE-006 exige instrumentos/custo aprovados, células/repetibilidade/cobertura e campanhas/soaks pertinentes completos. B1.5/C1.1 depende do aceite quantitativo próprio 7/8; C2 remoto depende de C1.1 e segurança/infraestrutura reais; C3 depende de gates e dois PCs; abertura C4 depende de C3, conteúdo/jornada e distribuição homologados.

**Parecer SCALE-006: NÃO PROMOVER.** Não há prova de capacidade 20–30/50 nem autorização para elevar TCP2. Não iniciar soak para preencher lacunas de instrumento/cobertura.

Reversão localizada: retirar somente arquivos novos desta retomada e hunks de observação/histograma/supervisão, acessor diagnóstico de dívida, método R opt-in, opção temporal do runner e metadados privados MFA/revogação. Preservar os hunks pré-existentes 005.2/005.3, testes/relatórios anteriores, referência congelada e toda a evidência produzida. Não usar restore/reset/clean global.

Revisão independente `sg_reviewer` encontrou e levou à correção de flags não propagadas, prontidão, prova de continuidade, pooling saudável indevido, dois contextos do mesmo participante, pareamento de quiescência, intervalos CPU/parede e limite superior da janela temporal. **Parecer final: nenhum achado P0/P1/P2 remanescente no escopo revisado.** Revisão é estática; testes e limites estão separados acima. A skill `docs-sync` conferiu flags/assinaturas novas contra este relatório; revisão de texto manteve os status de implementado/testado/homologado distintos.

**Próxima etapa recomendada:** fechar as lacunas do instrumento 005.4 em recorte diagnóstico dirigido (precisão do custo relativo, cobertura real do codec P e continuidade), antes de retomar qualquer célula ou soak. Isso cabe na delegação local atual; mudar percentis, cobertura mínima, prazo, aplicabilidade de gate ou capacidade requer decisão específica. Não iniciar automaticamente nova campanha a partir deste relatório.
