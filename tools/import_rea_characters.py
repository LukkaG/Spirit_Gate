"""Importa os idles aprovados e as opções de teste, sem modificar as fontes REA."""
from __future__ import annotations

import argparse
import hashlib
import json
import shutil
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
DIRECTIONS = ['N', 'NE', 'E', 'SE', 'S', 'SW', 'W', 'NW']
NAMES = ['costas', 'costas_direita', 'direita', 'frente_direita',
         'frente', 'frente_esquerda', 'esquerda', 'costas_esquerda']


def read(path):
    return json.loads(path.read_text(encoding='utf-8'))


def main(source):
    """Confere hashes RGBA e copia somente frames finais e metadados de registro."""
    destination = ROOT / 'assets/dev/rea-characters-v1'
    destination.mkdir(parents=True, exist_ok=True)
    properties = ['schema=1', 'directions=' + ','.join(DIRECTIONS)]
    provenance = {'sources': {}, 'files': [], 'registration': {
        'hair_male': [2, 1], 'hair_female': [2, 3], 'clothing': [2, -1],
        'note': 'Translacao inteira, sem escala. Roupa estatica de teste.'}}

    def copy_frame(path, relative, expected=None):
        image = Image.open(path)
        if image.mode != 'RGBA' or image.size != (64, 64) or not image.getbbox():
            raise ValueError(f'Frame invalido: {path}')
        rgba = hashlib.sha256(image.tobytes()).hexdigest()
        if expected and rgba != expected:
            raise ValueError(f'RGBA divergente: {path}')
        target = destination / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        if target.exists() and target.read_bytes() != path.read_bytes():
            raise ValueError(f'Destino ja existe com outro conteudo: {target}')
        shutil.copyfile(path, target)
        sha = hashlib.sha256(target.read_bytes()).hexdigest()
        provenance['files'].append({'file': relative, 'sha256': sha, 'rgba': rgba})
        return f'{relative}|{sha}'

    bases = source / 'Spirit_Gate_VFX/Character_Animations_Base_Aprovada_v1/Base_Aprovada'
    for model, folder in [('male', bases / 'Masculina'), ('female', bases / 'Feminina'),
                          ('spirit', source / 'Spirit_Gate_VFX/Character_Studies/Bases_Aprovadas_v1/SPIRIT')]:
        metadata = read(folder / 'idle.json')
        provenance['sources'][model] = str(folder)
        for direction in DIRECTIONS:
            view = next((v for v in metadata.get('views', []) if v['direction'] == direction), {})
            properties.append(f'body.{model}.{direction}=' + copy_frame(
                folder / f'Frames/{direction}.png', f'bodies/{model}/{direction}.png', view.get('RGBA_sha256')))

    hair_root = source / 'output/cabelos_8_direcoes_v3/previa_exportada'
    clothes_root = source / 'Roupas_8_Direcoes_64x64'
    provenance['sources']['hair'] = str(hair_root)
    provenance['sources']['clothing'] = str(clothes_root)
    options = []
    for item in read(hair_root / 'catalogo.json'):
        options.append((f'rea_h{item["numero"]:03}', 'hair',
                        item['personagem'].replace('_', ' '), hair_root, item))
    for item in read(clothes_root / 'catalogo.json'):
        options.append((f'rea_p{item["numero"]:03}', 'clothing', item['nome'], clothes_root, item))
    for index, item in enumerate(read(clothes_root / 'conjuntos.json'), 1):
        options.append((f'rea_c{index:03}', 'clothing', item['nome'], clothes_root, item))
    for identifier, kind, name, folder, item in options:
        # Properties.load usa ISO-8859-1; escapar Unicode preserva os nomes no Java.
        label = ''.join(c if ord(c)<128 else f'\\u{ord(c):04x}' for c in f'{name} (teste REA)')
        properties.append(f'cosmetic.{identifier}={kind}|{label}')
        for direction, native in zip(DIRECTIONS, NAMES):
            view = next(v for v in item['vistas'] if v['direcao'] == native)
            properties.append(f'option.{identifier}.{direction}=' + copy_frame(
                folder / view['arquivo'], f'options/{identifier}/{direction}.png', view.get('sha256_rgba')))
    (destination / 'manifest.properties').write_text('\n'.join(properties) + '\n', encoding='ascii')
    (destination / 'provenance.json').write_text(json.dumps(provenance, ensure_ascii=False, indent=2), encoding='utf-8')
    data = {'directions': DIRECTIONS, 'options': [
        {'id': identifier, 'type': kind, 'name': name} for identifier, kind, name, _, _ in options]}
    template = (ROOT / 'tools/rea_character_fitting.html').read_text(encoding='utf-8')
    (destination / 'PROVADOR.html').write_text(template.replace('/*CATALOG*/',
        'const catalog=' + json.dumps(data, ensure_ascii=False).replace('<', '\\u003c') + ';'), encoding='utf-8')
    checks = []
    for model, hair_y in [('male', 1), ('female', 3)]:
        for identifier, kind, _, _, _ in options:
            for direction in DIRECTIONS:
                bounds = Image.open(destination / f'options/{identifier}/{direction}.png').getbbox()
                dy = hair_y if kind == 'hair' else -1
                translated = [bounds[0] + 2, bounds[1] + dy, bounds[2] + 2, bounds[3] + dy]
                if translated[0] < 0 or translated[1] < 0 or translated[2] > 64 or translated[3] > 64:
                    raise ValueError(f'Registro cortaria pixels: {model}/{identifier}/{direction}')
                checks.append({'model': model, 'id': identifier, 'direction': direction, 'bounds': translated})
    (destination / 'registration-check.json').write_text(json.dumps({
        'checked': len(checks), 'clipped': 0, 'frames': checks,
        'limitation': 'Limites e registro inteiro nao comprovam qualidade anatomica ou homologacao no jogo.'}, indent=2), encoding='utf-8')
    # Folhas de contato permitem revisar todos os cabelos nos dois modelos e nas oito vistas.
    for model in ['male', 'female']:
        page = Image.new('RGB', (8 * 128, 88 * 148), '#263442')
        draw = ImageDraw.Draw(page)
        for index, (identifier, kind, name, _, _) in enumerate(options[:88]):
            for column, direction in enumerate(DIRECTIONS):
                frame = Image.new('RGBA', (80, 80))
                frame.alpha_composite(Image.open(destination / f'bodies/{model}/{direction}.png'), (8, 8))
                frame.alpha_composite(Image.open(destination / f'options/{identifier}/{direction}.png'), (10, 9 if model == 'male' else 11))
                frame = frame.resize((128, 128), Image.Resampling.NEAREST)
                page.paste(frame, (column * 128, index * 148), frame)
                draw.text((column * 128, index * 148 + 129), f'{identifier} {direction}', fill='white')
        page.save(destination / f'review-hair-{model}.png')
    print(f'{len(provenance["files"])} PNGs, {len(options)} opcoes, destino: {destination}')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source', type=Path, required=True)
    main(parser.parse_args().source)
