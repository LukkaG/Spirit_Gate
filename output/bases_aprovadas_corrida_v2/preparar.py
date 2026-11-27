"""Registra corpos gerados e preserva as cabeças aprovadas da corrida REA."""
from pathlib import Path
import json
import hashlib
import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

ROOT=Path(__file__).resolve().parent
BASE=Path(r'C:\Users\lucas\OneDrive\Desktop\REA\Spirit_Gate_VFX\Character_Animations_Base_Aprovada_v1\Base_Aprovada')
DIRS=['N','NE','E','SE','S','SW','W','NW']


def preparar_modelo(model):
    """Aplica escala única ao corpo e compõe a cabeça original sem redimensioná-la."""
    out=ROOT/model
    for folder in ['Frames','Layers/body','Layers/head','Sheets','Previews','QA','References','Aseprite']:
        (out/folder).mkdir(parents=True,exist_ok=True)
    meta=json.loads((BASE/model/'idle.json').read_text(encoding='utf-8'))
    colors=[tuple(bytes.fromhex(c[1:])) for c in meta['palette']]
    pal=Image.new('P',(1,1));pal.putpalette([v for c in colors for v in c]+list(colors[0])*(256-len(colors)))
    atlas=Image.new('RGBA',(512,512))
    contact=Image.new('RGB',(9*128,8*144),'#222a36');draw=ImageDraw.Draw(contact)
    rows=[];records=[];allframes=[]
    for row,direction in enumerate(DIRS):
        source=Image.open(ROOT/'Sources'/f'{model}_{"A" if row<4 else "B"}.png').convert('RGBA')
        original=Image.open(BASE/model/'Frames'/f'{direction}.png').convert('RGBA')
        head=Image.open(BASE/model/'Layers/head'/f'{direction}.png').convert('RGBA')
        (out/'References'/f'{direction}.png').write_bytes((BASE/model/'Frames'/f'{direction}.png').read_bytes())
        hb=head.getbbox();headmask=np.array(head)[:,:,3]>0
        last=np.where(headmask[hb[3]-1])[0];targetneck=float(last.mean())
        frames=[]
        for frameindex in range(8):
            bounds=(round(frameindex*source.width/8),round((row%4)*source.height/4),round((frameindex+1)*source.width/8),round((row%4+1)*source.height/4))
            raw=source.crop(bounds);ar=np.array(raw);a=ar[:,:,3]
            # O alfa fraco é resíduo externo da geração, não parte opaca do personagem.
            mask=a>=160
            ys,xs=np.where(mask)
            top,bottom=int(ys.min()),int(ys.max())+1
            widths=mask.sum(axis=1)
            lo=top+round((bottom-top)*.32);hi=top+round((bottom-top)*.48)
            neck=min(range(lo,hi),key=lambda y:widths[y])
            neckxs=np.where(mask[neck])[0]
            neckx=float(neckxs.mean())
            # Cada máscara de remoção fica registrada para revisão; braços devem estar abaixo dela.
            ar[:neck,:,3]=0;ar[:,:,3]=np.where(ar[:,:,3]>=160,255,0)
            clean=Image.fromarray(ar)
            resized=clean.convert('RGBa').resize((round(raw.width*.25),round(raw.height*.25)),Image.Resampling.BOX).convert('RGBA')
            alpha=resized.getchannel('A').point(lambda v:255 if v>=128 else 0)
            quant=resized.convert('RGB').quantize(palette=pal,dither=Image.Dither.NONE).convert('RGBA');quant.putalpha(alpha)
            # Deslocamentos inteiros preservam os pixels da cabeça. A fase de voo sobe 2px.
            dy=[0,1,-1,-2,0,1,-1,-2][frameindex]
            dxhead=1 if direction in ['NE','E','SE'] else -1 if direction in ['SW','W','NW'] else 0
            tx=round(targetneck+dxhead-neckx*.25)
            # Sobreposição de 2px no pescoço evita a linha vazia causada pelo recorte subpixel.
            ty=hb[3]+dy-2-round(neck*.25)
            body=Image.new('RGBA',(64,64));body.paste(quant,(tx,ty))
            placedhead=Image.new('RGBA',(64,64));placedhead.paste(head,(dxhead,dy))
            frame=Image.alpha_composite(body,placedhead)
            for kind,im in [('Frames',frame),('Layers/body',body),('Layers/head',placedhead)]:
                (out/kind/direction).mkdir(exist_ok=True)
                im.save(out/kind/direction/f'{frameindex:02}.png')
            atlas.paste(frame,(frameindex*64,row*64))
            headar=np.array(placedhead);far=np.array(frame);opaque=headar[:,:,3]>0
            assert np.array_equal(headar[opaque],far[opaque]),(model,direction,frameindex,'head')
            b=frame.getbbox()
            labels,count=ndimage.label(np.array(frame)[:,:,3]>0)
            records.append(dict(direction=direction,frame=frameindex,source_bounds=bounds,scale=.25,neck_source_y=neck,neck_source_x=neckx,body_translation=[tx,ty],head_translation=[dxhead,dy],head_rgba_exact=True,body_components=int(count),bbox=b,edge_touch=b[0]==0 or b[1]==0 or b[2]==64 or b[3]==64))
            frames.append(frame)
        rows.append(dict(name=f'run_{direction}',row=row,frames=[f'{direction}/{i:02}.png' for i in range(8)],durations_ms=[70]*8,direction=direction,loop=True))
        allframes.append(frames)
        draw.text((2,row*144+1),direction+' | base + 8 poses',fill='white')
        for col,im in enumerate([original]+frames):
            big=im.resize((128,128),Image.Resampling.NEAREST);contact.paste(big,(col*128,row*144+16),big)
    atlas.save(out/'Sheets/run.png');contact.save(out/'Previews/comparacao.png')
    manifest=dict(cell_width=64,cell_height=64,columns=8,states=rows,art_source='host_image',route='image_gen + deterministic registration + exact approved head layers',head_preservation='Exact original RGBA with integer offsets',source=str(BASE/model),artistically_approved=False,production_replacement_applied=False)
    (out/'run.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf-8')
    (out/'QA/registration.json').write_text(json.dumps(records,indent=2),encoding='utf-8')
    gif=[]
    for index in range(8):
        pic=Image.new('RGB',(512,304),'#222a36');dr=ImageDraw.Draw(pic)
        for n,frames in enumerate(allframes):
            x,y=n%4*128,n//4*152;dr.text((x+4,y+2),DIRS[n],fill='white');im=frames[index].resize((128,128),Image.Resampling.NEAREST);pic.paste(im,(x,y+20),im)
        gif.append(pic)
    gif[0].save(out/'Previews/corrida.gif',save_all=True,append_images=gif[1:],duration=70,loop=0)
    print(model,'heads exact',len(records),'edge touches',sum(r['edge_touch'] for r in records),'components',sorted(set(r['body_components'] for r in records)))


if __name__=='__main__':
    for model in ['Masculina','Feminina']:preparar_modelo(model)
