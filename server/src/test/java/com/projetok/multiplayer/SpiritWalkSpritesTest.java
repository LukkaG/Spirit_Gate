package com.projetok.multiplayer;

import com.projetok.prototype.DirectionalAnimation.Direction;
import com.projetok.prototype.rpg.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Regressão do deslocamento Spirit com pixels reais e relógio explícito, sem exportações. */
class SpiritWalkSpritesTest {
    static final Path PROJECT=Path.of(".."),PACK=PROJECT.resolve(ReaCharacterAssets.FOLDER);

    @Test void allTwoHundredFramesKeepNativeDirectionPixelsAndFixedSequencePivot() throws Exception {
        var visuals=NetworkPlayerVisuals.forSession(PROJECT,null);assertTrue(visuals.approved());
        String[] directions={"N","NE","E","SE","S","SW","W","NW"};
        float[][] vectors={{0,-1},{1,-1},{1,0},{1,1},{0,1},{-1,1},{-1,0},{-1,-1}};
        int[][] pivots={{35,53},{40,52},{40,53},{41,56},{35,57},{23,56},{25,53},{25,52}};
        assertEquals(25,visuals.sprites("spirit").walkFrames());
        for(String race:List.of("human","reaper","aetheri"))assertFalse(visuals.definition(race).supports(RaceSpriteCatalog.Action.WALK));
        for(int direction=0;direction<8;direction++)for(int frame=0;frame<25;frame++) {
            var actual=new BufferedImage(128,128,BufferedImage.TYPE_INT_ARGB);var g=actual.createGraphics();
            try {assertTrue(visuals.draw(g,"spirit",null,CosmeticCatalog.Selection.none(),Direction.FRONT,frame,true,vectors[direction][0],vectors[direction][1],64,80));}finally{g.dispose();}
            var expected=new BufferedImage(128,128,BufferedImage.TYPE_INT_ARGB);g=expected.createGraphics();
            try {
                var source=ImageIO.read(PROJECT.resolve("output/spirit_run_8_direcoes_v1/Frames/"+directions[direction]+"/"+String.format("%02d.png",frame)).toFile());
                g.drawImage(source,64-pivots[direction][0],80-pivots[direction][1],null);
            }finally{g.dispose();}
            assertArrayEquals(expected.getRGB(0,0,128,128,null,0,128),actual.getRGB(0,0,128,128,null,0,128),directions[direction]+"/"+frame);
            int left=128,top=128,right=0,bottom=0;
            for(int y=0;y<128;y++)for(int x=0;x<128;x++)if((expected.getRGB(x,y)>>>24)!=0) {
                left=Math.min(left,x);top=Math.min(top,y);right=Math.max(right,x+1);bottom=Math.max(bottom,y+1);
            }
            var bounds=visuals.visualBounds("spirit",new RemoteSpriteAnimation.Pose(Direction.FRONT,true,frame),vectors[direction][0],vectors[direction][1],64,80);
            assertEquals(new java.awt.geom.Rectangle2D.Double(left,top,right-left,bottom-top),bounds,directions[direction]+"/bounds/"+frame);
        }
    }

    private Protocol.State state(long tick,float x) {
        return new Protocol.State(tick,List.of(new Protocol.Actor(1,"Spirit",x,100,100,100,1000,0,false,0,1,0)));
    }

    @Test void preservesNinetyThreeAndNinetyFourMillisecondBoundariesAndStopsOnIdle() throws Exception {
        var visuals=NetworkPlayerVisuals.forSession(PROJECT,null);var animation=new RemoteSpriteAnimation();
        animation.update(state(0,100),0);assertFalse(visuals.pose(animation,1,0,"spirit").walking());
        animation.update(state(1,101),100);
        long tick=1;float x=101;
        int[] elapsed={0,92,93,186,187,2332,2333};int[] frames={0,0,1,1,2,24,0};
        long refreshed=100;
        for(int index=0;index<elapsed.length;index++) {
            long now=100+elapsed[index];
            while(refreshed+100<=now){refreshed+=100;animation.update(state(++tick,++x),refreshed);}
            var pose=visuals.pose(animation,1,now,"spirit");
            assertTrue(pose.walking());assertEquals(frames[index],pose.frame(),"elapsed="+elapsed[index]);
        }
        animation.update(state(++tick,x),2434);var stopped=visuals.pose(animation,1,2434,"spirit");assertFalse(stopped.walking());
        var image=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);var g=image.createGraphics();
        try{visuals.draw(g,"spirit",null,CosmeticCatalog.Selection.none(),stopped.direction(),stopped.frame(),stopped.walking(),0,1,32,63);}finally{g.dispose();}
        var idle=ImageIO.read(PACK.resolve("bodies/spirit/S.png").toFile());
        assertArrayEquals(idle.getRGB(0,0,64,64,null,0,64),image.getRGB(0,0,64,64,null,0,64));
        animation.update(state(++tick,++x),2500);
        assertTrue(visuals.pose(animation,1,2999,"spirit").walking());
        assertFalse(visuals.pose(animation,1,3000,"spirit").walking());
    }

    @Test void corruptOptionalWalkKeepsSpiritIdleAndRestOfPack(@TempDir Path temporary) throws Exception {
        Path target=temporary.resolve(ReaCharacterAssets.FOLDER);Files.createDirectories(target);
        try(var files=Files.walk(PACK)) {
            for(Path source:files.filter(Files::isRegularFile).toList()) {
                Path relative=PACK.relativize(source);
                if(!relative.toString().endsWith(".png")&&!relative.toString().endsWith(".properties"))continue;
                Path copy=target.resolve(relative);Files.createDirectories(copy.getParent());Files.copy(source,copy);
            }
        }
        Files.write(target.resolve("walk/N/00.png"),new byte[]{1,2,3});
        var visuals=NetworkPlayerVisuals.forSession(temporary,null);
        assertTrue(visuals.approved());assertEquals(1,visuals.sprites("spirit").walkFrames());
        assertFalse(visuals.definition("spirit").supports(RaceSpriteCatalog.Action.WALK));
        assertTrue(visuals.supportsAccessories("human"));
        assertEquals(0,ReaCharacterAssets.load(target,true).spiritWalkDurations().length);
    }
}
