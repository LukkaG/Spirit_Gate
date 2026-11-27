---
name: spiritgate-multiplayer-verification
description: Cria estratégias e testes de regressão para o servidor TCP/Java 17 do Spirit Gate, incluindo identidade de sessão, lifecycle de skills, serialização, ordenação, filas, reconexão e observadores lentos. Usar quando há bugs de multiplayer, travamentos, atrasos, protocolos ou necessidade de decidir se testes realmente comprovam uma correção; não gerar imagens ou tocar saves.
---

# Spirit Gate — verificação de multiplayer e servidor

Leia `docs/agent/SPIRIT-GATE-AUTONOMY-POLICY.md` e o contrato da frente atual. Esta skill é de **evidência de comportamento**, não de pontuação por cobertura.

## Escolha de testes

1. Defina uma regressão concreta observável pelo jogador e a invariante autoritativa.
2. Produza ao menos um reproducer que falha no estado defeituoso e passa no corrigido, quando viável sem acesso destrutivo.
3. Use teste unitário para regras puras, integração para engine + owner, TCP loopback para fronteiras de transporte, e teste físico apenas quando houve ensaio REAL em duas máquinas.
4. Stress de rede relevante: perda de evento por buffer, socket fechando durante skill, observador lento, cortes duplicados, backlog, interrupção entre escrita e ACK, peer reincidente, dois jogadores e rollback de revisão. Não afirmar que TCP arbitrariamente reordena bytes.
5. Reproduzir ordem de execução com contadores, relógios injetados e latches. Sleeps podem ser timeout de segurança, nunca a prova de interleaving.
6. Falta de suite/teste runner é impedimento para afirmativa de sucesso, não permissão para instalar Maven/Docker.

## Isolamento

- Inspecionar previamente o wrapper já existente em `tools/server_quality/run_quality.py`, testes selecionados e efeitos transitivos. Usar `--offline` quando suportado, homes/logs/docs temporários e evidência nova sem apagar a anterior.
- Excluir `NetworkSkillPresentationTest` e exportadores/galerias de imagem sem aprovação; não produzir PNG, GIF, sprite ou vídeo em testes de backend.
- Excluir ORG-03, D33, persistência 193–196 e laboratórios R1/R2/R3 de conjuntos genéricos; incluir somente se uma tarefa específica os autorizar.
- Não iniciar banco real, alterar saves pessoais, modificar credenciais ou requerer rede externa.

## Veredito

- **PASSA:** asserções válidas + testes executados + contrato intacto + evidência rastreável.
- **INCONCLUSIVO:** testes insuficientes, ambiente indisponível, medidas comparadas de forma não equivalente ou timeout sem diagnóstico.
- **FALHA:** regressão, duplicação de dano, sessão perdida, violação de contrato, incoerência snapshot/evento, leak de recursos ou mudança fora do escopo.

Marque separadamente testes executados de cenários apenas planejados. Não some reexecuções ou resultados de tarefas históricas.
