"""Reutiliza classes verificadas para 100 teardowns por variante, sem recompilar ou medir carga concorrente."""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import time

ROOT = Path(__file__).resolve().parents[2]


def verify(project: Path) -> None:
    """Recusa fontes ou artefatos diferentes da preparação, inclusive arquivo extra em classes."""
    recorded = json.loads((project / "source-hashes.json").read_text(encoding="utf-8"))
    for relative, digest in recorded.items():
        if hashlib.sha256((project / relative).read_bytes()).hexdigest() != digest:
            raise RuntimeError("Fonte preparada alterada: " + relative)
    expected = json.loads((project / "artifact-hashes.json").read_text(encoding="utf-8"))
    actual = {str(p.relative_to(project)): hashlib.sha256(p.read_bytes()).hexdigest()
              for folder in (project / "classes", project / "resources") for p in folder.rglob("*") if p.is_file()}
    if expected != actual:
        raise RuntimeError("Artefatos preparados alterados: " + project.name)


def main() -> None:
    """Cada JVM sequencial executa seus próprios 100 ciclos; falha interrompe as demais."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--prepared", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    prepared, output = args.prepared.resolve(), args.output.resolve()
    if any(not p.is_relative_to(ROOT / ".task-checkpoints") for p in (prepared, output)):
        parser.error("Preparação e saída devem estar em .task-checkpoints")
    manifest = json.loads((prepared / "summary.json").read_text(encoding="utf-8"))
    if manifest["state"] != "PREPARED" or not manifest["options"]["includeApplication8"]:
        parser.error("Exige preparação intacta com as três variantes; não altera suas opções")
    for version in ("reference-b13", "candidate"):
        verify(prepared / version)
    java = shutil.which("java")
    if not java:
        raise RuntimeError("Java existente não localizado")
    version = subprocess.run([java, "-version"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=True).stdout
    if version != (prepared / "java-version.log").read_bytes():
        raise RuntimeError("JDK de execução diverge do JDK preparado")
    output.mkdir(parents=True, exist_ok=False)
    summary = dict(state="RUNNING", prepared=str(prepared), scope="100 sequential two-peer/cast cycles per variant; not a tick performance benchmark", startedUnix=time.time(), results=[])
    target = output / "summary.json"

    def save():
        target.write_text(json.dumps(summary, indent=2, ensure_ascii=False), encoding="utf-8")

    save()
    for version_name, application, opt_in in (("reference-b13", 7, False), ("candidate", 7, False), ("candidate", 8, True)):
        project = prepared / version_name
        verify(project)
        label = f"{version_name}-app{application}"
        home = output / (label + "-home")
        home.mkdir()
        result_file = output / (label + ".json")
        command = [java, "-Xms256m", "-Xmx256m", "-XX:+UseG1GC", "-Dfile.encoding=UTF-8",
                   "-Djava.awt.headless=true", "-Dspiritgate.network.debug=false",
                   "-Dspiritgate.network.snapshotHz=30", "-Dspiritgate.probe.teardown=true",
                   "-Duser.home=" + str(home), "-Dspiritgate.logs.dir=" + str(output / (label + "-logs")),
                   "-cp", os.pathsep.join((str(project / "classes"), str(project / "resources"))),
                   "com.projetok.multiplayer.PresentationCalibration", str(application), str(opt_in).lower(), str(result_file), "NN"]
        print("100 ciclos: " + label, flush=True)
        row = dict(label=label, command=command)
        summary["results"].append(row)
        try:
            with (output / (label + ".log")).open("x", encoding="utf-8") as stream:
                completed = subprocess.run(command, cwd=project, stdout=stream, stderr=subprocess.STDOUT, timeout=600)
            row["exitCode"] = completed.returncode
            if completed.returncode:
                raise RuntimeError(f"Teardown falhou: {label}, exit {completed.returncode}")
            row["result"] = json.loads(result_file.read_text(encoding="utf-8"))
            if row["result"].get("cycles") != 100 or not row["result"].get("heapGatePassed"):
                raise RuntimeError("Resultado não comprova 100 ciclos e heap")
        except BaseException as error:
            summary["state"] = "STOPPED_ON_FAILURE"
            summary["failure"] = str(error)
            summary["finishedUnix"] = time.time()
            save()
            raise
        save()
    summary["state"] = "PASS_100_CYCLES_PER_VARIANT"
    summary["finishedUnix"] = time.time()
    save()


if __name__ == "__main__":
    main()
