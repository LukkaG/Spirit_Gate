"""Copia a corrida fornecida para o deslocamento visual do Spirit, sem alterar pixels."""
import hashlib
import json
from pathlib import Path
import shutil
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]


def main():
    """Preserva ordem, duração e pivô de cada sequência nativa de 64×64."""
    source = ROOT / 'output/spirit_run_8_direcoes_v1'
    destination = ROOT / 'assets/dev/rea-characters-v1'
    metadata = json.loads((source / 'run.json').read_text(encoding='utf-8'))
    directions = ['N', 'NE', 'E', 'SE', 'S', 'SW', 'W', 'NW']
    assert metadata['cell'] == [64, 64] and metadata['rows'] == directions
    assert metadata['columns'] == 25 and len(metadata['clips']) == 8
    durations = metadata['clips'][0]['durations_ms']
    lines = ['schema=1', 'frames=25', 'durations=' + ','.join(map(str, durations))]
    provenance = {'source': str(source.relative_to(ROOT)), 'action': 'walk',
                  'source_action': 'run', 'files': [], 'pivots': {}}
    for direction in directions:
        clip = next(c for c in metadata['clips'] if c['direction'] == direction)
        assert clip['durations_ms'] == durations and sum(durations) == clip['duration_ms']
        assert len(durations) == len(clip['frames']) == 25 and clip['loop']
        pivot = clip['source_meta']['pivot']
        px, py = round(pivot['x'] * 64), round(pivot['y'] * 64)
        lines.append(f'pivot.{direction}={px},{py}')
        provenance['pivots'][direction] = [px, py]
        for index in range(25):
            path = source / f'Frames/{direction}/{index:02}.png'
            with Image.open(path) as image:
                assert image.mode == 'RGBA' and image.size == (64, 64) and image.getbbox()
                assert set(image.getchannel('A').getdata()) <= {0, 255}
            relative = f'walk/{direction}/{index:02}.png'
            target = destination / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            if target.exists() and target.read_bytes() != path.read_bytes():
                raise ValueError(f'Destino com outro conteúdo: {target}')
            shutil.copyfile(path, target)
            sha = hashlib.sha256(target.read_bytes()).hexdigest()
            lines.append(f'frame.{direction}.{index}={relative}|{sha}')
            provenance['files'].append({'file': relative, 'sha256': sha})
    (destination / 'walk.properties').write_text('\n'.join(lines) + '\n', encoding='ascii')
    (destination / 'walk-provenance.json').write_text(json.dumps(provenance, indent=2), encoding='utf-8')
    print('Spirit: 200 frames, oito direcoes, ciclo de', sum(durations), 'ms')


if __name__ == '__main__':
    main()
