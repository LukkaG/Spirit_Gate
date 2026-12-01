"""Recortes 005.4 em destinos novos; não promove capacidade nem inicia soaks."""
import argparse
import json
import os
from pathlib import Path
import subprocess
from scale0054 import analyze
from scale_acceptance import sha256

ROOT = Path(__file__).resolve().parents[2]


def execute(java, classpath, output, name, hz, profile, episodes=True, aligned=True, observe=True):
    sandbox = output / name
    sandbox.mkdir()
    for folder in ('home', 'tmp', 'logs'):
        (sandbox / folder).mkdir()
    env = os.environ.copy()
    env.pop('JAVA_TOOL_OPTIONS', None)
    # O simulador legado também inicia outra JVM; JAVA_TOOL_OPTIONS aplica o mesmo observador ao filho.
    env['JAVA_TOOL_OPTIONS'] = ('-Djava.awt.headless=true -XX:ActiveProcessorCount=4 -Xms256m -Xmx256m -XX:+UseG1GC '
        f'-Duser.home="{sandbox / "home"}" -Djava.io.tmpdir="{sandbox / "tmp"}" '
        f'-Dspiritgate.logs.dir="{sandbox / "logs"}" '
        f'-Dspiritgate.scale.observe={str(observe).lower()} '
        f'-Dspiritgate.scale.alignedHistogram={str(aligned).lower()}')
    target = sandbox / 'samples.jsonl'
    argv = [java, '-cp', classpath, 'com.projetok.multiplayer.' +
            ('ScaleEpisodeSimulator' if episodes else 'ScalePlayerSimulator')]
    argv += ([str(hz), profile, str(target)] if episodes else
             ['players=2', 'warmup=10', 'seconds=60', f'hz={hz}', f'profiles={profile}',
              'behavior=BOW', 'cycles=1', f'out={target}'])
    (sandbox / 'command.json').write_text(json.dumps(dict(argv=argv, environment=env['JAVA_TOOL_OPTIONS']), indent=2), encoding='utf-8')
    with (sandbox / 'process.log').open('x', encoding='utf-8') as log:
        result = subprocess.run(argv, cwd=sandbox, env=env, stdout=log, stderr=subprocess.STDOUT, timeout=135)
    if result.returncode:
        raise RuntimeError(f'Processo falhou; evidência preservada: {sandbox}')
    rows = [json.loads(line) for line in target.read_text(encoding='utf-8').splitlines()]
    summary = analyze(rows) if episodes else dict(diagnosticOnly=True, samplesSha256=sha256(target))
    (sandbox / 'summary.json').write_text(json.dumps(summary, indent=2), encoding='utf-8')
    return summary


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('phase', choices=('diagnostic', 'cost', 'analyze'))
    parser.add_argument('--java', default='java')
    parser.add_argument('--classpath')
    parser.add_argument('--output', type=Path)
    parser.add_argument('--input', type=Path)
    parser.add_argument('--hz', type=int, choices=(10, 15, 30), default=10)
    parser.add_argument('--profile', choices=('N/N', 'N/L', 'N/P', 'L/L', 'P/P', 'N/R'), default='N/P')
    args = parser.parse_args()
    if args.phase == 'analyze':
        print(json.dumps(analyze([json.loads(line) for line in args.input.read_text(encoding='utf-8').splitlines()]), indent=2))
        return
    if not args.classpath or not args.output:
        parser.error('Informe --classpath e --output novo')
    output = args.output.resolve()
    if not output.is_relative_to(ROOT / '.task-checkpoints'):
        parser.error('Saída deve permanecer no workspace em .task-checkpoints')
    output.mkdir(parents=True, exist_ok=False)
    version = subprocess.check_output([args.java, '-version'], stderr=subprocess.STDOUT, text=True)
    if 'version "17.' not in version:
        raise ValueError('Requer JVM17')
    (output / 'java-version.txt').write_text(version, encoding='utf-8')
    artifacts = {str(p.resolve()): sha256(p) for part in args.classpath.split(os.pathsep)
                 for p in Path(part).rglob('*') if p.is_file()}
    (output / 'artifact-sha256.json').write_text(json.dumps(artifacts, indent=2), encoding='utf-8')
    results = []
    for replica in (1, 2, 3):
        if args.phase == 'cost':
            variants = [('legacy', False, False), ('aligned-observed', True, True)]
            for name, aligned, observe in (variants if replica%2 else variants[::-1]):
                execute(args.java, args.classpath, output, f'{replica}-{name}', 10, 'N/N', False, aligned, observe)
        else:
            summary = execute(args.java, args.classpath, output, f'{replica}-{args.profile.replace("/", "")}', args.hz, args.profile)
            results.append(summary)
            # Diagnóstico não é campanha: não ampliar para outra célula após falha.
            if summary['failures']:
                break
    (output / 'summary.json').write_text(json.dumps(dict(phase=args.phase, diagnosticOnly=True,
        authorizedAcceptance=False, replicas=results), indent=2), encoding='utf-8')


if __name__ == '__main__':
    main()
