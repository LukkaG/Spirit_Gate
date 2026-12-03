# Operação seletiva

SERVER aplica a skill autonomous-server no recorte Java/TCP. Use multiplayer-verification quando houver problema de prova de comportamento, sessão, TCP ou concorrência. ART consulta guia/pipeline pertinente. CRITICAL acrescenta contrato, ADR, provas e revisão. Perfis são roteamento documental. Context7, OpenAI docs, banco e ferramentas de arte/apps entram conforme a necessidade concreta. WIO só se explicitamente solicitado ou necessário no escopo explícito. server-engineer foi consolidada na autonomous-server.

ECONÔMICO usa validação dirigida, PADRÃO acrescenta regressão afetada e CRÍTICO segue os gates específicos. A [política](SPIRIT-GATE-AUTONOMY-POLICY.md) define risco e revisão, inclusive A quando aplicável. `sg_reviewer` é o revisor principal. Envie autorização, risco, diff, contrato, invariantes e resultados, de preferência com fork sem histórico quando o recurso existir e o pacote for suficiente. `sg_test_strategist` só para dúvida concreta de prova/isolamento. Evite delegações equivalentes e releituras sem mudança.

Inspecione `tools/server_quality/README.md` e o wrapper dirigido. `tools/qualidade.py` executa `clean test` e escreve em docs. Evite repetir campanhas para medir consumo. Filtre buscas e saídas. Siga as exclusões de AGENTS. Um relatório comum por tarefa. Gates formais mantêm suas evidências.

Telemetria por thread e response_id único. Cache integra entrada e raciocínio integra saída. Some filhos separadamente antes do total agregado e descarte replay ao contar chamadas. Compare sessões limpas com mesmos prompts, modelo, esforço e ferramentas. O catálogo efetivo depende do cliente.

Monitor sob demanda humana. Retentativas existentes e seu custo são independentes do ciclo de edição. Consulte [operação de logs](../../logs/README.md).
