"""Mede retenção estrutural em JVM isolada, sem instalar agentes ou dependências externas."""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import platform
from pathlib import Path
import shutil
import subprocess

ROOT = Path(__file__).resolve().parents[2]
PACKAGE = Path("com/projetok/multiplayer")
PROBES = ("PresentationRetentionAgent", "PresentationRetentionProbe")


def execute(argv: list[str], directory: Path, log: Path) -> None:
    """Registra cada subprocesso em arquivo novo; falha/timeout nunca aprova a medição."""
    flags = subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0
    with log.open("x", encoding="utf-8") as stream:
        completed = subprocess.run(argv, cwd=directory, stdout=stream, stderr=subprocess.STDOUT,
                                   timeout=180, creationflags=flags)
    if completed.returncode:
        raise RuntimeError(f"Falha {completed.returncode}: {log}")


def inventory(folder: Path) -> dict[str, str]:
    """Inventaria somente a cópia isolada que será efetivamente compilada."""
    return {p.relative_to(folder).as_posix(): hashlib.sha256(p.read_bytes()).hexdigest()
            for p in sorted(folder.rglob("*")) if p.is_file()}


def main() -> None:
    """Separa preparação sem compilação da execução autorizada em janela sem benchmarks."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--max-dtos", action="store_true",
                        help="Envelope sintético de DTOs máximos válidos, com codec real conferido por corte")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--prepare-only", action="store_true")
    mode.add_argument("--resume-prepared", action="store_true")
    args = parser.parse_args()
    output = args.output.resolve()
    if not output.is_relative_to(ROOT / ".task-checkpoints"):
        parser.error("Saída deve permanecer em .task-checkpoints do workspace")
    if not args.resume_prepared:
        output.mkdir(parents=True, exist_ok=False)
        for relative, destination in (("server/src/main/java", "src"),
                                      ("server/src/main/resources", "resources")):
            source = ROOT / relative
            for path in [source, *source.rglob("*")]:
                if path.is_symlink() or path.is_junction():
                    raise RuntimeError(f"Link recusado: {path}")
            shutil.copytree(source, output / destination)
        for name in PROBES:
            source = ROOT / "server/src/test/java" / PACKAGE / (name + ".java")
            shutil.copyfile(source, output / "src" / PACKAGE / source.name)
        (output / "prepared.json").write_text(json.dumps(
            {"sources": inventory(output / "src"), "resources": inventory(output / "resources"), "maxDtos": args.max_dtos},
            indent=2), encoding="utf-8")
    else:
        prepared = json.loads((output / "prepared.json").read_text(encoding="utf-8"))
        if ({k: prepared[k] for k in ("sources", "resources")}
                != {"sources": inventory(output / "src"), "resources": inventory(output / "resources")}
                or prepared.get("maxDtos", False) != args.max_dtos):
            raise RuntimeError("Cópia preparada diverge do inventário; não recompilar silenciosamente")
    if args.prepare_only:
        print(json.dumps({"state": "PREPARED_NOT_COMPILED", "output": str(output)}))
        return
    classes = output / "classes"
    classes.mkdir(exist_ok=False)
    java, javac, jar = (shutil.which(tool) for tool in ("java", "javac", "jar"))
    if not all((java, javac, jar)):
        raise RuntimeError("JDK existente com java/javac/jar é obrigatório; nada foi instalado")
    source_args = output / "sources.args"
    source_args.write_text("\n".join('"' + str(path).replace("\\", "/") + '"'
                                   for path in sorted((output / "src").rglob("*.java"))), encoding="utf-8")
    execute([javac, "--release", "17", "-encoding", "UTF-8", "-d", str(classes),
             "@" + str(source_args)], output, output / "compile.log")
    manifest = output / "agent.mf"
    manifest.write_text("Manifest-Version: 1.0\nPremain-Class: com.projetok.multiplayer.PresentationRetentionAgent\n\n",
                        encoding="utf-8")
    agent = output / "retention-agent.jar"
    execute([jar, "cfm", str(agent), str(manifest), "-C", str(classes),
             str(PACKAGE / "PresentationRetentionAgent.class")], output, output / "package.log")
    home = output / "home"
    home.mkdir()
    execute([java, "-Xms64m", "-Xmx256m", "-XX:+UseG1GC", "-Djava.awt.headless=true",
             "-Duser.home=" + str(home), "-Dspiritgate.logs.dir=" + str(output / "logs"),
             "--add-opens=java.base/java.util=ALL-UNNAMED",
             "--add-opens=java.base/java.lang=ALL-UNNAMED", "-javaagent:" + str(agent),
             "-cp", os.pathsep.join((str(classes), str(output / "resources"))),
             "com.projetok.multiplayer.PresentationRetentionProbe"]
            + (["--max-dtos"] if args.max_dtos else []), output, output / "probe.json")
    result = json.loads((output / "probe.json").read_text(encoding="utf-8"))
    checks = result["measurements"]
    valid = len(checks) == 2 and [v["slotsPerObserver"] for v in checks] == [17, 18]
    valid &= all(v["ledgerPerObserver"] == 32 and v["eachObserverWithin256KiB"] for v in checks)
    valid &= result.get("maxDtoSynthetic", False) == args.max_dtos
    if args.max_dtos:
        valid &= result.get("maxDtoPayloadCodecValidated", False)
    summary = {"state": ("PASS_SYNTHETIC_MAXDTO_FIXTURE_AND_ENVELOPE" if args.max_dtos
                         else "PASS_MEASURED_FIXTURE_AND_SYNTHETIC_ENVELOPE") if valid else "FAIL",
               "gateBytesPerObserver": 262144, "natural18Claimed": False,
               "platform": platform.platform(), "machine": platform.machine(),
               "jvmConfiguration": ["-Xms64m", "-Xmx256m", "-XX:+UseG1GC", "-Djava.awt.headless=true"],
               "javaExecutable": java, "javacExecutable": javac,
               "maxDtos": args.max_dtos,
               "scopeLimitation": ("MAXDTO is synthetic, codec-validated, not a claim of gameplay reachability. " if args.max_dtos else "")
                                  + "Real lifecycle fixture: two players, skill5, 15 prior terminals plus two active. "
                                  "Synthetic envelope adds real independent terminal slot. Extra DTO G/K graphs "
                                  "are counted conservatively for this fixture; not a general dominator retained-heap proof "
                                  "or a maximum over arbitrary gameplay sheet contents.",
               "agentSha256": hashlib.sha256(agent.read_bytes()).hexdigest(), "result": result}
    (output / "summary.json").write_text(json.dumps(summary, indent=2), encoding="utf-8")
    print(json.dumps(summary, indent=2))
    if not valid:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
