"""Verifica os formatos e reúne a entrega das duas bases sem alterar o jogo."""
from pathlib import Path
import base64
import json
import zipfile
import numpy as np
from PIL import Image, ImageDraw

ROOT=Path(__file__).resolve().parent
MODELS=['Masculina','Feminina']
DIRS=['N','NE','E','SE','S','SW','W','NW']


def rgba(file):
    """Normaliza apenas RGB invisível para comparar formatos RGBA e indexado."""
    result=np.array(Image.open(file).convert('RGBA'))
    result[result[:,:,3]==0]=0
    return result


def finalizar():
    """Valida roundtrips, cabeças, paleta e canvas; exporta prévia e ZIP."""
    report=dict(frames=128,models=MODELS,directions=DIRS,frames_per_direction=8,
        frame_ms=70,cycle_ms=560,art_source='image_gen nativo',
        composition='Cabeças originais em camadas separadas; corpos gerados e registrados com escala única de 0.25.',
        pixelhand='128 imports e exports indexados; proveniência preservada em quarentena.',
        artistic_approval=False,in_game_test=False,browser_playback_test=False,
        visual_review='Pranchas das 16 sequências e bundles PixelHand inspecionados; junção do pescoço corrigida. Avaliação artística do usuário pendente.',checks={})
    for r in json.loads((ROOT/'PixelHand/roundtrip.json').read_text()):
        assert np.array_equal(rgba(r['input']),rgba(r['output'])),r['id']
    data=[]
    for model in MODELS:
        folder=ROOT/model
        registered=json.loads((folder/'QA/registration.json').read_text())
        assert len(registered)==64 and all(r['head_rgba_exact'] and r['body_components']==1 and not r['edge_touch'] for r in registered)
        assert np.array_equal(rgba(folder/'Sheets/run.png'),rgba(folder/'QA/aseprite_roundtrip.png'))
        manifest=json.loads((folder/'run.json').read_text())
        source=Path(manifest['source'])
        palette={tuple(bytes.fromhex(c[1:])) for c in json.loads((source/'idle.json').read_text())['palette']}
        # O compositor genérico recentraliza pelo bbox. Exportamos por coordenadas fixas
        # para conservar pivô, salto e registro da cabeça, com índice 0 transparente.
        palette_list=[tuple(bytes.fromhex(c[1:])) for c in json.loads((source/'idle.json').read_text())['palette']]
        sheet=rgba(folder/'Sheets/run.png');indices=np.zeros(sheet.shape[:2],dtype=np.uint8)
        for index,color in enumerate(palette_list,start=1):
            indices[(sheet[:,:,3]>0)&np.all(sheet[:,:,:3]==color,axis=2)]=index
        indexed=Image.fromarray(indices).convert('P')
        indexed.putpalette([0,0,0]+[v for color in palette_list for v in color]+[0]*(768-3-3*len(palette_list)))
        indexed.save(folder/'Sheets/run_indexado.png',transparency=0)
        assert np.array_equal(rgba(folder/'Sheets/run.png'),rgba(folder/'Sheets/run_indexado.png'))
        composition_report=dict(ok=True,registration='Coordenadas fixas, sem recentralizar por bbox',cell=[64,64],rows=DIRS,frames_per_row=8,durations_ms=[70]*8)
        for row,direction in enumerate(DIRS):
            sequence=[indexed.crop((i*64,row*64,i*64+64,row*64+64)) for i in range(8)]
            sequence[0].save(folder/'QA/composicao'/f'run_{direction}.gif',save_all=True,append_images=sequence[1:],duration=70,loop=0,transparency=0,disposal=2)
        (folder/'QA/composicao/sprite-set-report.json').write_text(json.dumps(composition_report,ensure_ascii=False,indent=2),encoding='utf-8')
        unique=[]
        for direction in DIRS:
            hashes=[]
            for i in range(8):
                frame=rgba(folder/'Frames'/direction/f'{i:02}.png')
                assert frame.shape==(64,64,4)
                assert set(np.unique(frame[:,:,3])) <= {0,255}
                assert {tuple(x) for x in frame[frame[:,:,3]>0,:3]} <= palette
                hashes.append(frame.tobytes())
            unique.append(len(set(hashes)))
        assert min(unique)==8
        native=json.loads((folder/'Aseprite/atlas.json').read_text())
        assert len(native['frames'])==64 and len(native['meta']['frameTags'])==8
        assert all(f['duration']==70 for f in native['frames'])
        report['checks'][model]=dict(heads_rgba_exact=64,palette_exact=True,alpha_binary=True,canvas=[64,64],no_edge_clipping=True,unique_poses_per_direction=unique,pixelhand_roundtrip=64,aseprite_roundtrip=64,aseprite_layers=['Corpo_corrida','Cabeca_aprovada'])
        data.append(dict(name=model,src='data:image/png;base64,'+base64.b64encode((folder/'Sheets/run.png').read_bytes()).decode(),base='data:image/png;base64,'+base64.b64encode((source/'idle_64x512.png').read_bytes()).decode()))
    html='''<!doctype html><html lang="pt-BR"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Corrida · Bases aprovadas</title>
<style>body{background:#151c27;color:#e5efff;font:16px system-ui;margin:24px}h1{font-size:26px}h2{font-size:20px;color:#8dd6ed}.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:12px;max-width:1050px}.card{background:#202b3b;border:1px solid #35465c;border-radius:8px;padding:12px}.label{margin-bottom:8px;color:#8dd6ed}canvas{width:128px;height:128px;image-rendering:pixelated;background:repeating-conic-gradient(#263447 0% 25%,#202b3b 0% 50%) 0/16px 16px}button,select,input{margin:8px;padding:5px}header{max-width:1000px}p{color:#bac9de}a{color:#8dd6ed}</style>
<header><h1>Corrida · Bases aprovadas</h1><p>Masculina e Feminina · 8 direções · 8 poses por direção · 64×64 · ciclo de 560ms. Cabeças originais preservadas em camadas separadas.</p><button id="play">Pausar</button><label>Velocidade <select id="speed"><option value="0.5">0,5×</option><option value="1" selected>1×</option><option value="1.5">1,5×</option></select></label><label><input id="base" type="checkbox">Comparar com idle</label><label>Quadro <input id="frame" type="range" min="0" max="7" value="0"></label><span id="counter">1/8</span></header><main></main>
<p>Arte nova gerada por imagegen; montagem com cabeças aprovadas, roundtrip PixelHand e arquivos editáveis Aseprite. Avaliação artística pendente.</p>
<script>const models=DATA;const dirs=['N','NE','E','SE','S','SW','W','NW'];let playing=true,time=0,last=0;const contexts=[];for(const m of models){const section=document.createElement('section');const h=document.createElement('h2');h.textContent=m.name;section.append(h);const grid=document.createElement('div');grid.className='grid';section.append(grid);const image=new Image(),idle=new Image();image.src=m.src;idle.src=m.base;for(let row=0;row<8;row++){const card=document.createElement('div');card.className='card';const title=document.createElement('div');title.className='label';title.textContent=dirs[row];const cv=document.createElement('canvas');cv.width=128;cv.height=64;cv.style.width='256px';const ctx=cv.getContext('2d');ctx.imageSmoothingEnabled=false;card.append(title,cv);grid.append(card);contexts.push({ctx,cv,image,idle,row})}document.querySelector('main').append(section)}const slider=document.querySelector('#frame'),play=document.querySelector('#play');play.onclick=()=>{playing=!playing;play.textContent=playing?'Pausar':'Reproduzir'};slider.oninput=()=>{playing=false;play.textContent='Reproduzir';time=Number(slider.value)*70};function tick(now){if(last&&playing)time+=(now-last)*Number(document.querySelector('#speed').value);last=now;const frame=Math.floor(time/70)%8;slider.value=frame;document.querySelector('#counter').textContent=(frame+1)+'/8';const compare=document.querySelector('#base').checked;for(const c of contexts){c.ctx.clearRect(0,0,128,64);if(c.image.complete&&c.image.naturalWidth)c.ctx.drawImage(c.image,frame*64,c.row*64,64,64,compare?64:32,0,64,64);if(compare&&c.idle.complete&&c.idle.naturalWidth)c.ctx.drawImage(c.idle,0,c.row*64,64,64,0,0,64,64)}requestAnimationFrame(tick)}requestAnimationFrame(tick)</script></html>'''
    (ROOT/'preview.html').write_text(html.replace('DATA',json.dumps(data)),encoding='utf-8')
    previews=[]
    for i in range(8):
        canvas=Image.new('RGB',(512,624),'#202b3b');draw=ImageDraw.Draw(canvas)
        for n,model in enumerate(MODELS):
            ybase=n*312;draw.text((4,ybase+2),model,fill='white')
            for row,d in enumerate(DIRS):
                x=row%4*128;y=ybase+20+row//4*144
                draw.text((x+4,y),d,fill='#8dd6ed')
                im=Image.open(ROOT/model/'Frames'/d/f'{i:02}.png').convert('RGBA').resize((128,128),Image.Resampling.NEAREST)
                canvas.paste(im,(x,y+14),im)
        previews.append(canvas)
    previews[0].save(ROOT/'corrida_duas_bases.gif',save_all=True,append_images=previews[1:],duration=70,loop=0)
    (ROOT/'verificacao.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    files=[f for f in ROOT.rglob('*') if f.is_file() and f.suffix not in ['.zip'] and '.pixelhand' not in f.parts]
    with zipfile.ZipFile(ROOT/'Corrida_Bases_Aprovadas_8_Direcoes.zip','w',zipfile.ZIP_DEFLATED) as archive:
        for file in files:archive.write(file,file.relative_to(ROOT))
    with zipfile.ZipFile(ROOT/'Corrida_Bases_Aprovadas_8_Direcoes.zip') as archive:assert archive.testzip() is None
    print(json.dumps(report,ensure_ascii=False,indent=2))


if __name__=='__main__':finalizar()
