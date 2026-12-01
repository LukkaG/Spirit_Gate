"""Calibra T30 em cópias isoladas; nenhuma sonda entra no runtime de produção."""
from __future__ import annotations

import argparse
import csv
import hashlib
import json
import math
import os
from pathlib import Path
import platform
import re
import shutil
import subprocess
import time
from scale_acceptance import loaded_provenance

ROOT = Path(__file__).resolve().parents[2]
BEFORE = ROOT / ".task-checkpoints/ALPHA-002-B14-20261123/before"
BEFORE_B2 = ROOT / ".task-checkpoints/ALPHA-002-B2-20261123/before"
PACKAGE = Path("com/projetok/multiplayer")


def aggregate_samples(output: Path, rows: list[dict]) -> dict:
    """Calcula quantis das amostras reunidas por variante, sem misturar aplicações."""
    groups = {}
    for row in rows:
        variant = row["label"].rsplit("-", 1)[0]
        ticks, lags = groups.setdefault(variant, ([], []))
        with (output / row["sampleFile"]).open(encoding="utf-8", newline="") as stream:
            samples = list(csv.DictReader(stream))
        if len(samples) != row["result"]["probe"]["samples"]:
            raise RuntimeError(f"Contagem de amostras divergente: {row['label']}")
        ticks.extend(int(sample["tickNs"]) for sample in samples)
        lags.extend(int(sample["lagNs"]) for sample in samples)
    result = {}
    for variant, (ticks, lags) in groups.items():
        quantiles = {"samples": len(ticks)}
        for prefix, series in (("tick", ticks), ("lag", lags)):
            series.sort()
            for percentile in (50, 95, 99, 100):
                quantiles[f"{prefix}P{percentile}Ns"] = series[math.ceil(len(series) * percentile / 100) - 1]
        result[variant] = quantiles
    return result


def instrument_metrics(path: Path, soak: bool, profile: str = "NN") -> tuple[dict, list[str]]:
    """Lê séries brutas e preserva a separação de custo, kernel e memória do processo inteiro."""
    phases: dict[str, list[int]] = {}
    issues = []
    with Path(str(path)+".phases.csv").open(encoding="utf-8") as stream:
        for row in csv.DictReader(stream):
            if row["overflow"] == "true":issues.append("buffer de fases excedido")
            phases.setdefault(row["phase"],[]).append(int(row["value"]))
    metrics = {"phaseQuantiles":{},"memoryScope":"one JVM: server plus two synthetic consumers and fixed probes"}
    metrics["wireCompletedFrameScope"]="completed frames only; partial blocked frame bytes are not counted"
    metrics["wireBytesByTypeAndPeer"]={name:sum(values) for name,values in phases.items() if name.startswith("wireType")}
    for name, values in phases.items():
        values.sort()
        quantiles={f"p{q}":values[math.ceil(len(values)*q/100)-1] for q in (50,95,99,100)}
        quantiles["samples"]=len(values)
        metrics["phaseQuantiles"][name]=quantiles
        if name.startswith("capture-peer") and (quantiles["p95"]>500_000 or quantiles["p99"]>1_000_000):issues.append(f"{name} excede0.5/1ms")
        if name=="captureSum" and quantiles["p99"]>2_000_000:issues.append("captura soma p99>2ms")
        if name.startswith("codecBatch-") and quantiles["p99"]>2_000_000:issues.append(f"{name} p99>2ms")
        if name.startswith("wireBodyBytes-") and quantiles["p100"]>4096:issues.append(name+" body excede4096")
        for prefix,cap in (("commands",64),("controls",4),("outgoing",1),("ledger",32),("ackInbox",4),("inFlight",1),("completion",1),("slots",18)):
            if name.startswith(prefix) and quantiles["p100"]>cap:issues.append(f"{name} excede{cap}")
    with Path(str(path)+".process.csv").open(encoding="utf-8") as stream:process=[{k:int(v) for k,v in row.items()} for row in csv.DictReader(stream)]
    metrics["processSamples"]=len(process)
    if not process:issues.append("sem amostras de processo")
    required=("capture-peer1","capture-peer2","captureSum","commands","controls-peer1","controls-peer2","outgoing-peer1","outgoing-peer2")
    for name in required:
        if name not in phases:issues.append("fase ausente:"+name)
    for key in ("rssBytes","heapUsedBytes","oldestWritePendingNs","kernelTxBytes","kernelRxBytes"):
        metrics[key+"Max"]=max((r[key] for r in process),default=-1)
    metrics["codecStatusByPeer"]={}
    for peer,mode in enumerate(profile,1):
        name=f"codecBatch-coop-writer-{peer}"
        if name in phases:metrics["codecStatusByPeer"][str(peer)]="MEASURED"
        elif mode=="P" and metrics["oldestWritePendingNsMax"]>33_333_333 and metrics["kernelTxBytesMax"]>0:
            metrics["codecStatusByPeer"][str(peer)]="NOT_OBSERVABLE_UNDER_BACKPRESSURE"
        else:issues.append("fase ausente:"+name)
    if "P" in profile:
        metrics["physicalTransportPressure"]="OBSERVED" if metrics["oldestWritePendingNsMax"]>33_333_333 and metrics["kernelTxBytesMax"]>0 else "NOT_DEMONSTRATED"
    with Path(str(path)+".gc.csv").open(encoding="utf-8") as stream:gcs=[{k:(int(v) if k in ("nanoTime","pauseMillis","heapAfterGcBytes") else v) for k,v in row.items()} for row in csv.DictReader(stream)]
    metrics["gcEvents"]=len(gcs)
    metrics["gcPauseMillisMax"]=max((r["pauseMillis"] for r in gcs),default=None)
    metrics["gcPauseMillisTotal"]=sum(r["pauseMillis"] for r in gcs)
    metrics["heapStability"]="INCONCLUSIVE"
    if soak:
        gcs=[r for r in gcs if "major" in r["action"].lower()]
        metrics["comparableMajorGcEvents"]=len(gcs)
        # Compara medianas pós-GC das bordas e regressão das observações naturais, sem forçar GC no owner.
        if len(gcs)>=3 and gcs[-1]["nanoTime"]-gcs[0]["nanoTime"]>=480_000_000_000:
            import statistics
            edge=max(1,len(gcs)//10)
            growth=statistics.median(r["heapAfterGcBytes"] for r in gcs[-edge:])-statistics.median(r["heapAfterGcBytes"] for r in gcs[:edge])
            xs=[(r["nanoTime"]-gcs[0]["nanoTime"])/60e9 for r in gcs];ys=[r["heapAfterGcBytes"] for r in gcs]
            mx,my=statistics.mean(xs),statistics.mean(ys)
            slope=sum((x-mx)*(y-my) for x,y in zip(xs,ys))/sum((x-mx)**2 for x in xs)
            metrics.update(heapGrowthBytes=growth,heapSlopeBytesPerMinute=slope)
            metrics["heapStability"]="PASS" if growth<=1_048_576 and slope<=65_536 else "FAIL"
            if metrics["heapStability"]=="FAIL":issues.append("heap pósGC excede1MiB/64KiBmin")
        else:issues.append("heap inconclusivo: GC comparável não cobre8min")
    return metrics, sorted(set(issues))


def run(argv: list[str], cwd: Path, log: Path, timeout: int) -> None:
    """Executa com prazo explícito e log novo, sem janela interativa."""
    flags = subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0
    with log.open("x", encoding="utf-8") as output:
        result = subprocess.run(argv, cwd=cwd, stdout=output, stderr=subprocess.STDOUT,
                                timeout=timeout, creationflags=flags)
    if result.returncode:
        raise RuntimeError(f"Processo falhou ({result.returncode}): {log}")


def shared_resource_hashes(folder: Path) -> dict:
    """Valida a cópia isolada contra o inventário original; não exclui assets do checkout."""
    folder = folder.resolve(strict=True)
    if not folder.is_relative_to(ROOT / '.task-checkpoints'):
        raise ValueError('Recursos comuns devem estar em cópia isolada no workspace')
    recorded = json.loads((BEFORE / 'sha256.json').read_text(encoding='utf-8-sig'))
    prefix = 'server/src/main/resources/'
    expected = {p.removeprefix(prefix): h for p, h in recorded.items() if p.startswith(prefix)}
    actual = {}
    for path in folder.rglob('*'):
        if path.is_symlink():
            raise ValueError('Link em recursos comuns')
        if path.is_file():
            actual[path.relative_to(folder).as_posix()] = hashlib.sha256(path.read_bytes()).hexdigest()
    if not expected or actual != expected:
        raise ValueError('Recursos comuns incompletos, adicionais ou divergentes')
    return actual


def prepare(output: Path, version: str, harness_sources: dict[str, bytes],
            historical_sources: Path | None = None, shared_resources: Path | None = None,
            temporal: bool = False) -> tuple[Path, str]:
    """Copia fontes e injeta sondas iguais em pontos textuais conferidos das duas versões."""
    project = output / version
    sources = project / "src"
    source_root = ROOT / "server/src/main/java"
    for path in [source_root, *source_root.rglob("*")]:
        if path.is_symlink() or path.is_junction():
            raise RuntimeError(f"Link não permitido: {path}")
    shutil.copytree(source_root, sources)
    resources = shared_resources if shared_resources is not None else ROOT / "server/src/main/resources"
    if shared_resources is not None:
        shared_resource_hashes(shared_resources)
    if resources.exists():
        shutil.copytree(resources, project / "resources")
    else:
        (project / "resources").mkdir()
    if version == "reference-b13":
        recorded = json.loads((BEFORE / "sha256.json").read_text(encoding="utf-8-sig"))
        provenance = {}
        # Reconstrói exclusivamente o inventário B1.3; fontes B2/B3 não existiam nele.
        for source in sources.rglob("*.java"):
            relative = "server/src/main/java/" + source.relative_to(sources).as_posix()
            if relative not in recorded:
                source.unlink()
        for relative, expected in recorded.items():
            if not relative.startswith("server/src/main/java/"):
                continue
            destination = sources / Path(relative).relative_to("server/src/main/java")
            candidates = (ROOT / relative, BEFORE / destination.name, BEFORE_B2 / destination.name,
                          *((historical_sources / relative,) if historical_sources is not None else ()))
            match = next((p for p in candidates if p.is_file()
                          and hashlib.sha256(p.read_bytes()).hexdigest() == expected), None)
            if match is None:
                raise RuntimeError(f"Fonte histórica B1.3 indisponível/alterada: {relative}")
            if match != destination:
                destination.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(match, destination)
            provenance[relative] = {"sha256": expected, "source": str(match.relative_to(ROOT))}
        (project / "reference-provenance.json").write_text(json.dumps(provenance, indent=2), encoding="utf-8")
        resource_prefix = "server/src/main/resources/"
        expected_resources = {name.removeprefix(resource_prefix): digest for name, digest in recorded.items()
                              if name.startswith(resource_prefix)}
        copied_resources = {p.relative_to(project / "resources").as_posix(): hashlib.sha256(p.read_bytes()).hexdigest()
                            for p in (project / "resources").rglob("*") if p.is_file()}
        if copied_resources != expected_resources:
            raise RuntimeError("Recursos compartilhados divergem do inventário B1.3")
    for name, data in harness_sources.items():
        (sources / PACKAGE / name).write_bytes(data)
    server = sources / PACKAGE / "LocalSimulationServer.java"
    text = server.read_text(encoding="utf-8")
    edits = {
        "owner.scheduleAtFixedRate(()->{": "var probeFuture=new AtomicReference<ScheduledFuture<?>>();\n        probeFuture.set(owner.scheduleAtFixedRate(()->{",
        "long tickStart=System.nanoTime();": "long tickStart=System.nanoTime();PresentationLoadProbe.started(tickStart,probeFuture.get());",
        "finally{if(diagnostics.enabled)diagnostics.ticks.add(System.nanoTime()-tickStart);}":
            "finally{PresentationLoadProbe.finished(tickStart,System.nanoTime());if(diagnostics.enabled)diagnostics.ticks.add(System.nanoTime()-tickStart);}",
        "}},0,33_333_333,TimeUnit.NANOSECONDS);": "}},0,33_333_333,TimeUnit.NANOSECONDS));",
    }
    for before, after in edits.items():
        if text.count(before) != 1:
            raise RuntimeError(f"Ponto da sonda ausente/ambíguo em {version}: {before}")
        text = text.replace(before, after)
    text=text.replace("Peer(int id,Socket socket){this.id=id;this.socket=socket;}","Peer(int id,Socket socket){this.id=id;this.socket=socket;try{socket.setSendBufferSize(16_384);}catch(SocketException error){throw new IllegalStateException(error);}}")
    # Todas as sondas permanecem exclusivamente na cópia de fontes do ensaio.
    text = text.replace("peer.skillSnapshot=peer.skills?", "long probeCaptureStart=System.nanoTime();peer.skillSnapshot=peer.skills?")
    text = text.replace("world.snapshotFor(peer.id));peer.signal();", "world.snapshotFor(peer.id));PresentationLoadProbe.capture(peer.id,System.nanoTime()-probeCaptureStart);peer.signal();")
    text = text.replace("peer.channel.captureAndOffer(world,peer.id);", "long probeCaptureStart=System.nanoTime();peer.channel.captureAndOffer(world,peer.id);PresentationLoadProbe.capture(peer.id,System.nanoTime()-probeCaptureStart);")
    if temporal:
        expected_captures = 1 if version == 'reference-b13' else 2
        if text.count('long probeCaptureStart=System.nanoTime();') != expected_captures:
            raise RuntimeError('Âncoras de captura temporal ausentes/ambíguas')
        text = text.replace('PresentationLoadProbe.started(tickStart,probeFuture.get());',
                            'PresentationLoadProbe.started(tickStart,probeFuture.get());PresentationTemporalProbe.cycle();')
        text = text.replace('long probeCaptureStart=System.nanoTime();',
                            'PresentationTemporalProbe.begin();long probeCaptureStart=System.nanoTime();')
        text = text.replace('PresentationLoadProbe.capture(peer.id,System.nanoTime()-probeCaptureStart);',
                            'long probeCaptureEnd=System.nanoTime();PresentationTemporalProbe.finish(peer.id,probeCaptureStart,probeCaptureEnd);PresentationLoadProbe.capture(peer.id,probeCaptureEnd-probeCaptureStart);')
    queue_probe = """PresentationLoadProbe.phase("commands",commands.size());for(Peer probePeer:peers.values()){PresentationLoadProbe.phase("controls-peer"+probePeer.id,probePeer.controls.size());PresentationLoadProbe.phase("outgoing-peer"+probePeer.id,probePeer.outgoing.size());}world.step();state=world.snapshot();PresentationLoadProbe.workload(world,state.tick());"""
    if text.count("world.step();state=world.snapshot();") != 1:
        raise RuntimeError("Ponto de filas do owner ausente/ambíguo")
    text = text.replace("world.step();state=world.snapshot();", queue_probe)
    text=text.replace("ready.acquire();ready.drainPermits();long start=System.nanoTime();", "ready.acquire();ready.drainPermits();long start=System.nanoTime();PresentationLoadProbe.batchBegan();")
    text=text.replace("long start=System.nanoTime();diagnostics.write", "long start=System.nanoTime();PresentationLoadProbe.batchBegan();diagnostics.write")
    if text.count("PresentationLoadProbe.batchBegan();")!=1:raise RuntimeError("Âncora início lote ausente/ambígua")
    text=text.replace("if(diagnostics.enabled)diagnostics.writes.add", "PresentationLoadProbe.batchEnded();if(diagnostics.enabled)diagnostics.writes.add")
    text=text.replace("for(var part:PresentationCutCodec.encode(delivery.snapshot(),delivery.reset(),delivery.eligible()))", "long probeEncodeStart=System.nanoTime();var probeParts=PresentationCutCodec.encode(delivery.snapshot(),delivery.reset(),delivery.eligible());PresentationLoadProbe.codec(System.nanoTime()-probeEncodeStart);for(var part:probeParts)")
    if text.count("PresentationLoadProbe.batchEnded();")!=1:raise RuntimeError("Âncora fim lote ausente/ambígua")
    text=text.replace("Peer(int id,Socket socket){this.id=id;this.socket=socket;try{socket.setSendBufferSize(16_384);}","Peer(int id,Socket socket){this.id=id;this.socket=socket;try{socket.setSendBufferSize(16_384);PresentationLoadProbe.configuration(\"serverSendBufferBytes-peer\"+id,socket.getSendBufferSize());}")
    server.write_text(text, encoding="utf-8")
    protocol = sources / PACKAGE / "Protocol.java"
    wire = protocol.read_text(encoding="utf-8")
    beginning = "public static void write(OutputStream stream,Message message)throws IOException{"
    ending = "target.writeInt(bytes.length);target.write(bytes);target.flush();"
    if wire.count(beginning)!=1 or wire.count(ending)!=1:
        raise RuntimeError("Ponto codec/write ausente/ambíguo")
    wire=wire.replace(beginning,beginning+"boolean probeOuter=PresentationLoadProbe.protocolEnter();long probeStart=System.nanoTime();try{")
    wire=wire.replace(ending, 'boolean probeWriter=probeOuter&&Thread.currentThread().getName().startsWith("coop-writer-");if(probeWriter)PresentationLoadProbe.codec(System.nanoTime()-probeStart);long probeWriteStart=System.nanoTime();if(probeWriter)PresentationLoadProbe.writeBegan();try{target.writeInt(bytes.length);target.write(bytes);target.flush();}finally{if(probeWriter)PresentationLoadProbe.writeEnded();}if(probeWriter){PresentationLoadProbe.phase("writeFlush-"+Thread.currentThread().getName(),System.nanoTime()-probeWriteStart);PresentationLoadProbe.phase("wireBodyBytes-"+Thread.currentThread().getName(),bytes.length);String probeKind=message instanceof GameplayProtocol.State||message instanceof SkillProtocol.State||message instanceof PresentationProtocol.Part?"data":"control";PresentationLoadProbe.phase("wireBytes-"+probeKind+"-"+Thread.currentThread().getName(),bytes.length+4);PresentationLoadProbe.phase("wireType"+bytes[1]+"-"+Thread.currentThread().getName(),bytes.length+4);}}finally{PresentationLoadProbe.protocolExit();}')
    protocol.write_text(wire,encoding="utf-8")
    if version != "reference-b13":
        channel=sources/PACKAGE/"PresentationChannel.java"
        value=channel.read_text(encoding="utf-8")
        anchor="requireOwner();var completion=takeCompletion();"
        if value.count(anchor)!=1:raise RuntimeError("Ponto de filas apresentação ausente/ambíguo")
        value=value.replace(anchor, 'requireOwner();var probeState=exchange.get();PresentationLoadProbe.queues(0,0,pendingCount(),ledger.size(),acknowledgements.size(),probeState.inFlight()==null?0:1,probeState.completion()==null?0:1);var completion=takeCompletion();')
        channel.write_text(value,encoding="utf-8")
    session=sources/PACKAGE/"RpgSessionWorld.java"
    value=session.read_text(encoding="utf-8")
    cast_anchor="if(accepted){if(s.world.skillFixedExecution())"
    if value.count(cast_anchor)!=1:raise RuntimeError("Ponto de cast aceito ausente/ambíguo")
    value=value.replace(cast_anchor,"if(accepted)PresentationLoadProbe.acceptedCast(id,tick);"+cast_anchor)
    roster_anchor="return new Protocol.CombatState(new Protocol.SessionState(new Protocol.State(tick,actors),appearancesFor(id))"
    if value.count(roster_anchor)!=1:raise RuntimeError("Âncora de roster sintético ausente/ambígua")
    value=value.replace(roster_anchor,'for(int probeNpc=0;probeNpc<6;probeNpc++)actors.add(new Protocol.Actor(2_000_001+probeNpc,"CargaNPC"+probeNpc,100+50*probeNpc,100,1,1,0,0,true));'+roster_anchor)
    session.write_text(value,encoding="utf-8")
    if version != "reference-b13":
        owner=sources/PACKAGE/"PresentationOwner.java"
        value=owner.read_text(encoding="utf-8")
        anchor="var terminals=observer.slots.values()"
        if value.count(anchor)!=1:raise RuntimeError("Ponto de contagem slots ausente/ambíguo")
        value=value.replace(anchor,'PresentationLoadProbe.phase("slots",observer.slots.size());'+anchor)
        owner.write_text(value,encoding="utf-8")
    classes = project / "classes"
    classes.mkdir()
    argfile = project / "sources.txt"
    argfile.write_text("\n".join('"' + p.as_posix() + '"' for p in sorted(sources.rglob("*.java"))), encoding="utf-8")
    compile_command = [shutil.which("javac"), "--release", "17", "-encoding", "UTF-8", "-d", str(classes), "@" + str(argfile)]
    (project / "compile-command.json").write_text(json.dumps(compile_command, indent=2), encoding="utf-8")
    run(compile_command, project, project / "compile.log", 120)
    hashes = {str(p.relative_to(project)): hashlib.sha256(p.read_bytes()).hexdigest()
              for p in sorted(sources.rglob("*.java"))}
    (project / "source-hashes.json").write_text(json.dumps(hashes, indent=2), encoding="utf-8")
    artifacts = {str(p.relative_to(project)): hashlib.sha256(p.read_bytes()).hexdigest()
                 for folder in (classes, project / "resources") for p in sorted(folder.rglob("*")) if p.is_file()}
    (project / "artifact-hashes.json").write_text(json.dumps(artifacts, indent=2), encoding="utf-8")
    resource_hashes = {p.relative_to(project / 'resources').as_posix(): hashlib.sha256(p.read_bytes()).hexdigest()
                       for p in (project / 'resources').rglob('*') if p.is_file()}
    (project / 'shared-resource-hashes.json').write_text(json.dumps(resource_hashes, indent=2), encoding='utf-8')
    for folder in ("test-home", "test-logs"):
        (project / folder).mkdir()
    return project, os.pathsep.join((str(classes), str(project / "resources")))


def main() -> None:
    """Calibra variantes; completar pares após falha exige diagnóstico explícito, sem aceite."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--repetitions", type=int, choices=(1, 3), default=3)
    parser.add_argument("--snapshot-hz", type=int, choices=(10, 15, 30), default=30,
                        help="Cadência TCP de snapshots; o owner mantém 30 Hz")
    parser.add_argument("--profile", choices=("NN", "NR", "NP", "PP", "NL", "LL"), default="NN",
                        help="L lê até 2 cortes/s, R pausa aplicação e ACK, P pausa também a leitura")
    parser.add_argument("--teardown", action="store_true", help="100 ciclos sequenciais por variante; sem benchmark temporal")
    parser.add_argument("--soak", action="store_true", help="60s de aquecimento e 600s medidos; somente NP/PP 30Hz")
    parser.add_argument("--scheduler-only", action="store_true",
                        help="Controle do agendador sem jogo/socket, com mesmo JDK/GC/heap")
    parser.add_argument("--high-resolution-timer", action="store_true",
                        help="Ensaio Windows com -XX:+ForceTimeHighResolution somente na JVM filha")
    parser.add_argument("--include-application8", action="store_true",
                        help="Opt-in explícito para incluir candidato aplicação 8; padrão compara apenas 7")
    parser.add_argument("--diagnostic-complete-pairs", action="store_true",
                        help="Completa comparação após gate não atendido; mantém falha no estado e retorno 2")
    parser.add_argument("--prepare-only", action="store_true",
                        help="Prepara/compila sem iniciar carga; --resume-prepared inicia a medição depois")
    parser.add_argument("--resume-prepared", action="store_true",
                        help="Usa somente saída PREPARED cujas fontes compiladas e opções são verificadas")
    parser.add_argument('--historical-sources', type=Path, help='Fontes B1.3 recuperados e conferidos por hash')
    parser.add_argument('--shared-resources', type=Path, help='Cópia comum exata dos recursos do inventário B1.4')
    parser.add_argument('--temporal-diagnostic', action='store_true', help='Capturas/CPU/GC/JIT em JFR; diagnóstico separado, nunca benchmark de aceite')
    args = parser.parse_args()
    if args.temporal_diagnostic and (args.soak or args.teardown or args.scheduler_only):
        parser.error('Diagnóstico temporal não combina com soak/teardown/scheduler')
    if args.teardown and (args.soak or args.scheduler_only):parser.error("Teardown não combina soak/scheduler")
    if args.soak and (args.snapshot_hz != 30 or args.profile not in ("NP","PP") or args.scheduler_only):
        parser.error("Soak exige NP/PP a30Hz, sem scheduler-only")
    warmup_seconds, measured_seconds = (60,600) if args.soak else (10,60)
    if args.scheduler_only and args.snapshot_hz != 30:
        parser.error("O controle sem sockets mede somente o owner a 30 Hz")
    if args.scheduler_only and args.profile != "NN":
        parser.error("O controle sem sockets não executa perfis TCP")
    output = args.output.resolve()
    if not output.is_relative_to(ROOT / ".task-checkpoints"):
        raise RuntimeError("Saída deve permanecer em .task-checkpoints do workspace")
    if args.prepare_only and args.resume_prepared:
        parser.error("Escolha preparação ou retomada")
    if output.exists() and not args.resume_prepared:
        raise RuntimeError("Saída já existe; evidência anterior não será sobrescrita")
    if not args.resume_prepared:
        output.mkdir(parents=True)
    java = shutil.which("java")
    if not java or not shutil.which("javac"):
        raise RuntimeError("JDK existente não localizado")
    java_version = subprocess.check_output([java, '-version'], stderr=subprocess.STDOUT, text=True)
    if not re.search(r'version "17(?:[."+\-])', java_version):
        raise RuntimeError('Calibração requer execução real em JVM17')
    if args.historical_sources is not None:
        args.historical_sources = args.historical_sources.resolve(strict=True)
        if not args.historical_sources.is_relative_to(ROOT / '.task-checkpoints'):
            raise ValueError('Fontes recuperados devem permanecer no workspace')
    common_hashes = shared_resource_hashes(args.shared_resources) if args.shared_resources is not None else None
    versions = ("candidate",) if args.scheduler_only else ("reference-b13", "candidate")
    options = {"repetitions": args.repetitions, "schedulerOnly": args.scheduler_only,
               "snapshotHz": args.snapshot_hz, "sampleFormat": "csv-v2-instrumented", "profile": args.profile, "soak":args.soak,"forcedFullGcSeconds":6 if args.soak else 0,"teardown":args.teardown,
               "highResolutionTimer": args.high_resolution_timer, "includeApplication8": args.include_application8,
               "diagnosticCompletePairs": args.diagnostic_complete_pairs}
    options['temporalDiagnostic'] = args.temporal_diagnostic
    if args.temporal_diagnostic:
        options['temporalInstrumentVersion'] = 'capture-cpu-bracket-v2'
    options.update(historicalSources=str(args.historical_sources) if args.historical_sources else None,
                   sharedResources=str(args.shared_resources.resolve()) if args.shared_resources else None,
                   sharedResourceHashes=common_hashes)
    manifest = output / "summary.json"
    if args.resume_prepared:
        previous = json.loads(manifest.read_text(encoding="utf-8"))
        if previous["state"] != "PREPARED" or previous["options"] != options:
            raise RuntimeError("Retomada exige estado PREPARED e opções idênticas")
        projects = {}
        for version in versions:
            project = output / version
            recorded = json.loads((project / "source-hashes.json").read_text(encoding="utf-8"))
            for relative, digest in recorded.items():
                if hashlib.sha256((project / relative).read_bytes()).hexdigest() != digest:
                    raise RuntimeError(f"Fonte preparada alterada: {relative}")
            artifacts = json.loads((project / "artifact-hashes.json").read_text(encoding="utf-8"))
            current = {str(p.relative_to(project)): hashlib.sha256(p.read_bytes()).hexdigest()
                       for folder in (project / "classes", project / "resources")
                       for p in folder.rglob("*") if p.is_file()}
            if current != artifacts:
                raise RuntimeError(f"Artefatos preparados alterados: {version}")
            projects[version] = (project, os.pathsep.join((str(project / "classes"), str(project / "resources"))))
    else:
        run([java, "-version"], output, output / "java-version.log", 10)
        test_package = ROOT / "server/src/test/java" / PACKAGE
        harness_sources = {name: (test_package / name).read_bytes()
                           for name in ("PresentationLoadProbe.java", "PresentationCalibration.java")}
        if args.temporal_diagnostic:
            harness_sources['PresentationTemporalProbe.java'] = (test_package / 'PresentationTemporalProbe.java').read_bytes()
        projects = {v: prepare(output, v, harness_sources, args.historical_sources, args.shared_resources, args.temporal_diagnostic) for v in versions}
    summary = {"phase": "scheduler-only-30Hz" if args.scheduler_only else f"calibration-{args.profile}-{args.snapshot_hz}Hz",
               "reference": "no game/socket" if args.scheduler_only else "B1.3 before B1.4, not pre-B1 baseline",
               "instrumentation": "source-copy-only, identical cycle probes; fixed arrays120000",
               "rosterFixture":"two real players plus six inert synthetic DTO actors; no NPC AI or assets",
               "socketBuffersRequestedBytes":16384,
               "lagReference": "negative ScheduledFuture.getDelay(NANOSECONDS) inside current invocation",
               "counterScope": f"cycle quantiles cover measured{measured_seconds}s only" if args.scheduler_only else
                   f"client observations include warmup; cycle/phase quantiles cover measured{measured_seconds}s; socket configuration sampled at negotiation",
               "processScope": "one empty scheduled executor, no game or sockets" if args.scheduler_only else
                               "two loopback consumers and server in same JVM; L limits cuts to 2/s; R pauses application/ACK; P also pauses reads",
               "highResolutionTimer": args.high_resolution_timer, "options": options,
               "diagnosticOnly": args.diagnostic_complete_pairs or args.temporal_diagnostic,
               "environment": {"system": platform.system(), "release": platform.release(),
                               "version": platform.version(), "machine": platform.machine(), "cpuCount": os.cpu_count()},
               "fullT30Campaign": False, "results": [], "state": "RUNNING", "startedUnix": time.time()}
    if args.prepare_only:
        summary["state"] = "PREPARED"
        manifest.write_text(json.dumps(summary, indent=2), encoding="utf-8")
        print("Preparação concluída; nenhuma medição iniciada.", flush=True)
        return
    manifest.write_text(json.dumps(summary, indent=2), encoding="utf-8")
    variants = [("candidate", 0, False)] if args.scheduler_only else [
        ("reference-b13", 7, False), ("candidate", 7, False)]
    if args.include_application8 and not args.scheduler_only:
        variants.append(("candidate", 8, True))
    gate_failed = False
    for repetition in range(args.repetitions):
        order = variants if repetition % 2 == 0 else list(reversed(variants))
        for version, application, opt_in in order:
            project, classpath = projects[version]
            label = f"{version}-app{application}-{repetition + 1}"
            result_file = output / (label + ".json")
            argv = [java, "-Xms256m", "-Xmx256m", "-XX:+UseG1GC", "-Dfile.encoding=UTF-8",
                    f"-Xlog:class+load=info:file={label}-classes-%p.log:uptimemillis,level,tags",
                    f"-Dspiritgate.probe.warmupSeconds={warmup_seconds}",f"-Dspiritgate.probe.measuredSeconds={measured_seconds}",
                    "-Djava.awt.headless=true", "-Dspiritgate.network.debug=false",
                    f"-Dspiritgate.network.snapshotHz={args.snapshot_hz}",
                    "-Duser.home=" + str(project / "test-home"), "-Dspiritgate.logs.dir=" + str(project / "test-logs"),
                    "-cp", classpath, "com.projetok.multiplayer.PresentationCalibration", str(application),
                    str(opt_in).lower(), str(result_file), args.profile]
            if args.soak:argv.insert(1,"-Dspiritgate.probe.fullGcSeconds=6")
            if args.temporal_diagnostic:
                argv.insert(1, f'-XX:StartFlightRecording=filename={output / (label+".jfr")},settings=profile,maxsize=64m,dumponexit=true')
            if args.teardown:argv.insert(1,"-Dspiritgate.probe.teardown=true")
            if args.high_resolution_timer:
                argv.insert(1, "-XX:+ForceTimeHighResolution")
            print(f"Iniciando {label}: warmup10s + medição60s", flush=True)
            try:
                run(argv, project, output / (label + ".log"), (600 if args.teardown else warmup_seconds+measured_seconds+30))
                recorded = json.loads((project/'artifact-hashes.json').read_text(encoding='utf-8'))
                expected_origins = {str(project/folder):{name.removeprefix(folder+'/'):digest
                    for name,digest in recorded.items() if name.startswith(folder+'/')}
                    for folder in ('classes','resources')}
                required = ('com.projetok.multiplayer.PresentationCalibration',)
                if not args.scheduler_only:required += ('com.projetok.multiplayer.LocalSimulationServer',)
                origins = loaded_provenance(list(project.glob(label+'-classes-*.log')),classpath,expected_origins,required_main=required)
            except Exception as error:
                summary["state"] = "PROCESS_FAILED"
                summary["finishedUnix"] = time.time()
                summary["failedLabel"] = label
                summary["failure"] = str(error)
                manifest.write_text(json.dumps(summary, indent=2), encoding="utf-8")
                raise
            result = json.loads(result_file.read_text(encoding="utf-8"))
            if args.teardown:
                summary["results"].append({"label":label,"command":argv,"result":result,"gateIssues":[],"loadedProvenance":origins})
                manifest.write_text(json.dumps(summary,indent=2),encoding="utf-8")
                continue
            probe = result["probe"]
            metrics, problems = ({"scope":"scheduler-only"},[]) if args.scheduler_only else instrument_metrics(result_file,args.soak,args.profile)
            if probe["overflow"] or probe["invalidDeadline"] or probe["samples"] < measured_seconds*30-10:
                problems.append("amostra ausente/incompleta")
            if probe["tickP99Ns"] >= 33_330_000:
                problems.append("tick p99 >=33.33ms")
            if probe["lagP99Ns"] > 3_330_000:
                problems.append("lag p99 >3.33ms")
            if probe["maxConsecutiveLateCycles"] >= 3:
                problems.append("três ciclos consecutivos com atraso >33.33ms")
            summary["results"].append({"label": label, "command": argv, "result": result,
                                       "sampleFile": result_file.name + ".samples.csv", "metrics":metrics,"gateIssues": problems,
                                       "loadedProvenance":origins})
            gate_failed |= bool(problems)
            summary["state"] = "GATE_NOT_MET" if gate_failed else "RUNNING"
            if problems and not args.diagnostic_complete_pairs:
                summary["finishedUnix"] = time.time()
            manifest.write_text(json.dumps(summary, indent=2), encoding="utf-8")
            print(f"{label}: {probe}; gateIssues={problems}", flush=True)
            if problems and not args.diagnostic_complete_pairs:
                print("Gate de calibração não atendido; campanha e expansão interrompidas.", flush=True)
                raise SystemExit(2)
    if not args.teardown:summary["aggregateByVariant"] = aggregate_samples(output, summary["results"])
    else:summary["teardownComplete"]=True
    if not args.teardown and not args.scheduler_only:
        aggregates=summary["aggregateByVariant"]
        reference=aggregates.get("reference-b13-app7")
        if reference:
            for variant,values in aggregates.items():
                if not variant.startswith("candidate"):continue
                relative=[]
                for q in (50,95,99):
                    key=f"tickP{q}Ns"
                    if values[key]>reference[key]+max(reference[key]*.1,500_000):relative.append(key+" acima tolerância relativa")
                summary.setdefault("relativeTickGate",{})[variant]=relative
                gate_failed|=bool(relative)
    summary["state"] = "GATE_NOT_MET" if gate_failed else "CALIBRATION_ONLY_COMPLETE"
    summary["comparisonComplete"] = True
    summary["finishedUnix"] = time.time()
    manifest.write_text(json.dumps(summary, indent=2), encoding="utf-8")
    if gate_failed:
        raise SystemExit(2)


if __name__ == "__main__":
    main()
