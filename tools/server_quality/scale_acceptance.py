"""Oráculos e proveniência fail-closed da homologação local SCALE/C2."""
import hashlib
import json
import math
import os
from pathlib import Path
import re
from urllib.parse import unquote, urlparse

ROOT = Path(__file__).resolve().parents[2]
TIMERS = ("owner", "schedulerLag", "capture", "captureSeat0", "captureSeat1",
          "captureSum", "codec", "codecSeat0", "codecSeat1", "write", "eventReceiptLatency")
REQUIRED = ("owner", "schedulerLag", "captureSeat0", "captureSeat1", "captureSum",
            "codecSeat0", "codecSeat1")


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def histogram_delta(start, end, concurrent_snapshots=False):
    """Confere esquema, contagens e monotonicidade antes de subtrair buckets."""
    for sample in (start, end):
        bins = sample.get("histogram")
        if (not isinstance(bins, list) or len(bins) != 256
                or any(type(n) is not int or n < 0 for n in bins)
                or type(sample.get("count")) is not int or sample["count"] < 0
                or (not concurrent_snapshots and sum(bins) != sample["count"])):
            raise ValueError("Histograma inválido ou contagem incoerente")
    delta = [b - a for a, b in zip(start["histogram"], end["histogram"], strict=True)]
    if min(delta) < 0 or end["count"] < start["count"]:
        raise ValueError("Histograma cumulativo regrediu")
    result = {"histogram": delta, "count": sum(delta)}
    if concurrent_snapshots:
        result['exportedCountDelta'] = end['count'] - start['count']
        result['snapshotCountSkew'] = [sample['count'] - sum(sample['histogram']) for sample in (start,end)]
    return result


def bounds(histogram, quantile):
    histogram_delta({"histogram": [0] * 256, "count": 0}, histogram)
    if not 0 < quantile <= 1:
        raise ValueError("Quantil inválido")
    if not histogram["count"]:
        return None, None
    target = math.ceil(histogram["count"] * quantile)
    for index, count in enumerate(histogram["histogram"]):
        target -= count
        if target <= 0:
            exponent, subdivision = divmod(index, 4)
            lower = subdivision if exponent < 2 else 2**exponent + subdivision * 2**(exponent - 2)
            return lower, lower + 2**max(0, exponent - 2)
    raise ValueError("Quantil sem bucket")


def quantiles(histogram):
    return {"p95Ns": bounds(histogram, .95)[1], "p99Ns": bounds(histogram, .99)[1],
            "p99LowerNs": bounds(histogram, .99)[0]}


def upper_gate(value, limit, strict=False):
    if type(value) not in (int, float) or not math.isfinite(value) or value < 0:
        return None
    return value < limit if strict else value <= limit


def combine(values):
    return False if any(value is False for value in values) else None if any(value is not True for value in values) else True


def absolute(window):
    """Métrica ausente permanece inconclusiva e nunca aprova o gate."""
    metric = lambda timer, key: window.get(timer, {}).get(key)
    streaks = window.get("lagStreaksOverTickDelta")
    return {
        "owner": upper_gate(metric("owner", "p99Ns"), 33_333_000, True),
        "scheduler": combine([upper_gate(metric("schedulerLag", "p99Ns"), 3_330_000),
                              None if type(streaks) is not int or streaks < 0 else streaks == 0]),
        "capture": combine([upper_gate(metric("captureSum", "p99Ns"), 2_000_000), *[
            upper_gate(metric(f"captureSeat{seat}", key), limit)
            for seat in (0, 1) for key, limit in (("p95Ns", 500_000), ("p99Ns", 1_000_000))]]),
        "codec": combine([upper_gate(metric(f"codecSeat{seat}", "p99Ns"), 2_000_000) for seat in (0, 1)]),
    }


def accepted(gates):
    return bool(gates) and all(value is True for value in gates.values())


def aggregate(summaries):
    """Soma frequências compatíveis; não faz média de percentis ou oculta réplicas."""
    if len(summaries) != 3:
        raise ValueError("Agregação exige três processos independentes")
    keys = ("players", "seed", "warmup", "seconds", "hz", "actions", "behavior", "profiles", "delay", "cycles")
    signature = {key: summaries[0]["config"][key] for key in keys}
    for sample in summaries:
        if ({key: sample["config"][key] for key in keys} != signature
                or len(sample["histograms"]) != 1 or len(sample["windows"]) != 1):
            raise ValueError("Histogramas de células incompatíveis")
        for timer, histogram in sample['histograms'][0].items():
            if sample['windows'][0].get(timer) != quantiles(histogram):
                raise ValueError('Percentis individuais divergem dos buckets: ' + timer)
    histograms = {}
    for timer in TIMERS:
        entries = [sample["histograms"][0].get(timer) for sample in summaries]
        if any(entry is None for entry in entries):
            if timer in REQUIRED:
                raise ValueError("Métrica obrigatória ausente: " + timer)
            continue
        for entry in entries:
            bounds(entry, .99)
        bins = [sum(entry["histogram"][i] for entry in entries) for i in range(256)]
        histograms[timer] = {"histogram": bins, "count": sum(bins)}
    window = {timer: quantiles(entry) for timer, entry in histograms.items()}
    streaks = [sample["windows"][0].get("lagStreaksOverTickDelta") for sample in summaries]
    window["lagStreaksOverTickDelta"] = sum(streaks) if all(type(n) is int and n >= 0 for n in streaks) else None
    individual = [absolute(sample["windows"][0]) for sample in summaries]
    gates = absolute(window)
    return {"config": signature, "histograms": histograms, "window": window,
            "individualGates": individual, "aggregateGates": gates,
            "accepted": all(accepted(item) for item in individual) and accepted(gates)}


def validate_diagnostic_evidence(diagnostic):
    """Recalcula os gates, rejeita duplicações e confere as três réplicas de cada célula."""
    expected_cells = {(hz,profile) for hz in (10,15,30) for profile in ('N/N','N/L','N/P','L/L','P/P','N/R')}
    cells = diagnostic.get('cells', [])
    if (diagnostic.get('state') != 'ABSOLUTE_DIAGNOSTICS_PASS' or len(cells) != 18
            or {(c.get('hz'),c.get('profile')) for c in cells} != expected_cells):
        raise ValueError('Matriz diagnóstica ausente, duplicada ou incompleta')
    for cell in cells:
        if len(cell.get('individual', [])) != 3 or cell.get('accepted') is not True:
            raise ValueError('Célula sem três réplicas aprovadas')
        entries = cell.get('series', {}).get('cand', [])
        recalculated = aggregate(entries)
        if (recalculated['config']['hz'] != cell['hz']
                or '/'.join(recalculated['config']['profiles']) != cell['profile']
                or not recalculated['accepted'] or recalculated != cell['aggregate']['cand']
                or any(item.get('candidateAbsolute') != absolute(sample['windows'][0])
                       for item,sample in zip(cell['individual'],entries,strict=True))):
            raise ValueError('Gates diagnósticos incoerentes com as amostras')
    return True


def verified_roots(manifest_path, candidate, reference=None, driver=None):
    """Diretórios completos, hashes exatos e baseline aprovada; sem fallback candidato."""
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    if manifest.get("humanApproved") is not True or manifest.get("baseline") != "SCALE-005.2-LOCAL/60312c0c":
        raise ValueError("Baseline sem aprovação humana registrada")
    roles = [("candidate", candidate), ("reference", reference), ("driver", driver)]
    result = {}
    for role, requested in roles:
        if requested is None:
            continue
        entry = manifest["roots"][role]
        folder = (ROOT / entry["path"]).resolve(strict=True)
        if requested.resolve(strict=True) != folder or not folder.is_dir():
            raise ValueError("Diretório de proveniência divergente: " + role)
        actual = {}
        for path in folder.rglob("*"):
            if path.is_symlink():
                raise ValueError("Link em árvore congelada")
            if path.is_file():
                actual[path.relative_to(folder).as_posix()] = sha256(path)
        if not actual or actual != entry["sha256"]:
            raise ValueError("Árvore vazia, incompleta ou modificada: " + role)
        if role != "driver" and "com/projetok/multiplayer/ScaleTcpServer.class" not in actual:
            raise ValueError("Referência sem servidor completo")
        for name in actual:
            if name.endswith(".class") and (folder / name).read_bytes()[6:8] != b"\x00=":
                raise ValueError("Bytecode diferente de Java17")
        result[str(folder)] = actual
    return manifest, result


def loaded_provenance(log_paths, classpath, expected, server_pid=None, required_main=None):
    """Confere a origem efetiva de todas as classes do projeto nos dois processos."""
    roots = [Path(path).resolve() for path in classpath.split(os.pathsep)]
    if any(str(folder) not in expected for folder in roots):
        raise ValueError("Classpath contém raiz não autorizada")
    result = []
    for path in log_paths:
        classes = {}
        for line in path.read_text(encoding="utf-8").splitlines():
            match = re.search(r'\[class,load\]\s+(com\.projetok\.[^ ]+) source: (.+)$', line)
            if not match:
                continue
            name, source = match.groups()
            if "/0x" in name:  # Classe oculta gerada pela JVM a partir de uma classe já verificada.
                continue
            relative = name.replace('.', '/') + '.class'
            origin = next((folder for folder in roots if relative in expected[str(folder)]), None)
            parsed = urlparse(source)
            source_path = unquote(parsed.path)
            if os.name == 'nt' and re.match(r'/[A-Za-z]:/', source_path):
                source_path = source_path[1:]
            if origin is None or parsed.scheme != 'file' or Path(source_path).resolve() != origin:
                raise ValueError("Origem carregada divergente: " + name + " de " + source)
            if sha256(origin / relative) != expected[str(origin)][relative]:
                raise ValueError("Classe alterada durante execução")
            classes[name] = {"root": str(origin), "sha256": expected[str(origin)][relative]}
        pid = int(re.search(r'(\d+)\.log$', path.name)[1])
        required = required_main if required_main is not None else (
            'com.projetok.multiplayer.' + ('ScaleTcpServer' if pid == server_pid else 'ScalePlayerSimulator'),)
        if any(name not in classes for name in required):
            raise ValueError("Processo sem classe principal verificável: " + str(pid))
        result.append({"pid": pid, "classes": classes})
    if ((required_main is None and (len(result) != 2 or server_pid not in {item['pid'] for item in result}))
            or (required_main is not None and len(result) != 1)):
        raise ValueError("Proveniência incompleta dos dois processos")
    return result
