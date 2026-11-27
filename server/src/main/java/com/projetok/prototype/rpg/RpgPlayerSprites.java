package com.projetok.prototype.rpg;

import com.projetok.prototype.DebugPanel;
import com.projetok.prototype.DebugSnapshot;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Separate experimental contract; does not relax or use the official 59-frame atlas. */
public final class RpgPlayerSprites implements DebugPanel.ActorRenderer {
    public static final String ENABLED="spiritgate.rpg.experimentalSprites";
    public static final String FRAME_MILLIS="spiritgate.rpg.spriteFrameMillis";
    public static final String SCALE="spiritgate.rpg.spriteScale";
    public static final int DEFAULT_FRAME_MILLIS=250;
    public static final double DEFAULT_SCALE=0.5;
    private record Frame(BufferedImage image,int pivotX,int pivotY,Rectangle alpha) { }
    static Rectangle alphaBounds(BufferedImage image){int l=image.getWidth(),t=image.getHeight(),r=0,b=0;for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)if((image.getRGB(x,y)>>>24)!=0){l=Math.min(l,x);t=Math.min(t,y);r=Math.max(r,x+1);b=Math.max(b,y+1);}return r<=l||b<=t?new Rectangle():new Rectangle(l,t,r-l,b-t);}
    public java.awt.geom.Rectangle2D visualBounds(com.projetok.prototype.DirectionalAnimation.Direction direction,int walkFrame,boolean walking,float x,float y){var f=frames.get(direction+"."+(walking?walkFrame+1:0));return new java.awt.geom.Rectangle2D.Double(Math.round(x-f.pivotX()*scale)+f.alpha().x*scale,Math.round(y-f.pivotY()*scale)+f.alpha().y*scale,f.alpha().width*scale,f.alpha().height*scale);}
    private final Map<String,Frame> frames;
    private final RpgPlayerAnimation animation;
    private final double scale;
    private final int frameMillis;
    private final int walkFrames;
    private final RpgVisualState visual=new RpgVisualState();
    private boolean spirit;
    private RpgPlayerSprites(Map<String,Frame> frames,int frameMillis,double scale) {
        this.frames=Map.copyOf(frames);walkFrames=frames.size()/4-1;animation=new RpgPlayerAnimation(frameMillis,walkFrames);this.scale=scale;this.frameMillis=frameMillis;
    }
    public static Path defaultFolder() { return RpgMenu.home().resolve("assets/dev/player-base"); }
    public static Path reaperFolder() { return RpgMenu.home().resolve("assets/dev/reaper"); }
    /** Use the Reaper sprites by default for the offline Reaper character. */
    public static RpgPlayerSprites configured(String race) {
        if(!"reaper".equals(race)) return configured();
        if(!Boolean.parseBoolean(System.getProperty(ENABLED,"true"))) return null;
        try { return loadOptional(reaperFolder(),Integer.parseInt(System.getProperty(FRAME_MILLIS,"125")),
                Double.parseDouble(System.getProperty(SCALE,"1.0"))); }
        catch(IllegalArgumentException error) {
            System.err.println("[Spirit Gate] Configuracao Reaper invalida: "+error.getMessage());return null;
        }
    }
    public static RpgPlayerSprites loadOptional(Path folder,int frameMillis) {
        return loadOptional(folder,frameMillis,DEFAULT_SCALE);
    }
    public static RpgPlayerSprites loadOptional(Path folder,int frameMillis,double scale) {
        try { return load(folder,frameMillis,scale); }
        catch(IOException|IllegalArgumentException error) {
            System.err.println("[Spirit Gate] Sprites RPG experimentais recusadas; fallback geometrico: "+error.getMessage());
            return null;
        }
    }
    public static RpgPlayerSprites configured() {
        if(!Boolean.getBoolean(ENABLED)) return null;
        try { return loadOptional(defaultFolder(),Integer.parseInt(System.getProperty(FRAME_MILLIS,""+DEFAULT_FRAME_MILLIS)),
                Double.parseDouble(System.getProperty(SCALE,""+DEFAULT_SCALE))); }
        catch(IllegalArgumentException error) {
            System.err.println("[Spirit Gate] Configuracao experimental invalida; fallback geometrico: "+error.getMessage());return null;
        }
    }
    public static RpgPlayerSprites load(Path folder,int frameMillis) throws IOException {
        return load(folder,frameMillis,DEFAULT_SCALE);
    }
    public static RpgPlayerSprites load(Path folder,int frameMillis,double scale) throws IOException {
        if(!Double.isFinite(scale)||scale<0.1||scale>1.0) throw new IllegalArgumentException("spriteScale: 0.1..1.0");
        Properties metadata=new Properties();
        boolean reaper=Files.isRegularFile(folder.resolve("Reaper_IDLE_Frente.png"));
        try(var input=RpgPlayerSprites.class.getResourceAsStream(reaper?"/rpg/reaper-player.properties":"/rpg/experimental-player.properties")) {
            if(input==null) throw new IOException("Metadados experimentais ausentes");metadata.load(input);
        }
        Set<String> actual=new HashSet<>();
        try(var files=Files.list(folder)) { files.forEach(p->actual.add(p.getFileName().toString())); }
        Map<String,Frame> frames=new HashMap<>();
        int count=Integer.parseInt(metadata.getProperty("walkFrames","4"));
        if(count<1||count>32) throw new IOException("Quantidade de frames invalida");
        for(var direction:com.projetok.prototype.DirectionalAnimation.Direction.values()) for(int index=0;index<=count;index++) {
            String key=direction+"."+index;
            String[] fields=metadata.getProperty(key,"").split(",");
            if(fields.length!=6) throw new IOException("Metadados incompletos: "+key);
            String name=fields[0];
            if(!actual.contains(name)) throw new IOException("Arquivo ausente (nome exato): "+name);
            Path file=folder.resolve(name);
            if(Files.isSymbolicLink(file)||!Files.isRegularFile(file)||Files.size(file)>1_000_000) throw new IOException("Arquivo invalido: "+name);
            byte[] bytes=Files.readAllBytes(file);
            try {
                if(!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).equals(fields[1]))
                    throw new IOException("SHA-256 divergente: "+name);
            } catch(NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
            // Exact known PNG bytes are checked before ImageIO decodes or allocates pixels.
            BufferedImage image=ImageIO.read(new ByteArrayInputStream(bytes));
            int width=Integer.parseInt(fields[2]),height=Integer.parseInt(fields[3]);
            if(image==null || image.getWidth()!=width || image.getHeight()!=height || !image.getColorModel().hasAlpha())
                throw new IOException("Dimensoes/alfa invalidos: "+name);
            frames.put(key,new Frame(image,Integer.parseInt(fields[4]),Integer.parseInt(fields[5]),alphaBounds(image)));
        }
        return new RpgPlayerSprites(frames,frameMillis,scale);
    }
    public double scale() { return scale; }
    /** Mantém o idle original durante deslocamento quando a fonte não contém caminhada. */
    public static RpgPlayerSprites staticIdle(Map<com.projetok.prototype.DirectionalAnimation.Direction,BufferedImage> images,int pivotX,int pivotY) {
        Map<String,Frame> frames=new HashMap<>();
        for(var direction:com.projetok.prototype.DirectionalAnimation.Direction.values()) {
            var image=Objects.requireNonNull(images.get(direction),"Idle ausente: "+direction);
            var frame=new Frame(image,pivotX,pivotY,alphaBounds(image));
            frames.put(direction+".0",frame);frames.put(direction+".1",frame);
        }
        return new RpgPlayerSprites(frames,250,1);
    }
    /** Acrescenta caminhada residente com pivô fixo por direção, preservando os idles. */
    public RpgPlayerSprites withWalkFrames(Map<com.projetok.prototype.DirectionalAnimation.Direction,java.util.List<BufferedImage>> images,
                                         Map<com.projetok.prototype.DirectionalAnimation.Direction,Point> pivots,int millis) {
        int count=images.get(com.projetok.prototype.DirectionalAnimation.Direction.FRONT).size();
        if(count<1||count>32)throw new IllegalArgumentException("Quantidade de quadros inválida");
        Map<String,Frame> result=new HashMap<>();
        for(var direction:com.projetok.prototype.DirectionalAnimation.Direction.values()) {
            result.put(direction+".0",frames.get(direction+".0"));
            var list=images.get(direction);var pivot=Objects.requireNonNull(pivots.get(direction));
            if(list.size()!=count)throw new IllegalArgumentException("Sequências incompatíveis");
            for(int index=0;index<count;index++) {
                var image=Objects.requireNonNull(list.get(index));
                result.put(direction+"."+(index+1),new Frame(image,pivot.x,pivot.y,alphaBounds(image)));
            }
        }
        return new RpgPlayerSprites(result,millis,scale);
    }
    private static void validateScale(double scale) {
        if(!Double.isFinite(scale)||scale<0.1||scale>4.0) throw new IllegalArgumentException("spriteScale: 0.1..4.0");
    }
    /** Outra escala de apresentacao sobre os mesmos PNGs residentes, sem reamostrar ou reler arquivos. */
    public RpgPlayerSprites withScale(double value) {
        validateScale(value);
        return value==scale?this:new RpgPlayerSprites(frames,frameMillis,value);
    }
    /** Normaliza uma vez a grade logica residente, sem alterar os PNGs de origem.
     * O zoom posterior amplia esse raster por inteiros em vez de reamostrar a fonte. */
    public RpgPlayerSprites onLogicalCanvas(int width,int height,int pivotX,int pivotY) {
        if(width<1||height<1||width>1024||height>1024||pivotX<0||pivotX>=width||pivotY<0||pivotY>height)
            throw new IllegalArgumentException("Canvas logico invalido");
        if((long)width*height*4*frames.size()>64L*1024*1024)throw new IllegalArgumentException("Canvas residente excessivo");
        Map<String,Frame> normalized=new HashMap<>();
        for(var entry:frames.entrySet()) {
            var frame=entry.getValue();
            var image=normalizeImage(frame.image(),frame.pivotX(),frame.pivotY(),scale,width,height,pivotX,pivotY);
            normalized.put(entry.getKey(),new Frame(image,pivotX,pivotY,alphaBounds(image)));
        }
        return new RpgPlayerSprites(normalized,frameMillis,1);
    }
    /** Mesma amostragem residente para corpo e planos cosmeticos. */
    static BufferedImage normalizeImage(BufferedImage source,int sourcePivotX,int sourcePivotY,double scale,
                                        int width,int height,int pivotX,int pivotY) {
        int left=(int)Math.round(pivotX-sourcePivotX*scale),top=(int)Math.round(pivotY-sourcePivotY*scale);
        var alpha=alphaBounds(source);
        if(!alpha.isEmpty()&&(left+alpha.x*scale<0||top+alpha.y*scale<0
                ||left+(alpha.x+alpha.width)*scale>width||top+(alpha.y+alpha.height)*scale>height))
            throw new IllegalArgumentException("Canvas cortaria pixels ocupados");
        var image=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);var g=image.createGraphics();
        try {
            g.setComposite(AlphaComposite.Src);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.translate(left,top);g.scale(scale,scale);g.drawImage(source,0,0,null);
        } finally {g.dispose();}
        return image;
    }
    public int walkFrames() { return walkFrames; }
    /** Desenha frame residente para apresentação remota, sem alterar estado lógico ou gerar cópias. */
    public boolean drawFrame(Graphics2D original,com.projetok.prototype.DirectionalAnimation.Direction direction,int walkFrame,boolean walking,float x,float y){
        if(walkFrame<0||walkFrame>=walkFrames)throw new IllegalArgumentException("Frame Walk inválido");Frame frame=frames.get(direction+"."+(walking?walkFrame+1:0));if(frame==null)return false;
        var g=(Graphics2D)original.create();try{g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);g.translate(Math.round(x-frame.pivotX()*scale),Math.round(y-frame.pivotY()*scale));g.scale(scale,scale);g.drawImage(frame.image(),0,0,null);return true;}finally{g.dispose();}
    }
    public RpgPlayerAnimation.Pose update(com.projetok.rpg.RpgWorld.View view) { spirit=view.identity().race().equals("spirit");var pose=animation.update(view);visual.update(view,pose.walking());return pose; }
    /** Estado visual sem influencia nas regras do mundo. */
    public RpgVisualState.State visualState(){return visual.state();}
    public RpgPlayerAnimation.Pose pose() { return animation.pose(); }
    public String frameKey() {
        var pose=animation.pose();return pose.direction()+"."+(pose.walking()?pose.frame()+1:0);
    }
    /** Desenha Idle já carregado, sem alterar animação, orientação ou regras da sessão. */
    public boolean drawPreview(Graphics2D original, com.projetok.prototype.DirectionalAnimation.Direction direction, int x, int y) {
        Frame frame=frames.get(direction+".0");if(frame==null)return false;
        Graphics2D g=(Graphics2D)original.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.translate(Math.round(x-frame.pivotX()*scale),Math.round(y-frame.pivotY()*scale));
            g.scale(scale,scale);g.drawImage(frame.image(),0,0,null);return true;
        } finally {g.dispose();}
    }
    @Override public boolean draw(Graphics2D original,DebugSnapshot.ActorView actor) {
        if(!actor.player() || actor.id()!=1 || !actor.alive()) return false;
        Frame frame=frames.get(frameKey());
        if(frame==null) return false;
        Graphics2D g=(Graphics2D)original.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            // Keep complete originals and align their recorded foot pivots at any configured scale.
            g.translate(Math.round(actor.x()-frame.pivotX()*scale),Math.round(actor.y()-frame.pivotY()*scale));
            g.scale(scale,scale);g.drawImage(frame.image(),0,0,null);
        } finally { g.dispose(); }
        // Sem arte de ataque/dano: sinais geometricos sobre o PNG original, sem trava logica.
        Graphics2D effect=(Graphics2D)original.create();
        try {
            int x=Math.round(actor.x()),y=Math.round(actor.y());
            if(visual.state()==RpgVisualState.State.ATTACK) {
                effect.setColor(spirit?new Color(165,125,255):new Color(255,220,110));effect.setStroke(new BasicStroke(3));
                int angle=switch(animation.pose().direction()){case FRONT->210;case BACK->30;case LEFT->120;case RIGHT->300;};
                if(spirit)effect.drawOval(x-32,y-45,64,64);else effect.drawArc(x-32,y-45,64,64,angle,120);
            } else if(visual.state()==RpgVisualState.State.HIT) {
                effect.setColor(new Color(255,100,100,190));effect.setStroke(new BasicStroke(2));
                effect.drawOval(x-24,y-24,48,30);
            }
        } finally {effect.dispose();}
        return true;
    }
}
