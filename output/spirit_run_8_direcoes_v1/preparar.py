"""Prepara os frames, atlas e prévias da corrida gerada pelo AutoSprite."""
from pathlib import Path
import base64
import hashlib
import json
import zipfile
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent
BASE = Path(r'C:\Users\lucas\OneDrive\Desktop\REA\Spirit_Gate_VFX\Character_Studies\Bases_Aprovadas_v1\SPIRIT')
DIRECTIONS = dict(N='up', NE='northeast', E='right', SE='southeast', S='down', SW='southwest', W='left', NW='northwest')


def preparar():
    """Mantém os originais e deriva canvas fixo de 64px com a paleta da base."""
    palette = json.loads((BASE / 'idle.json').read_text(encoding='utf-8'))['palette']
    colors = [tuple(bytes.fromhex(c[1:])) for c in palette]
    pal = Image.new('P', (1, 1))
    pal.putpalette([v for c in colors for v in c] + list(colors[0]) * (256-len(colors)))
    for directory in ['Frames', 'Sheets', 'Previews', 'QA', 'References']:
        (ROOT / directory).mkdir(exist_ok=True)
    original = (BASE/'Sheets/idle.png').read_bytes()
    (ROOT/'References/idle_aprovado.png').write_bytes(original)
    sheet = Image.new('RGBA', (25*64, 8*64))
    samples = Image.new('RGB', (9*128, 8*144), '#20222a')
    draw = ImageDraw.Draw(samples)
    manifest = dict(action='run', art_source='AutoSprite image-to-animation isometric pack',
        cell=[64,64], rows=list(DIRECTIONS), columns=25, sheet='Sheets/run.png',
        production_replacement_applied=False, artistic_approval=False,
        note='Nova interpretação animada; pixels da cabeça não são idênticos à base. Derivação fixa 256 para 64, paleta original, alfa binário.', clips=[])
    sequences = {}
    qa = {}
    previews = []
    for row, (direction, source) in enumerate(DIRECTIONS.items()):
        atlas = json.loads((ROOT/'Sources'/source/'atlas.json').read_text())
        native = Image.open(ROOT/'Sources'/source/'sheet.png').convert('RGBA')
        entries = sorted(atlas['frames'].items(), key=lambda item:int(item[0]))
        total_ms = round(atlas['meta']['duration_s']*1000)
        durations = [round((i+1)*total_ms/25)-round(i*total_ms/25) for i in range(25)]
        frames = []
        (ROOT/'Frames'/direction).mkdir(exist_ok=True)
        bounds = []
        for index, (_, rect) in enumerate(entries):
            x,y,w,h = [rect[k] for k in ('x','y','w','h')]
            raw = native.crop((x,y,x+w,y+h))
            # Uma transformação por sequência; nunca recortar pela silhueta de cada pose.
            small = raw.convert('RGBa').resize((64,64), Image.Resampling.BOX).convert('RGBA')
            alpha = small.getchannel('A').point(lambda value:255 if value>=128 else 0)
            frame = small.convert('RGB').quantize(palette=pal, dither=Image.Dither.NONE).convert('RGBA')
            frame.putalpha(alpha)
            frame.save(ROOT/'Frames'/direction/f'{index:02}.png')
            sheet.paste(frame, (index*64,row*64))
            frames.append(frame)
            bounds.append(frame.getbbox())
        sequences[direction] = frames
        clip = dict(name=f'run_{direction}', direction=direction, loop=True,
            duration_ms=total_ms, durations_ms=durations,
            source_meta=atlas['meta'], frames=[dict(x=i*64,y=row*64,w=64,h=64) for i in range(25)])
        manifest['clips'].append(clip)
        qa[direction] = dict(frames=len(frames), unique_rgba=len({hashlib.sha256(f.tobytes()).hexdigest() for f in frames}),
            alpha_binary=all(set(f.getchannel('A').getdata()) <= {0,255} for f in frames),
            edge_touches=[i for i,b in enumerate(bounds) if b and (b[0]==0 or b[1]==0 or b[2]==64 or b[3]==64)],
            first_last_equal=frames[0].tobytes()==frames[-1].tobytes())
        idle = Image.open(BASE/'Frames'/f'{direction}.png').convert('RGBA').resize((128,128),Image.Resampling.NEAREST)
        draw.text((2,row*144+2), direction+' | base + corrida',fill='white')
        samples.paste(idle,(0,row*144+16),idle)
        for col,index in enumerate([0,3,6,9,12,15,18,24],start=1):
            enlarged = frames[index].resize((128,128),Image.Resampling.NEAREST)
            samples.paste(enlarged,(col*128,row*144+16),enlarged)
    sheet.save(ROOT/'Sheets/run.png')
    samples.save(ROOT/'Previews/comparacao.png')
    (ROOT/'run.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf-8')
    (ROOT/'QA/formato.json').write_text(json.dumps(qa,indent=2),encoding='utf-8')
    # GIF conjunto para inspeção; o atlas JSON preserva o timing específico de cada direção.
    for index in range(25):
        canvas = Image.new('RGB',(512,304),'#20222a')
        draw = ImageDraw.Draw(canvas)
        for n,(direction,frames) in enumerate(sequences.items()):
            x,y = (n%4)*128,(n//4)*152
            draw.text((x+4,y+2),direction,fill='white')
            frame = frames[index].resize((128,128),Image.Resampling.NEAREST)
            canvas.paste(frame,(x,y+20),frame)
        previews.append(canvas)
    previews[0].save(ROOT/'Previews/corrida_8_direcoes.gif',save_all=True,append_images=previews[1:],duration=manifest['clips'][0]['durations_ms'],loop=0)
    encoded = base64.b64encode((ROOT/'Sheets/run.png').read_bytes()).decode()
    html = '''<!doctype html><html lang="pt-BR"><meta charset="utf-8"><title>SPIRIT — corrida</title>
<style>body{background:#171b25;color:#eee;font:16px system-ui;margin:24px}main{display:grid;grid-template-columns:repeat(4,200px);gap:16px}canvas{image-rendering:pixelated;background:repeating-conic-gradient(#252c38 0% 25%,#202631 0% 50%) 0/24px 24px;width:192px;height:192px}button,input{margin:12px}p{max-width:820px}</style>
<h1>SPIRIT · Corrida nas oito direções</h1><p>25 frames por direção. Canvas 64×64. Nova animação gerada pelo AutoSprite, com paleta da base. Comparação e aprovação artística pendentes.</p>
<button id="pause">Pausar</button><label>Velocidade <input id="speed" type="range" min="0.25" max="2" step="0.25" value="1"></label><main></main>
<script>const clips=CLIPS;const image=new Image();image.src="data:image/png;base64,ENCODED";let running=true,t=0,last;const canvases=clips.map(c=>{const d=document.createElement('div');d.textContent=c.direction;const cv=document.createElement('canvas');cv.width=cv.height=64;d.append(document.createElement('br'),cv);document.querySelector('main').append(d);return cv.getContext('2d')});document.querySelector('#pause').onclick=()=>{running=!running;document.querySelector('#pause').textContent=running?'Pausar':'Reproduzir'};function tick(now){if(last&&running)t+=(now-last)*Number(document.querySelector('#speed').value);last=now;clips.forEach((c,row)=>{let local=t%c.duration_ms,i=0;while(i<24&&local>=c.durations_ms[i])local-=c.durations_ms[i++];const ctx=canvases[row];ctx.clearRect(0,0,64,64);if(image.complete&&image.naturalWidth)ctx.drawImage(image,i*64,row*64,64,64,0,0,64,64)});requestAnimationFrame(tick)}requestAnimationFrame(tick)</script></html>'''
    html=html.replace('CLIPS',json.dumps(manifest['clips'])).replace('ENCODED',encoded)
    (ROOT/'Previews/preview.html').write_text(html,encoding='utf-8')
    assert len(manifest['clips'])==8 and len(list((ROOT/'Frames').glob('*/*.png')))==200
    assert all(v['alpha_binary'] and not v['edge_touches'] for v in qa.values())
    with zipfile.ZipFile(ROOT/'SPIRIT_Corrida_8_Direcoes_v1.zip','w',zipfile.ZIP_DEFLATED) as archive:
        for name in ['Frames','Sheets','Previews','QA','Sources','References']:
            for path in (ROOT/name).rglob('*'):
                if path.is_file(): archive.write(path,path.relative_to(ROOT))
        archive.write(ROOT/'run.json','run.json')
    print(json.dumps(qa,indent=2))
    print(ROOT/'SPIRIT_Corrida_8_Direcoes_v1.zip')


if __name__=='__main__':
    preparar()
