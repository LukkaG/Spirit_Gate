package com.projetok.prototype.rpg;

import com.projetok.prototype.DirectionalAnimation.Direction;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import javax.imageio.ImageIO;

/** Idles REA aprovados e camadas estáticas de teste, sem regras de gameplay. */
public final class ReaCharacterAssets {
    public static final List<String> DIRECTIONS=List.of("N","NE","E","SE","S","SW","W","NW");
    public static final String FOLDER="assets/dev/rea-characters-v1";
    private final Map<String,BufferedImage> images;
    private final List<CosmeticCatalog.Definition> options;
    private final int[] walkDurations;
    private final Map<String,java.awt.Point> walkPivots;
    private final Map<String,java.awt.Rectangle> bodyBounds;

    private ReaCharacterAssets(Map<String,BufferedImage> images,List<CosmeticCatalog.Definition> options,
                               int[] walkDurations,Map<String,java.awt.Point> walkPivots) {
        this.images=Map.copyOf(images);this.options=List.copyOf(options);
        this.walkDurations=walkDurations.clone();this.walkPivots=Map.copyOf(walkPivots);
        var bounds=new HashMap<String,java.awt.Rectangle>();
        images.forEach((key,image)->{if(key.startsWith("body.")||key.startsWith("frame."))bounds.put(key,RpgPlayerSprites.alphaBounds(image));});
        bodyBounds=Map.copyOf(bounds);
    }

    /** Carrega metadados no servidor; os PNGs são decodificados somente pelo cliente. */
    public static ReaCharacterAssets load(Path root,boolean decode) throws IOException {
        Path base=root.toRealPath();Properties p=new Properties(){
            @Override public synchronized Object put(Object key,Object value) {
                if(containsKey(key))throw new IllegalArgumentException("Campo REA duplicado: "+key);
                return super.put(key,value);
            }
        };
        if(Files.size(base.resolve("manifest.properties"))>1_000_000)throw new IOException("Manifesto REA excessivo");
        try(var in=Files.newInputStream(base.resolve("manifest.properties"))){p.load(in);}
        catch(IllegalArgumentException error){throw new IOException("Manifesto REA inválido",error);}
        if(!"1".equals(p.remove("schema"))||!String.join(",",DIRECTIONS).equals(p.remove("directions")))
            throw new IOException("Manifesto REA incompatível");
        var options=new ArrayList<CosmeticCatalog.Definition>();
        for(String key:new TreeSet<>(p.stringPropertyNames()))if(key.startsWith("cosmetic.")) {
            String id=key.substring(9);String[] v=((String)p.remove(key)).split("\\|",-1);
            if(!id.matches("rea_[hpc][0-9]{3}")||v.length!=2||!Set.of("hair","clothing").contains(v[0])||v[1].length()>100)
                throw new IOException("Opção REA inválida: "+id);
            options.add(new CosmeticCatalog.Definition(id,v[0],v[1]));
        }
        if(options.isEmpty()||options.size()>256)throw new IOException("Quantidade REA inválida");
        var images=new HashMap<String,BufferedImage>();
        for(String model:List.of("male","female","spirit"))for(String direction:DIRECTIONS)
            readFrame(base,p,"body."+model+"."+direction,decode,images);
        for(var option:options)for(String direction:DIRECTIONS)
            readFrame(base,p,"option."+option.id()+"."+direction,decode,images);
        if(!p.isEmpty())throw new IOException("Campos REA desconhecidos");
        int[] durations=new int[0];var pivots=new HashMap<String,java.awt.Point>();
        if(Files.exists(base.resolve("walk.properties")))try {
            Properties walk=new Properties();
            if(Files.size(base.resolve("walk.properties"))>100_000)throw new IOException("Manifesto de caminhada excessivo");
            try(var in=Files.newInputStream(base.resolve("walk.properties"))){walk.load(in);}
            if(!"1".equals(walk.remove("schema"))||!"25".equals(walk.remove("frames")))throw new IOException("Caminhada incompatível");
            int[] times=Arrays.stream(Objects.toString(walk.remove("durations"),"").split(",")).mapToInt(Integer::parseInt).toArray();
            if(times.length!=25||Arrays.stream(times).anyMatch(time->time<1||time>2000))throw new IOException("Timing de caminhada inválido");
            var frames=new HashMap<String,BufferedImage>();var anchors=new HashMap<String,java.awt.Point>();
            for(String direction:DIRECTIONS) {
                String[] xy=Objects.toString(walk.remove("pivot."+direction),"").split(",");
                if(xy.length!=2)throw new IOException("Pivô de caminhada ausente");
                int x=Integer.parseInt(xy[0]),y=Integer.parseInt(xy[1]);
                if(x<0||x>=64||y<0||y>64)throw new IOException("Pivô de caminhada inválido");
                anchors.put(direction,new java.awt.Point(x,y));
                for(int index=0;index<25;index++)readFrame(base,walk,"frame."+direction+"."+index,decode,frames);
            }
            if(!walk.isEmpty())throw new IOException("Campos de caminhada desconhecidos");
            images.putAll(frames);durations=times;pivots=anchors;
        } catch(IOException|IllegalArgumentException error) {
            System.err.println("[Spirit Gate] Caminhada Spirit recusada; idle preservado: "+error.getMessage());
        }
        return new ReaCharacterAssets(images,options,durations,pivots);
    }

    /** Confere caminho, tamanho e hash antes de alocar o raster de dimensões fixas. */
    private static void readFrame(Path base,Properties p,String key,boolean decode,Map<String,BufferedImage> images) throws IOException {
        String[] v=Objects.toString(p.remove(key),"").split("\\|",-1);
        if(v.length!=2||!v[0].matches("(?:(?:bodies|options)/[a-z0-9_]+/(?:N|NE|E|SE|S|SW|W|NW)|walk/(?:N|NE|E|SE|S|SW|W|NW)/[0-9]{2})\\.png")||!v[1].matches("[a-f0-9]{64}"))
            throw new IOException("Frame REA inválido: "+key);
        if(!decode)return;
        Path file=base.resolve(v[0]);
        if(Files.isSymbolicLink(file)||!file.toRealPath().startsWith(base)||Files.size(file)>100_000)
            throw new IOException("Arquivo REA inválido: "+key);
        byte[] bytes=Files.readAllBytes(file);
        try {
            if(!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).equals(v[1]))
                throw new IOException("Hash REA divergente: "+key);
        } catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
        try(var in=new javax.imageio.stream.MemoryCacheImageInputStream(new java.io.ByteArrayInputStream(bytes))) {
            var readers=ImageIO.getImageReaders(in);if(!readers.hasNext())throw new IOException("PNG REA ilegível");
            var reader=readers.next();
            try {
                reader.setInput(in,true,true);
                if(!reader.getFormatName().equalsIgnoreCase("png")||reader.getWidth(0)!=64||reader.getHeight(0)!=64)
                    throw new IOException("Canvas REA inválido");
                var image=reader.read(0);if(!image.getColorModel().hasAlpha())throw new IOException("REA sem alfa");
                images.put(key,image);
            } finally {reader.dispose();}
        }
    }

    public List<CosmeticCatalog.Definition> options(){return options;}
    /** Durações nativas do deslocamento; vazio representa addon ausente ou recusado. */
    public int[] spiritWalkDurations(){return walkDurations.clone();}
    /** Limites residentes da vista efetivamente desenhada, inclusive diagonais e seus pivôs. */
    public java.awt.geom.Rectangle2D visualBounds(String model,int direction,int frame,boolean walking,float x,float y) {
        String view=DIRECTIONS.get(direction);boolean moving=model.equals("spirit")&&walking&&walkDurations.length>0;
        String key=moving?"frame."+view+"."+Math.floorMod(frame,walkDurations.length):"body."+model+"."+view;
        var bounds=bodyBounds.get(key);var pivot=moving?walkPivots.get(view):new java.awt.Point(32,63);
        return new java.awt.geom.Rectangle2D.Double(Math.round(x)-pivot.x+bounds.x,Math.round(y)-pivot.y+bounds.y,bounds.width,bounds.height);
    }

    /** Usa as oito vistas nativas; o vetor recebido já pertence à apresentação do servidor. */
    public static int direction(float x,float y) {
        if(!Float.isFinite(x)||!Float.isFinite(y))throw new IllegalArgumentException("Direção inválida");
        if(x==0&&y==0)return 4;
        return Math.floorMod((int)Math.round(Math.atan2(x,-y)/(Math.PI/4)),8);
    }

    /** Adaptador cardinal para limites visuais, com caminhada opcional exclusiva do Spirit. */
    public RpgPlayerSprites body(String model) {
        Map<Direction,BufferedImage> frames=new EnumMap<>(Direction.class);
        frames.put(Direction.FRONT,images.get("body."+model+".S"));
        frames.put(Direction.BACK,images.get("body."+model+".N"));
        frames.put(Direction.LEFT,images.get("body."+model+".W"));
        frames.put(Direction.RIGHT,images.get("body."+model+".E"));
        var result=RpgPlayerSprites.staticIdle(frames,32,63);
        if(model.equals("spirit")&&walkDurations.length>0) {
            var sequence=new EnumMap<Direction,List<BufferedImage>>(Direction.class);
            var anchors=new EnumMap<Direction,java.awt.Point>(Direction.class);
            for(var entry:Map.of(Direction.FRONT,"S",Direction.BACK,"N",Direction.LEFT,"W",Direction.RIGHT,"E").entrySet()) {
                var list=new ArrayList<BufferedImage>();
                for(int index=0;index<walkDurations.length;index++)list.add(images.get("frame."+entry.getValue()+"."+index));
                sequence.put(entry.getKey(),list);anchors.put(entry.getKey(),walkPivots.get(entry.getValue()));
            }
            result=result.withWalkFrames(sequence,anchors,walkDurations[0]);
        }
        return result;
    }

    /** Compõe peças originais por translação inteira; o modelo feminino fica no provador. */
    public boolean draw(Graphics2D original,String model,int direction,CosmeticCatalog.Selection selection,float x,float y) {
        return draw(original,model,direction,selection,x,y,0,false);
    }
    /** Caminhada opcional usa os pivôs por direção; parada mantém o idle instalado. */
    public boolean draw(Graphics2D original,String model,int direction,CosmeticCatalog.Selection selection,float x,float y,int frame,boolean walking) {
        String view=DIRECTIONS.get(direction);var body=images.get("body."+model+"."+view);if(body==null)return false;
        boolean moving=model.equals("spirit")&&walking&&walkDurations.length>0;
        if(moving)body=images.get("frame."+view+"."+Math.floorMod(frame,walkDurations.length));
        var g=(Graphics2D)original.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            int left=Math.round(x)-32,top=Math.round(y)-63;
            if(moving){var pivot=walkPivots.get(view);left=Math.round(x)-pivot.x;top=Math.round(y)-pivot.y;}
            g.drawImage(body,left,top,null);
            if(!model.equals("spirit")) {
                var clothing=images.get("option."+selection.clothing()+"."+view);
                var hair=images.get("option."+selection.hair()+"."+view);
                if(clothing!=null)g.drawImage(clothing,left+2,top-1,null);
                if(hair!=null)g.drawImage(hair,left+2,top+(model.equals("female")?3:1),null);
            }
            return true;
        } finally {g.dispose();}
    }
}
