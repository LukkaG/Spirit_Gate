# ALPHA-002-C3: roteiro de homologação multiplayer remota

24/11/2026, America/Sao_Paulo. Pacote ALPHA-INFRA-PACK-001. **PREPARADO; HOMOLOGAÇÃO BLOQUEADA.** C1.1 não aprovada, C2 sem ativação autorizada e nenhuma sessão em duas máquinas executada.

## Escopo e estado verificado

O transporte headless aceita dois peers 6/7; aplicação 8 continua experimental e desligada no inicializador dedicado. A entrada gráfica 6/7 independente de Radmin ainda precisa da adaptação descrita em C2. Dois clientes de teste na mesma máquina não comprovam este aceite. Nenhum Java, launcher, asset ou configuração de rede foi modificado nesta frente.

O responsável deve reservar dois computadores físicos e uma janela acompanhada somente depois de C1.1 aprovada, políticas C2 testadas e ativação explicitamente autorizada. Este roteiro não solicita criar túnel ou distribuir build agora.

## Registro obrigatório da rodada

Preencher antes de conectar: identificador da rodada; data/fuso; branch/HEAD e identificação das alterações locais incluídas; hashes SHA-256 do servidor, clientes e manifest de assets; SO/JDK/runtime de cada PC; revisão do mundo; aplicações negociadas; versão/modalidade do conector; destino privado/porta; cadência de snapshots; mecanismo de coleta. Não registrar tokens, senhas, e-mail pessoal ou IP residencial em relatório compartilhado. Anotar identidades de teste pseudonimizadas A/B e IDs efêmeros somente nas evidências restritas necessárias.

Cada passo deve receber `PASSOU`, `FALHOU` ou `NÃO EXECUTADO`, com horário e evidência. Planilha vazia ou exemplo não conta como resultado. Registrar a reprodução completa de falhas e interromper a expansão se houver P0/P1 impeditivo.

## Sequência física de aceite, ainda não executada

| Etapa | Ação dos operadores | Oráculo/evidência |
| --- | --- | --- |
| Segurança | Convidado permitido; depois identidade sem permissão, revogada e dispositivo não inscrito; tentativas só em destinos do ensaio | Permitido apenas TCP do jogo no host aprovado; recusa dos demais; registrar política efetiva sem segredos |
| Bootstrap | A e B conectam simultaneamente com aplicações 6/7 | Dois IDs distintos, mesma revisão, mundo pronto e máximo de dois peers; sem ficha privada cruzada |
| Movimento | Ambos movem e param, cruzam regiões e obstáculos conhecidos | Observador vê posição coerente; colisão e limites autoritativos preservados; sem comando preso |
| Combate | Ataque básico, dano, cura, morte e revive em cena aprovada | HP/estado coerentes nos dois PCs; um resultado autoritativo, sem duplicação; não alterar números para facilitar teste |
| Habilidades | Percorrer catálogo aprovado com condições de energia/cooldown legítimas | Aceite/recusa coerentes; documentar quais das 40 foram realmente exercitadas |
| Quatro Relâmpagos | Usar thunder_5, observar origem e terminal; repetir cancelamento legítimo e desconexão durante execução | Corpo fixo/sólido na origem; ocultação visual finita; invulnerabilidade conforme contrato; quatro impactos só no terminal; cancelamento sem dano tardio; retorno visual e ausência de resíduo |
| Reconexão | Fechar A; B observa saída; A reconecta; depois inverter papéis | Nova sessão/ID sem entidade antiga nem autorização de comandos antigos; nenhuma promessa de recuperar progresso |
| GUI | Launcher, sprites, HUD, minimapa, animações, hotkeys, resize e Alt+Tab | Foco recuperado, teclas liberadas, painéis dentro da área e sem invisibilidade permanente; registrar resolução/escala |
| Encerramento | Fechar cliente, conector e servidor conforme roteiro controlado | Workers encerrados, owner sem falha inesperada, listener fechado; preservar logs |

A aplicação 8 exige rodada separada e entrada experimental autorizada: verificar os quatro segmentos, fase corrente sem replay, coerência G/K/P, frescor e restauração visual sob atraso. Não usar 8 como substituto de 6/7 não homologadas. Morte/cancelamento durante a execução devem usar caminhos legítimos do contrato; não inventar comando público de cancelamento ou remover invulnerabilidade para produzir a cena.

## Duração e rede

Primeiro 15 minutos estáveis. Depois ensaio próximo de 30 minutos e sessão operacional de 60 minutos, com transição planejada. O servidor tem teto de aproximadamente 30 minutos por conexão verificado ao receber frames, leitura ociosa de 5 s e limite de mensagens. Não remover esses limites. Uma sessão operacional de 60 minutos pode envolver novas conexões; não rotular reconexão como continuidade de personagem ou persistência.

Registrar desconexões previstas e inesperadas com timestamps de ambos os lados, revisão/IDs antes e depois. RTT e jitter devem vir de timestamps/nonce correlacionados ou instrumentação aprovada do canal; ping ICMP isolado não mede resposta do jogo. Para atraso percebido, registrar entrada, aceite/estado recebido e quadro exibido separadamente quando houver instrumentação. Se a medida não estiver disponível, marcar `NÃO MEDIDO`, sem estimar pelo olho.

Comparar LAN local, Radmin e Cloudflare somente quando disponíveis, em janelas separadas com mesma cena, duração, build e cadência. Registrar p50/p95/p99 de RTT/intervalos recebidos, variação, filas, desconexões e erros de protocolo. Não atribuir automaticamente atraso de renderização ao túnel. A capacidade continua dois participantes.

## Entrega, revisão e reversão

Anexar logs de servidor/clientes/conector e métricas por rodada; evidência gráfica é opcional e depende do ensaio humano, não foi gerada por testes backend. Aceite requer dois PCs efetivos, comunicação estável, sem divergência autoritativa, invisibilidade persistente ou falha crítica e reconexão dentro do contrato.

Nenhum cenário desta tabela foi executado remotamente nesta entrega. Revisão independente do roteiro integra o fechamento do pacote. Riscos: entrada gráfica, identidade de conta ausente, progresso descartável, comportamento do conector e expiração de conexão ainda não homologados.

Rollback do ensaio futuro: suspender convidados, negar acesso e parar conector; fechar clientes/servidor específico, conferir listener e preservar evidências. Voltar à build local anterior verificada com peers encerrados; não alterar saves ou políticas compartilhadas. Reversão atual: somente este relatório novo, sem retirar evidências.

**Gate C3: BLOQUEADO.** Após C1.1/C2 e entrada gráfica preparadas, o próximo requisito humano é executar este roteiro nos dois PCs e devolver os resultados, sem substituir observação física por JUnit.
