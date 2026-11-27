"""Executa células B1.5 sequencialmente e interrompe no primeiro gate não atendido."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[2]
RUNNER = ROOT / "tools/server_quality/run_presentation_calibration.py"


def source_hashes() -> dict:
    """Fixa fontes, recursos e instrumentos para não misturar candidatos entre células."""
    files = [p for folder in (ROOT / "server/src/main/java", ROOT / "server/src/main/resources")
             for p in folder.rglob("*") if p.is_file()]
    files += [ROOT / "server/src/test/java/com/projetok/multiplayer" / name
              for name in ("PresentationCalibration.java", "PresentationLoadProbe.java")]
    files += [RUNNER, Path(__file__).resolve()]
    return {str(p.relative_to(ROOT)): hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted(files)}


def main() -> None:
    """Não reaproveita calibrações antigas como repetições instrumentadas nem ignora falhas."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--stage", choices=("matrix", "soak", "teardown"), required=True)
    args = parser.parse_args()
    output = args.output.resolve()
    if not output.is_relative_to(ROOT / ".task-checkpoints"):
        parser.error("Destino deve estar em .task-checkpoints")
    output.mkdir(parents=True, exist_ok=False)
    summary = dict(stage=args.stage, state="RUNNING", startedUnix=time.time(), cells=[],
                   runnerSha256=hashlib.sha256(RUNNER.read_bytes()).hexdigest(),
                   sourceHashes=source_hashes(),
                   approval="Nenhum aceite integral é inferido do término do agendador de células")
    manifest = output / "campaign.json"

    def save():
        manifest.write_text(json.dumps(summary, indent=2, ensure_ascii=False), encoding="utf-8")

    if args.stage == "matrix":
        cells = [(hz, profile, []) for hz in (10, 15, 30) for profile in ("NN", "NL", "NP", "LL", "PP", "NR")]
    elif args.stage == "soak":
        cells = [(30, profile, ["--soak"]) for profile in ("NP", "PP")]
    else:
        cells = [(30, "NN", ["--teardown"])]
    save()
    for hz, profile, flags in cells:
        # O harness possui guardas adicionais de comparabilidade e preserva saída exclusiva.
        destination = output / f"{profile}-{hz}Hz"
        repetitions = "3" if args.stage == "matrix" else "1"
        command = [sys.executable, "-B", str(RUNNER), "--output", str(destination),
                   "--snapshot-hz", str(hz), "--profile", profile, "--repetitions", repetitions,
                   "--include-application8", *flags]
        cell = dict(hz=hz, profile=profile, output=str(destination.relative_to(ROOT)), state="PREPARING", command=command)
        summary["cells"].append(cell)
        save()
        for mode in ("--prepare-only", "--resume-prepared"):
            if source_hashes() != summary["sourceHashes"]:
                summary["state"] = "STOPPED_SOURCE_CHANGED"
                summary["finishedUnix"] = time.time()
                save()
                raise RuntimeError("Runner alterado durante a campanha; não misturar instrumentos")
            log = destination.parent / (destination.name + mode + ".log")
            print(f"{args.stage} {profile} {hz}Hz {mode}", flush=True)
            try:
                with log.open("x", encoding="utf-8") as stream:
                    code = subprocess.run(command + [mode], cwd=ROOT, stdout=stream, stderr=subprocess.STDOUT).returncode
            except BaseException as error:
                summary["state"] = "STOPPED_PROCESS_ERROR"
                summary["failure"] = type(error).__name__
                summary["finishedUnix"] = time.time()
                save()
                raise
            cell["state"] = "PREPARED" if mode == "--prepare-only" and code == 0 else "RUNNING"
            cell[mode] = dict(exitCode=code, log=str(log.relative_to(ROOT)))
            if code:
                cell["state"] = "STOPPED_ON_FAILURE"
                summary["state"] = "STOPPED_ON_FAILURE"
                summary["finishedUnix"] = time.time()
                save()
                raise SystemExit(code)
            save()
        cell["state"] = "EXECUTED_REQUIRES_REVIEW"
        save()
    summary["state"] = "EXECUTED_REQUIRES_REVIEW"
    summary["finishedUnix"] = time.time()
    save()


if __name__ == "__main__":
    main()
