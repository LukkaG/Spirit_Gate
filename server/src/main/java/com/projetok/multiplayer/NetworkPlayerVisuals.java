package com.projetok.multiplayer;

import com.projetok.prototype.rpg.RpgPlayerSprites;
import com.projetok.prototype.rpg.RaceSpriteCatalog;
import com.projetok.prototype.rpg.ReaCharacterAssets;
import com.projetok.prototype.rpg.CosmeticCatalog;
import com.projetok.prototype.rpg.CosmeticRenderer;
import java.nio.file.Path;

/** Escolhe o atlas pela raca recebida do servidor; nao altera estado de jogo. */
public final class NetworkPlayerVisuals {
    /** Recursos da escolha; provisional indica atlas emprestado, nao aprovacao artistica. */
    public record RaceRenderInfo(String race,String atlasRace,boolean available,boolean provisional,String detail) { }
    // As artes possuem densidades distintas: Human tem cerca de 135 px de altura,
    // enquanto Reaper tem 54 px. A referencia e a altura visivel, nao o canvas.
    public static final double LEGACY_SCALE=0.4;
    public static final double REAPER_SCALE=1.0;
    private final RpgPlayerSprites legacy;
    private final RpgPlayerSprites reaper;
    private final ReaCharacterAssets approved;
    private final RpgPlayerSprites spirit;
    private final int[] spiritWalkDurations;
    public NetworkPlayerVisuals(Path folder,RpgPlayerSprites legacy) {
        approved=null;spirit=null;spiritWalkDurations=new int[0];
        var human=RaceSpriteCatalog.get("human");
        this.legacy=legacy==null?null:legacy.withScale(human.sourceScale()).onLogicalCanvas(human.width(),human.height(),human.pivotX(),human.pivotY());
        var definition=RaceSpriteCatalog.get("reaper");
        var loaded=RpgPlayerSprites.loadOptional(folder,definition.clips().get(RaceSpriteCatalog.Action.WALK).frameMillis(),definition.sourceScale());
        reaper=loaded==null?null:loaded.withScale(REAPER_SCALE);
    }
    /** Instala o pacote somente no multiplayer; caminhos offline conservam seus recursos. */
    public static NetworkPlayerVisuals forSession(Path project,RpgPlayerSprites legacy) {
        Path root=project.resolve(ReaCharacterAssets.FOLDER);
        if(java.nio.file.Files.isDirectory(root))try {
            return new NetworkPlayerVisuals(ReaCharacterAssets.load(root,true));
        } catch(java.io.IOException error) {
            System.err.println("[Spirit Gate] Pacote REA recusado; usando atlas anteriores: "+error.getMessage());
        }
        return new NetworkPlayerVisuals(project.resolve("assets/dev/reaper"),legacy);
    }
    /** Os dois corpos aprovados permanecem residentes; feminino é exclusivo do provador. */
    private NetworkPlayerVisuals(ReaCharacterAssets assets) {
        approved=assets;legacy=assets.body("male");reaper=legacy;spirit=assets.body("spirit");
        spiritWalkDurations=assets.spiritWalkDurations();
    }
    public boolean approved(){return approved!=null;}
    /** Usa a mesma direção nativa no desenho, no posicionamento do nome e no diagnóstico. */
    public java.awt.geom.Rectangle2D visualBounds(String race,RemoteSpriteAnimation.Pose pose,float facingX,float facingY,float x,float y) {
        if(approved!=null)return approved.visualBounds("spirit".equals(race)?"spirit":"male",ReaCharacterAssets.direction(facingX,facingY),pose.frame(),pose.walking(),x,y);
        return sprites(race).visualBounds(pose.direction(),pose.frame(),pose.walking(),x,y);
    }
    /** Compõe oito direções sem alterar orientação, colisão ou estado de animação lógico. */
    public boolean draw(java.awt.Graphics2D g,String race,CosmeticCatalog catalog,CosmeticCatalog.Selection selection,
                        com.projetok.prototype.DirectionalAnimation.Direction direction,int frame,boolean walking,
                        float facingX,float facingY,float x,float y) {
        if(approved!=null)return approved.draw(g,"spirit".equals(race)?"spirit":"male",ReaCharacterAssets.direction(facingX,facingY),selection,x,y,frame,walking);
        return CosmeticRenderer.draw(g,sprites(race),supportsAccessories(race)?catalog:null,selection,direction,frame,walking,x,y);
    }
    public RpgPlayerSprites sprites(String race) {
        if(approved!=null&&"spirit".equals(race))return spirit;
        return "reaper".equals(race)?reaper:legacy;
    }
    public boolean usesReaper(String race) {return "reaper".equals(race)&&reaper!=null;}
    public int frameMillis(String race) {return "spirit".equals(race)&&spiritWalkDurations.length>0?spiritWalkDurations[0]:approved!=null?250:definition(race).clips().get(RaceSpriteCatalog.Action.WALK).frameMillis();}
    /** Mantém o relógio nativo do Spirit; as demais raças conservam sua cadência anterior. */
    public RemoteSpriteAnimation.Pose pose(RemoteSpriteAnimation animation,int id,long millis,String race) {
        if("spirit".equals(race)&&spiritWalkDurations.length>0)return animation.pose(id,millis,spiritWalkDurations);
        return animation.pose(id,millis,frameMillis(race),sprites(race).walkFrames());
    }
    /** Identidade vazia pertence apenas ao caminho legado sem aparência negociada. */
    public RaceSpriteCatalog.Definition definition(String race) {
        String id=race==null||race.isEmpty()?"human":race;
        var previous=RaceSpriteCatalog.get(id);
        if(approved==null)return previous;
        var clips=new java.util.EnumMap<RaceSpriteCatalog.Action,RaceSpriteCatalog.Clip>(RaceSpriteCatalog.Action.class);
        clips.put(RaceSpriteCatalog.Action.IDLE,new RaceSpriteCatalog.Clip(1,250));
        if(id.equals("spirit")&&spiritWalkDurations.length>0)clips.put(RaceSpriteCatalog.Action.WALK,new RaceSpriteCatalog.Clip(spiritWalkDurations.length,spiritWalkDurations[0]));
        return new RaceSpriteCatalog.Definition(id,id.equals("spirit")?"spirit":"rea_male",false,!id.equals("spirit"),
            1,64,64,32,63,previous.directions(),clips);
    }
    public boolean supportsAccessories(String race) {return approved!=null?!"spirit".equals(race):definition(race).accessories()&&sprites(race)!=null;}
    /** Informa limitações e mantém a escolha de atlas igual na prévia e no mundo. */
    public RaceRenderInfo renderInfo(String race) {
        var definition=com.projetok.rpg.CharacterRaces.get(race);
        if(approved!=null)return new RaceRenderInfo(race,race.equals("spirit")?"spirit":"rea_male",true,false,
            race.equals("spirit")?(spiritWalkDurations.length>0?"Spirit: idle e deslocamento em oito direções, 25 quadros por ciclo.":"Spirit: idle aprovado em oito direções. Caminhada ainda sem animação."):
                definition.name()+": base masculina aprovada. Cabelos e roupas estáticos para teste; caminhada ainda sem animação.");
        var spriteDefinition=definition(race);
        if(race.equals("reaper"))return new RaceRenderInfo(race,"reaper",reaper!=null,false,
            reaper==null?"Reaper indisponível: o atlas necessário não foi carregado. Fallback geométrico no mundo; entrada bloqueada.":
                "Reaper: sprites próprias instaladas. Acessórios compatíveis ainda indisponíveis.");
        boolean provisional=spriteDefinition.provisional();
        if(legacy==null)return new RaceRenderInfo(race,"human",false,provisional,
            definition.name()+" indisponível: o atlas Human necessário não foi carregado.");
        return new RaceRenderInfo(race,"human",true,provisional,provisional?
            definition.name()+": aparência provisória Human. Esta raça ainda não possui atlas próprio.":
            "Human: sprites e acessórios experimentais instalados.");
    }
}
