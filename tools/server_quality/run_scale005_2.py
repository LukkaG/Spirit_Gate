"""Reproduz a campanha SCALE app9/C2. A calibração B1.5 tem runner próprio."""

import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import sys
from scale_acceptance import (absolute, accepted, aggregate, bounds, histogram_delta,
                              loaded_provenance, quantiles, sha256, verified_roots,
                              validate_diagnostic_evidence)


PROFILES = ("N/N", "N/L", "N/P", "L/L", "P/P", "N/R")
FREQUENCIES = (10, 15, 30)
DELAYS = {"N/N": 100, "N/L": 50, "N/P": 0, "L/L": 250, "P/P": 0, "N/R": 0}


def percentile_bounds(start, end, quantile):
    return bounds(histogram_delta(start, end), quantile)


def summarize(path):
    rows = [json.loads(line) for line in path.read_text(encoding="utf-8").splitlines()]
    config = next(row["data"] for row in rows if row["type"] == "config")
    starts = [row["data"] for row in rows if row["type"] == "measurementStart"]
    ends = [row["data"] for row in rows if row["type"] == "measurementEnd"]
    cycles = [row["data"] for row in rows if row["type"] == "cycle"]
    idle = [row["data"] for row in rows if row["type"] == "afterClients"]
    stop = next((row["data"] for row in rows if row["type"] == "teardown"), {})
    resources = ("players", "peerSockets", "reservedSockets", "transportPairs",
                 "liveObservations", "negotiations", "backlogGlobalSequences", "terminalDebt",
                 "sharedLedgerSlots", "connections")
    windows, histograms = [], []
    for start, end in zip(starts, ends, strict=True):
        values, timers = {}, {}
        for timer in ("owner", "schedulerLag", "capture", "captureSeat0", "captureSeat1",
                      "captureSum", "codec", "codecSeat0", "codecSeat1", "write", "eventReceiptLatency"):
            if timer in start and timer in end:
                timers[timer] = histogram_delta(start[timer], end[timer], concurrent_snapshots=True)
                values[timer] = quantiles(timers[timer])
        for key in ("gcCollections", "gcMillis", "compilationMillis", "ownerRunningNs",
                    "ownerRunQueueNs", "lagStreaksOverTick"):
            if start.get(key) is not None and end.get(key) is not None:
                values[key + "Delta"] = end[key] - start[key]
        values["tps"] = ((end["owner"]["count"] - start["owner"]["count"]) * 1e9
                         / (end["uptimeNs"] - start["uptimeNs"]))
        values["jvmUptimeMillis"] = [start.get("jvmUptimeMillis"), end.get("jvmUptimeMillis")]
        windows.append(values)
        histograms.append(timers)
    complete = (len(cycles) == len(idle) == len(windows) == config["cycles"]
                and stop.get("terminated") is True
                and all(sample.get(key) == 0 for sample in [*idle, stop] for key in resources))
    return {"config": config, "windows": windows, "histograms": histograms, "cycles": len(cycles),
            "teardownComplete": complete, "losses": stop.get("lossesByReason"),
            "eventsProduced": stop.get("eventsProduced"), "writeTimeouts": stop.get("writeTimeouts"),
            "terminalObligationsUnfulfilled": stop.get("terminalObligationsUnfulfilled"),
            "correlation": correlate(stop.get("deliveryTrace", ()), [
                entry for cycle in cycles for peer in cycle["players"] for entry in peer.get("deliveryTrace", ())]),
            "peerErrors": [peer.get("error") for cycle in cycles for peer in cycle["players"]
                           if peer.get("error")]}


def correlate(server, clients):
    def keys(trace, kind):
        return {tuple(item[field] for field in ("authority", "context", "generation", "destination"))
                + (json.dumps(item["key"], sort_keys=True),) for item in trace if item["kind"] == kind}

    result = {}
    for channel in ("event", "terminal"):
        offered = keys(server, channel + "-offer") | keys(server, channel + "-reoffer")
        read = keys(clients, channel + "-page-read")
        sent = keys(clients, channel + "-receipt-sent")
        accepted = keys(server, channel + "-receipt")
        result[channel] = {"offered": len(offered), "read": len(read), "sent": len(sent),
                           "accepted": len(accepted), "matched": len(offered & read & sent & accepted)}
    return result


def post_gc(path):
    """Heap imediatamente após GC, em KiB, isolado pelo PID da JVM servidora."""
    points = []
    after = None
    for line in path.read_text(encoding="utf-8").splitlines():
        boundary = re.search(r"GC\((\d+)\) Heap after GC", line)
        if boundary:
            after = int(boundary[1])
        match = re.search(r"\[(\d+)ms\].*garbage-first heap.* used (\d+)K", line)
        if after is not None and match:
            points.append({"gcId": after, "uptimeMs": int(match[1]), "usedBytes": 1024 * int(match[2])})
            after = None
    return points


def pressure_verdict(profile, summary):
    expected = sum(mode in ("P", "R") for mode in profile.split("/"))
    losses = summary["losses"] or {}
    return losses.get("DEADLINE") == expected and not summary["writeTimeouts"] and not any(
        count for reason, count in losses.items() if reason != "DEADLINE")


def command(java, classpath, output, name, profile, hz, delay, warmup, seconds,
            behavior, cycles, trace, expected=None):
    target = output / (name + ".jsonl")
    sandbox = output / name
    sandbox.mkdir()
    (sandbox / "tmp").mkdir()
    (sandbox / "home").mkdir()
    (sandbox / "logs").mkdir()
    env = os.environ.copy()
    env["JAVA_TOOL_OPTIONS"] = (
        '-Djava.awt.headless=true -XX:ActiveProcessorCount=4 -Xms256m -Xmx256m -XX:+UseG1GC '
        f'-Duser.home="{sandbox / "home"}" -Djava.io.tmpdir="{sandbox / "tmp"}" '
        f'-Dspiritgate.logs.dir="{sandbox / "logs"}" '
        f'-Dspiritgate.scale.tracePages={str(trace).lower()} '
        '-Xlog:gc*=info,gc+heap=debug,safepoint:file=gc-%p.log:time,uptimemillis,level,tags '
        '-Xlog:class+load=info:file=classes-%p.log:uptimemillis,level,tags')
    argv = [java, "-cp", classpath, "com.projetok.multiplayer.ScalePlayerSimulator",
            "players=2", "seed=42", f"warmup={warmup}", f"seconds={seconds}", f"hz={hz}",
            "actions=5", f"behavior={behavior}", f"profiles={profile}", f"delay={delay}",
            f"cycles={cycles}", f"out={target}"]
    (sandbox / "command.json").write_text(
        json.dumps({"argv": argv, "JAVA_TOOL_OPTIONS": env["JAVA_TOOL_OPTIONS"]}, indent=2),
        encoding="utf-8")
    with (sandbox / "process.log").open("w", encoding="utf-8") as log:
        result = subprocess.run(argv, cwd=sandbox, env=env, stdout=log, stderr=subprocess.STDOUT,
                                timeout=cycles * (warmup + seconds + 55) + 30)
    result.check_returncode()
    summary = summarize(target)
    gc_log = sandbox / f'gc-{summary["config"]["serverPid"]}.log'
    summary["postGcSamples"] = post_gc(gc_log) if gc_log.exists() else []
    summary["observedExpectedDeadlines"] = pressure_verdict(profile, summary)
    if expected is not None:
        summary["loadedProvenance"] = loaded_provenance(
            list(sandbox.glob('classes-*.log')), classpath, expected, summary["config"]["serverPid"])
    (sandbox / "summary.json").write_text(json.dumps(summary, indent=2), encoding="utf-8")
    if not summary["teardownComplete"]:
        raise RuntimeError(f"Teardown incompleto em {target}")
    if profile == "P/P" and not (summary["eventsProduced"] or 0) > 0:
        raise RuntimeError(f"P/P sem pressão de eventos em {target}")
    if not summary["observedExpectedDeadlines"]:
        raise RuntimeError(f"Prazos observados divergem do perfil em {target}")
    return summary


def compare(reference, candidate):
    baseline = reference["windows"][0]["owner"]
    actual = candidate["windows"][0]
    owner_upper = actual["owner"]["p99Ns"]
    owner_lower = actual["owner"]["p99LowerNs"]
    limit_lower = baseline["p99LowerNs"] + max(.1 * baseline["p99LowerNs"], 500_000)
    limit_upper = baseline["p99Ns"] + max(.1 * baseline["p99Ns"], 500_000)
    owner_result = (False if owner_lower >= 33_333_000 or owner_lower > limit_upper
                    else True if owner_upper < 33_333_000 and owner_upper <= limit_lower
                    else None)
    cut = actual.get("captureSum", {}).get("p99Ns")
    seat0 = actual.get("captureSeat0", {})
    seat1 = actual.get("captureSeat1", {})
    codec = [actual.get(f"codecSeat{seat}", {}).get("p99Ns") for seat in (0, 1)]
    return {
        "owner": owner_result,
        "scheduler": actual["schedulerLag"]["p99Ns"] <= 3_330_000
        and actual.get("lagStreaksOverTickDelta") == 0,
        "capture": None if not cut or not seat0.get("p99Ns") or not seat1.get("p99Ns")
        else cut <= 2_000_000 and all(seat["p95Ns"] <= 500_000 and seat["p99Ns"] <= 1_000_000
                                      for seat in (seat0, seat1)),
        "codec": max(codec) <= 2_000_000 if all(codec) else None,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("phase", choices=("diagnostic", "campaign", "cycles", "trace", "summarize"))
    parser.add_argument("--java", default="java")
    parser.add_argument("--candidate", type=Path, help="Classes principais compiladas em JVM17")
    parser.add_argument("--reference", type=Path, help="Baseline completa aprovada; nunca usa fallback candidato")
    parser.add_argument("--driver", type=Path, help="Overlay comum do simulador e da supervisão")
    parser.add_argument("--output", type=Path)
    parser.add_argument("--input", type=Path)
    parser.add_argument("--provenance-manifest", type=Path, help="Aprovação e hashes das árvores congeladas")
    parser.add_argument("--diagnostic-evidence", type=Path, help="Resumo completo e aprovado da matriz para autorizar soak")
    args = parser.parse_args()
    if args.phase == "summarize":
        if not args.input:
            parser.error("Informe --input JSONL")
        print(json.dumps(summarize(args.input), indent=2))
        return
    if sys.platform != "linux" or not args.candidate or not args.output:
        parser.error("A campanha requer Linux, --candidate e --output")
    java = args.java if args.java == "java" else str(Path(args.java).resolve())
    version = subprocess.check_output([java, "-version"], stderr=subprocess.STDOUT, text=True)
    if not re.search(r'version "17(?:[."+\-])', version):
        parser.error("A campanha requer execução em JVM17")
    if not args.provenance_manifest:
        parser.error("Execução requer --provenance-manifest")
    manifest, expected = verified_roots(args.provenance_manifest, args.candidate, args.reference, args.driver)
    candidate = str(args.candidate.resolve(strict=True))
    if args.phase == "diagnostic":
        if not args.reference or not args.driver:
            parser.error("diagnostic requer --reference e --driver")
        driver = str(args.driver.resolve(strict=True))
        reference = str(args.reference.resolve(strict=True))
        variants = (("ref", os.pathsep.join((driver, reference))),
                    ("cand", os.pathsep.join((driver, candidate))))
    output = args.output.resolve()
    output.mkdir(parents=True)
    (output / "java-version.txt").write_text(version, encoding="utf-8")
    if args.phase == "diagnostic":
        state = {"state": "RUNNING", "cells": [], "controlOnly": True,
                 "historical0051": "UNAVAILABLE_REPLACEMENT_HUMAN_APPROVED",
                 "futureRelativeBudget": "+max(10%,0.5ms)",
                 "provenanceManifestSha256": sha256(args.provenance_manifest),
                 "runnerSha256": sha256(Path(__file__)),
                 "oracleSha256": sha256(Path(__file__).with_name('scale_acceptance.py'))}
        state_path = output / 'diagnostic-summary.json'
        def save():
            state_path.write_text(json.dumps(state, indent=2), encoding='utf-8')
        save()
        try:
            for hz in FREQUENCIES:
                for profile in PROFILES:
                    series = {"ref": [], "cand": []}
                    cell = {"hz": hz, "profile": profile, "individual": [], "series": series}
                    state["cells"].append(cell)
                    for rep in range(1, 4):
                        results = {}
                        name = f"{rep}-{hz}-{profile.replace('/', '')}"
                        for variant, cp in (variants if rep % 2 else variants[::-1]):
                            results[variant] = command(java, cp, output, f"{variant}-{name}",
                                profile, hz, DELAYS[profile], 10, 60,
                                "THUNDER" if profile == "P/P" else "BOW", 1, False, expected)
                            series[variant].append(results[variant])
                        individual = {"candidateAbsolute": absolute(results["cand"]["windows"][0]),
                                      "referenceAbsolute": absolute(results["ref"]["windows"][0]),
                                      "repeatabilityControl": compare(results["ref"], results["cand"]),
                                      "controlIsAcceptance": False}
                        cell["individual"].append(individual)
                        (output / f"compare-{name}.json").write_text(json.dumps(individual, indent=2), encoding="utf-8")
                        save()
                    cell["aggregate"] = {variant: aggregate(values) for variant, values in series.items()}
                    cell["accepted"] = cell["aggregate"]["cand"]["accepted"]
                    save()
                    if not cell["accepted"]:
                        state["state"] = "GATE_NOT_MET"
                        save()
                        raise SystemExit(2)
            state["state"] = "ABSOLUTE_DIAGNOSTICS_PASS"
            save()
        except Exception as error:
            state.update(state="INVALID_OR_PROCESS_FAILED", failure=str(error))
            save()
            raise
    elif args.phase == "campaign":
        if not args.diagnostic_evidence:
            parser.error("campaign requer --diagnostic-evidence aprovado")
        diagnostic = json.loads(args.diagnostic_evidence.read_text(encoding='utf-8'))
        validate_diagnostic_evidence(diagnostic)
        if (diagnostic.get('provenanceManifestSha256') != sha256(args.provenance_manifest)
                or diagnostic.get('runnerSha256') != sha256(Path(__file__))
                or diagnostic.get('oracleSha256') != sha256(Path(__file__).with_name('scale_acceptance.py'))):
            raise ValueError("Diagnósticos ausentes, incompletos ou de outro instrumento/artefato")
        critical = {'N/P': [], 'P/P': []}
        for rep in range(1, 4):
            for profile in ("N/P", "P/P"):
                result = command(java, candidate, output, f"soak-{rep}-{profile.replace('/', '')}",
                        profile, 30, 0, 60, 600, "THUNDER" if profile == "P/P" else "BOW", 1, False, expected)
                critical[profile].append(result)
                if not accepted(absolute(result['windows'][0])):
                    raise ValueError('Critério absoluto reprovado/inconclusivo no soak: ' + profile)
        for profile, series in critical.items():
            result = aggregate(series)
            (output / ('aggregate-' + profile.replace('/', '') + '.json')).write_text(json.dumps(result, indent=2), encoding='utf-8')
            if not result['accepted']:
                raise ValueError('Soak agregado não aprovado: ' + profile)
        healthy = command(java, candidate, output, "healthy", "N/N", 30, 0, 60, 1800, "BOW", 1, False, expected)
        if not accepted(absolute(healthy['windows'][0])):
            raise ValueError('Critério absoluto reprovado/inconclusivo no saudável')
    elif args.phase == "cycles":
        command(java, candidate, output, "cycles", "N/N", 10, 0, 0, 1, "THUNDER", 100, False, expected)
    else:
        trace = command(java, candidate, output, "trace", "N/N", 10, 50, 0, 4, "THUNDER", 1, True, expected)
        if not all(channel["matched"] > 0 for channel in trace["correlation"].values()):
            raise RuntimeError("Amostra de correlação sem correspondências nos dois canais")


if __name__ == "__main__":
    main()
