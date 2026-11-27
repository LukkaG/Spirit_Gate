"""Empacota e ensaia o servidor dedicado com JDK 17 existente, sem Maven ou rede externa."""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import platform
import re
import shutil
import signal
import socket
import subprocess
import time

ROOT = Path(__file__).resolve().parents[2]


def main() -> None:
    """Usa uma pasta nova de evidências; SIGTERM só é ensaiado em plataforma POSIX."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    output = args.output.resolve()
    if not output.is_relative_to(ROOT / ".task-checkpoints"):
        parser.error("Saída deve ficar em .task-checkpoints deste checkout")
    output.mkdir(parents=True, exist_ok=False)
    executables = {name: shutil.which(name) for name in ("java", "javac", "jar")}
    if not all(executables.values()):
        raise RuntimeError("JDK 17 existente com java/javac/jar é pré-requisito; nada será instalado")
    summary = {"platform": platform.platform(), "commands": [], "cases": [], "state": "RUNNING",
               "closedPortProbeTimeoutSeconds": 5, "closedPortEvidence": "ConnectionRefusedError required"}
    manifest = output / "summary.json"

    def record() -> None:
        manifest.write_text(json.dumps(summary, indent=2), encoding="utf-8")

    def run(command: list[str], cwd: Path, log: Path, expected: int = 0) -> None:
        summary["commands"].append(command)
        record()
        with log.open("x", encoding="utf-8") as stream:
            result = subprocess.run(command, cwd=cwd, stdout=stream, stderr=subprocess.STDOUT,
                                    timeout=120, creationflags=subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0)
        if result.returncode != expected:
            raise RuntimeError(f"Retorno inesperado {result.returncode}: {log}")
        summary["cases"].append({"log": log.name, "exitCode": result.returncode})
        record()

    try:
        run([executables["java"], "-version"], output, output / "java-version.log")
        if not re.search(r'version "17[.\"]', (output / "java-version.log").read_text(encoding="utf-8")):
            raise RuntimeError("O smoke exige runtime Java 17; conferir o JDK selecionado no PATH")
        sources = sorted((ROOT / "server/src/main/java").rglob("*.java"))
        summary["sourceHashes"] = {str(p.relative_to(ROOT)): hashlib.sha256(p.read_bytes()).hexdigest() for p in sources}
        classes = output / "classes"
        classes.mkdir()
        argfile = output / "sources.txt"
        argfile.write_text("\n".join('"' + p.as_posix() + '"' for p in sources), encoding="utf-8")
        run([executables["javac"], "--release", "17", "-encoding", "UTF-8", "-d", str(classes), "@" + str(argfile)],
            output, output / "compile.log")
        resources = ROOT / "server/src/main/resources"
        jar = output / "spiritgate-c1-test.jar"
        command = [executables["jar"], "--create", "--file", str(jar), "--main-class",
                   "com.projetok.multiplayer.LocalSimulationServer", "-C", str(classes), "."]
        if resources.exists():
            command += ["-C", str(resources), "."]
        run(command, output, output / "package.log")
        digest = hashlib.sha256(jar.read_bytes()).hexdigest()
        (output / "spiritgate-c1-test.jar.sha256").write_text(digest + "  " + jar.name + "\n", encoding="ascii")
        summary["jarSha256"] = digest
        home = output / "home"
        home.mkdir()
        base = [executables["java"], "-Xms64m", "-Xmx256m", "-Djava.awt.headless=true",
                "-Dfile.encoding=UTF-8", "-Duser.home=" + str(home),
                "-Dspiritgate.logs.dir=" + str(output / "logs"), "-jar", str(jar)]
        run(base + ["--baseline-content", "--port", "0", "--run-seconds", "2"], output, output / "timed.log")
        text = (output / "timed.log").read_text(encoding="utf-8")
        match = re.search(r"127\.0\.0\.1:(\d+)", text)
        if not match or "application8=false" not in text:
            raise RuntimeError("Inicialização baseline não comprovada")
        try:
            with socket.create_connection(("127.0.0.1", int(match.group(1))), timeout=5):
                raise RuntimeError("Porta permaneceu aberta após término")
        except ConnectionRefusedError:
            pass
        run(base + ["--bind", "0.0.0.0", "--run-seconds", "1"], output, output / "public-bind-rejected.log", 1)
        if "Use loopback ou endereco LAN privado explicitamente autorizado" not in (output / "public-bind-rejected.log").read_text(encoding="utf-8"):
            raise RuntimeError("Recusa de bind não apresentou a causa esperada")
        run(base + ["--baseline-content", "--no-synthetic-rewards"], output, output / "reward-option-rejected.log", 1)
        if "Baseline ainda nao suporta --no-synthetic-rewards" not in (output / "reward-option-rejected.log").read_text(encoding="utf-8"):
            raise RuntimeError("Recusa de recompensas não apresentou a causa esperada")
        summary["sigterm"] = "NOT_TESTED_WINDOWS" if os.name == "nt" else "RUNNING"
        if os.name != "nt":
            log = output / "sigterm.log"
            command = base + ["--baseline-content", "--port", "0"]
            summary["commands"].append(command)
            with log.open("x", encoding="utf-8") as stream:
                process = subprocess.Popen(command, cwd=output, stdout=stream, stderr=subprocess.STDOUT)
                try:
                    deadline = time.monotonic() + 10
                    while "Spirit Gate experimental em " not in log.read_text(encoding="utf-8"):
                        if process.poll() is not None or time.monotonic() > deadline:
                            raise RuntimeError("Processo não iniciou para SIGTERM")
                        time.sleep(.05)
                    process.send_signal(signal.SIGTERM)
                    code = process.wait(timeout=10)
                    if code != 143:
                        raise RuntimeError(f"SIGTERM: retorno esperado 143, recebido {code}")
                    match = re.search(r"127\.0\.0\.1:(\d+)", log.read_text(encoding="utf-8"))
                    if match is None:
                        raise RuntimeError("Porta SIGTERM ausente")
                    try:
                        with socket.create_connection(("127.0.0.1", int(match.group(1))), timeout=5):
                            raise RuntimeError("Listener permaneceu após SIGTERM")
                    except ConnectionRefusedError:
                        pass
                    summary["sigterm"] = {"exitCode": code, "listenerClosed": True}
                finally:
                    if process.poll() is None:
                        process.kill()
                        process.wait(timeout=5)
        summary["state"] = "PASS_LOCAL_SMOKE"
    except Exception as error:
        summary["state"] = "FAILED"
        summary["failure"] = str(error)
        raise
    finally:
        record()
    print(json.dumps({k: v for k, v in summary.items() if k not in ("sourceHashes", "commands")}, indent=2))


if __name__ == "__main__":
    main()
