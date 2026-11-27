# ALPHA-INFRA-VPS: preparação da futura migração

24/11/2026, America/Sao_Paulo. Pacote ALPHA-INFRA-PACK-001. **ADIAR MIGRAÇÃO POR BLOQUEIO TÉCNICO.** Linux/desempenho C1.1 e homologação remota C3 devem fornecer evidência antes de dimensionar ou contratar. Nenhum recurso AWS foi criado, nenhuma conta foi acessada e nenhum serviço foi instalado.

## Escopo e justificativa

Esta preparação independente compara os planos solicitados e descreve uma implantação futura verificável. Branch `beco`, HEAD `11f4cbe`, trabalho local B1–C1 preservado. A proposta mantém Java 17 headless, autoridade, aplicações 6/7, dois participantes e acesso privado. Cinco participantes dependem do contrato SCALE-001. O baseline sintético não oferece persistência de contas nem recuperação de progresso.

Faltam medições de disponibilidade residencial, estabilidade/latência da internet dos convidados, energia e necessidade real de 24 horas. Portanto, a migração não está justificada apenas pela existência desta tarefa. Cloudflare é conectividade: mesmo com VPS continuará sendo necessário hospedar e supervisionar o servidor Java.

## Planos e custos consultados

São Paulo (`sa-east-1`) consta nas regiões oficiais Lightsail, com lançamento anunciado em 12/06/2026. Priorizar essa região para medir latência dos convidados brasileiros, sem presumir que seja a melhor rota de cada provedor. [Regiões](https://docs.aws.amazon.com/lightsail/latest/userguide/understanding-regions-and-availability-zones-in-amazon-lightsail.html), [anúncio AWS](https://aws.amazon.com/about-aws/whats-new/2026/06/amazon-lightsail-aws-regions/).

| Linux/Unix de uso geral | vCPU | RAM | SSD | Preço público mensal USD | Transferência indicada para São Paulo |
| --- | --- | --- | --- | --- | --- |
| 2 GB com IPv4 público | 2 | 2 GB | 60 GB | 12 | 1,5 TB |
| 4 GB com IPv4 público | 2 | 4 GB | 80 GB | 24 | 2 TB |
| 2 GB somente IPv6 | 2 | 2 GB | 60 GB | 10 | 1,5 TB |
| 4 GB somente IPv6 | 2 | 4 GB | 80 GB | 20 | 2 TB |

Preços da tabela pública, não cotação autenticada nem contratação. A cobrança efetiva deve ser conferida no painel para `sa-east-1`, SO, moeda, impostos e bundle selecionados antes da autorização. A franquia da região é metade dos 3/4 TB gerais. IPv6-only é opção de custo, condicionada à conectividade administrativa e de saída do conector; não trocar automaticamente o modelo IP. [Preços AWS](https://aws.amazon.com/lightsail/pricing/), [bundles](https://docs.aws.amazon.com/lightsail/latest/userguide/amazon-lightsail-bundles.html), [transferência regional](https://docs.aws.amazon.com/lightsail/latest/userguide/amazon-lightsail-faq-data-transfer-allowance.html).

A FAQ vigente informa que antigas promoções de curto prazo foram substituídas pelo AWS Free Tier. Não prometer três meses grátis nem créditos ao responsável. Confirmar plano da conta, elegibilidade, saldo, validade e continuidade após expiração no painel. Snapshots manuais/automáticos têm preço publicado de USD 0,05 por GB-mês; parar uma instância Lightsail comum não encerra sua cobrança. [Cobrança e conta](https://docs.aws.amazon.com/lightsail/latest/userguide/amazon-lightsail-frequently-asked-questions-faq-billing-and-account-management.html).

Estimativa mínima sem descontos: USD 12 ou 24/mês para a instância IPv4, mais snapshots, armazenamento extra, excedente de transferência e impostos/conversão. Exemplo aritmético, sem previsão de uso: 20 GB faturáveis de snapshot acrescentam USD 1/mês. O excesso de saída de instância em São Paulo tem preço publicado de USD 0,15/GB; entrada e saída consomem franquia, mas o excesso cobrado é de saída. Nenhum consumo foi medido. [Regras de transferência](https://docs.aws.amazon.com/lightsail/latest/userguide/amazon-lightsail-faq-data-transfer-allowance.html).

Os dois planos de 2 vCPU têm baseline de CPU de 20% por vCPU, com burst conforme saldo. Dobrar RAM para 4 GB não dobra esse baseline. Observar saldo de burst durante soaks antes de extrapolar uma medição curta. [CPU sustentável e burst](https://docs.aws.amazon.com/lightsail/latest/userguide/baseline-cpu-performance.html). Documentação consultada também via Context7 `/websites/aws_amazon_lightsail`.

## Modelo operacional para aprovação futura

Preferir Ubuntu Server LTS suportado e Java 17 disponibilizado pelo procedimento autorizado do responsável. Proposta: usuário `spiritgate`, sem login interativo privilegiado, JARs em `/srv/spiritgate/releases/<rodada>/`, ponteiro `current` para versão aprovada e home/logs isolados em `/srv/spiritgate/runtime/`. Diretórios são proposta; nenhum foi criado no SO. Não transferir checkout completo, saves, credenciais pessoais ou logs privados. Verificar o `.sha256` do artefato no destino antes de escolhê-lo como `current`.

Exemplo de unidade systemd a validar em Linux após autorização. Não foi instalada nem executada. O checksum deve ficar no diretório da release e referir-se ao nome de JAR correto.

```ini
[Unit]
Description=Spirit Gate experimental privado
After=network.target
StartLimitIntervalSec=300
StartLimitBurst=3

[Service]
Type=exec
User=spiritgate
Group=spiritgate
WorkingDirectory=/srv/spiritgate/current
ExecStartPre=/usr/bin/sha256sum -c spiritgate-c1-test.jar.sha256
ExecStart=/usr/bin/java -Xms64m -Xmx256m -XX:+UseG1GC -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.home=/srv/spiritgate/runtime/home -Dspiritgate.logs.dir=/srv/spiritgate/runtime/logs -jar /srv/spiritgate/current/spiritgate-c1-test.jar --baseline-content --bind 127.0.0.1 --port 54557
Restart=on-failure
RestartSec=10
SuccessExitStatus=143
KillSignal=SIGTERM
TimeoutStopSec=30
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=strict
ProtectHome=true
ReadWritePaths=/srv/spiritgate/runtime
UMask=0077
MemoryAccounting=true
MemoryHigh=768M
MemoryMax=1G
CPUAccounting=true
StandardOutput=journal
StandardError=journal

[Install]
WantedBy=multi-user.target
```

Os limites de 768 MiB/1 GiB e heap de 256 MiB são parâmetros iniciais propostos para ensaio em host de 2 GB, sem aceite de capacidade. O teto deixa margem para SO e conector; ajustar apenas com RSS, heap pós-GC e pressão reais. `MemoryMax` inclui consumo do processo controlado e não representa a RAM total do host. Esta unidade mantém loopback. A modalidade C2 de rede privada exige decisão de bind/encaminhamento antes de adaptar a unidade; instalar `cloudflared` ao lado não torna o loopback roteável pelos clientes.

Conferir disponibilidade das diretivas no systemd do Ubuntu escolhido e validar o arquivo com `systemd-analyze verify` antes da instalação. Não declarar startup pronto só porque a unidade está ativa; conferir baseline, owner e bootstrap TCP compatível. SIGTERM e sua saída 143 são pendências Linux de C1.1; `SuccessExitStatus` evita interpretar o encerramento previsto como falha depois de homologado. [Serviço systemd](https://www.freedesktop.org/software/systemd/man/latest/systemd.service.html), [limites por cgroups](https://www.freedesktop.org/software/systemd/man/latest/systemd.resource-control.html).

Logs Java existentes são locais, não uma solução completa de observabilidade. Propor journal com limite de disco/retenção específico aprovado pelo operador; não alterar configuração global do host nesta tarefa. Arquivos do coletor em `runtime/logs` exigem arquivamento/rotação futura segura, sem exclusão automática de incidentes. Monitorar espaço de disco; um orçamento de logs é distinto da RAM de heap.

## Segurança e procedimento de implantação futuro

1. Aprovar necessidade, custo recorrente, região e arquitetura C2; somente então provisionar a instância e confirmar a imagem Ubuntu escolhida. Criar alertas de orçamento antes de habilitar operação contínua. Alertas não são um limite automático de gastos.
2. Configurar SSH por chave, verificar fingerprint e limitar origem administrativa no firewall Lightsail e no firewall do SO. Não abrir TCP 54557 publicamente, nem banco, editor, métricas ou administração de conteúdo. Planejar manutenção e atualizações com janela acordada; instalação exige autorização.
3. Criar usuário/diretórios isolados. Transferir somente JAR de teste/release aprovada, checksum e configurações revisadas. Falha de checksum impede startup. Não reutilizar token de desenvolvimento em uma implantação nova.
4. Executar smoke Linux C1.1 incluindo SIGTERM, listener liberado, dois peers e falha do owner. Validar funcionalidade local antes do conector. Se o smoke tiver sido feito em outro Linux, repetir no host real; mudança de host exige novas métricas.
5. Instalar serviço revisado e conector somente após autorização específica. Reutilizar políticas por identidade, rota `/32`, porta única e procedimento de revogação descritos na C2. Guardar credencial em arquivo protegido, fora de JAR/Git/logs. Não usar o IP público como endpoint do jogo.
6. Executar aceite de conectividade com convidado autorizado e negativas (outro usuário/porta/destino), seguido do roteiro C3. Entrada gráfica 6/7 independente de Radmin continua pendente conforme C2.
7. Coletar CPU/burst, RSS, memória nativa, heap antes/depois de GC, pausas, TPS, tick/lag p99, pressão de filas, tráfego e desconexões. Comparar mesmos cenários e durações, sem atribuir aumento de RAM à solução de lag do scheduler.
8. Atualizar somente com novo artefato validado em diretório de release separado: suspender convidados, parar conector/sessões, parar Java e conferir porta, selecionar o JAR novo, verificar checksum e repetir smoke. Não promover builds automaticamente nem sobrescrever evidência anterior.

Cloudflare Mesh permanece alternativa, mas seu guia indica nó com mínimo de 3 vCPU e recomendação de 4; não assumir suporte recomendado nas instâncias de 2 vCPU desta comparação. O conector `cloudflared` da modalidade B precisa de ensaio próprio de consumo/estabilidade. [Requisitos Mesh](https://developers.cloudflare.com/mesh/get-started/).

## Critérios de escolha e controle financeiro

Considerar 2 GB somente se soaks sob recursos limitados mostrarem memória estável, ausência de OOM/swap sustentado e margem para SO/conector; 4 GB somente se os mesmos cenários demonstrarem pressão real de memória solucionável por esse aumento. CPU/burst esgotado, rota instável ou atraso de agendamento exigem investigação própria. Ausência de capacidade comprovada para cinco jogadores impede qualquer promessa SCALE-001.

Antes da contratação, registrar preço/câmbio/impostos exibidos, créditos e validade, estimativa de snapshots/transferência, orçamento e destinatário dos alertas. Conferir cobrança e tráfego durante o ensaio e após cada mudança. Parar instância não elimina custo: quando não precisar mais dela, solicitar exclusão específica do recurso após decidir quais backups preservar. Snapshots e demais recursos podem continuar cobrando. Não criar banco, balanceador, CDN ou IP separado sem necessidade demonstrada.

## Evidência, riscos e rollback

Realizado: inspeção estática das entradas reais e consulta oficial Cloudflare/AWS/systemd. Não realizado: provisionamento, acesso à conta, instalação, cópia de artefatos para VPS, `systemd-analyze verify`, startup do serviço ou medições sob 2/4 GB. Revisão independente desta preparação deve constar no fechamento do pacote. Somente este relatório foi criado nesta frente; não há código nem configuração do SO alterada.

Rollback futuro: negar acesso no Gateway, parar conector e clientes, parar o serviço Java, confirmar encerramento e listener liberado, preservar logs. Selecionar release anterior por checksum e repetir smoke antes de reabrir o acesso privado. Esse rollback não restaura progresso sem política de persistência aprovada. Reverter bind para loopback ao retornar aos ensaios locais; não apagar regras/serviços compartilhados. Rollback documental consiste em retirar apenas este arquivo se não houver dependências posteriores.

**Gate VPS: ADIAR MIGRAÇÃO POR BLOQUEIO TÉCNICO.** A tabela permite discutir orçamento, mas não justifica contratar 2 ou 4 GB. Intervenção necessária primeiro: disponibilizar Linux isolado para C1.1, sem criar infraestrutura paga por consequência.

## Retomada de 25/11/2026

Ubuntu/WSL2 já está funcional, com smoke, SIGTERM e dois peers comprovados em C1.1. Isso resolve a pendência de disponibilidade Linux do checkpoint anterior, sem comprovar capacidade de VPS. **Contratação AWS adiada por orientação expressa atual.** Nenhum recurso pago criado, nenhuma conta operada e nenhuma oferta/preço reconfirmada nesta retomada. Reavaliar somente após métricas reais da Alpha privada e necessidade operacional demonstrada; os valores históricos acima não são cotação vigente. Ensaios2vCPU/2ou4GB exigem limites reais verificáveis e medição de SO/conector, sem tratar `-Xmx` ou número de CPUs percebidas como limite de RAM/CPU do host.
