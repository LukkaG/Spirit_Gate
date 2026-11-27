package com.projetok.multiplayer;

import com.projetok.prototype.DirectionalAnimation.Direction;
import com.projetok.prototype.rpg.*;
import java.awt.image.BufferedImage;
import java.net.InetAddress;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Confere composição original e admissão TCP sem salvar personagens ou exportar imagens. */
class ReaCharacterAssetsTest {
    static final Path PROJECT=Path.of("..");
    static final Path PACK=PROJECT.resolve(ReaCharacterAssets.FOLDER);

    @Test void originalLayersStayRegisteredOnBothModelsInAllEightViews() throws Exception {
        var assets=ReaCharacterAssets.load(PACK,true);
        assertEquals(88,assets.options().stream().filter(v->v.type().equals("hair")).count());
        assertEquals(83,assets.options().stream().filter(v->v.type().equals("clothing")).count());
        String[] views={"N","NE","E","SE","S","SW","W","NW"};
        float[][] facing={{0,-1},{1,-1},{1,0},{1,1},{0,1},{-1,1},{-1,0},{-1,-1}};
        for(int i=0;i<views.length;i++) {
            assertEquals(i,ReaCharacterAssets.direction(facing[i][0],facing[i][1]));
            for(String model:List.of("male","female")) {
                var body=ImageIO.read(PACK.resolve("bodies/"+model+"/"+views[i]+".png").toFile());
                for(var option:assets.options()) {
                    var selection=new CosmeticCatalog.Selection(option.type().equals("hair")?option.id():"rea_h013",option.type().equals("clothing")?option.id():"rea_c001");
                    var actual=new BufferedImage(80,80,BufferedImage.TYPE_INT_ARGB);var g=actual.createGraphics();
                    try{assertTrue(assets.draw(g,model,i,selection,40,71));}finally{g.dispose();}
                    var expected=new BufferedImage(80,80,BufferedImage.TYPE_INT_ARGB);g=expected.createGraphics();
                    try {
                        g.drawImage(body,8,8,null);
                        var clothing=ImageIO.read(PACK.resolve("options/"+selection.clothing()+"/"+views[i]+".png").toFile());
                        var hair=ImageIO.read(PACK.resolve("options/"+selection.hair()+"/"+views[i]+".png").toFile());
                        g.drawImage(clothing,10,7,null);g.drawImage(hair,10,model.equals("female")?11:9,null);
                    } finally {g.dispose();}
                    assertArrayEquals(expected.getRGB(0,0,80,80,null,0,80),actual.getRGB(0,0,80,80,null,0,80),model+"/"+option.id()+"/"+views[i]);
                }
            }
        }
    }

    @Test void productionUsesMaleForThreeRacesAndOriginalSpiritWithoutAccessories() throws Exception {
        var visuals=NetworkPlayerVisuals.forSession(PROJECT,null);assertTrue(visuals.approved());
        var assets=ReaCharacterAssets.load(PACK,true);
        var selected=new CosmeticCatalog.Selection("rea_h013","rea_c001");
        for(String race:List.of("human","reaper","aetheri","spirit")) {
            assertTrue(visuals.renderInfo(race).available());assertFalse(visuals.renderInfo(race).provisional());
            assertEquals(!race.equals("spirit"),visuals.supportsAccessories(race));
            assertEquals(race.equals("spirit"),visuals.definition(race).supports(RaceSpriteCatalog.Action.WALK));
            for(int direction=0;direction<8;direction++) {
                double angle=direction*Math.PI/4;
                var actual=new BufferedImage(80,80,BufferedImage.TYPE_INT_ARGB);var g=actual.createGraphics();
                try{visuals.draw(g,race,null,selected,Direction.FRONT,0,false,(float)Math.sin(angle),(float)-Math.cos(angle),40,71);}finally{g.dispose();}
                var expected=new BufferedImage(80,80,BufferedImage.TYPE_INT_ARGB);g=expected.createGraphics();
                try{assets.draw(g,race.equals("spirit")?"spirit":"male",direction,race.equals("spirit")?CosmeticCatalog.Selection.none():selected,40,71);}finally{g.dispose();}
                assertArrayEquals(expected.getRGB(0,0,80,80,null,0,80),actual.getRGB(0,0,80,80,null,0,80));
            }
        }
    }

    @Test void corruptImageIsRejectedBeforeDecodeAndFallsBack(@TempDir Path temporary) throws Exception {
        Path pack=temporary.resolve(ReaCharacterAssets.FOLDER);Files.createDirectories(pack.resolve("bodies/male"));
        Files.copy(PACK.resolve("manifest.properties"),pack.resolve("manifest.properties"));
        Files.write(pack.resolve("bodies/male/N.png"),new byte[]{1,2,3});
        assertTrue(assertThrows(java.io.IOException.class,()->ReaCharacterAssets.load(pack,true)).getMessage().contains("Hash"));
        assertFalse(NetworkPlayerVisuals.forSession(temporary,null).approved());
    }

    @Test void serverRejectsUnavailableIdsWithoutMutatingAppearance() throws Exception {
        var catalog=CosmeticCatalog.session(PROJECT,false);
        var world=new RpgSessionWorld(List.of("reaper","human"),catalog,true);
        world.enableRevisions(com.projetok.studio.WorldContent.baseline());
        try {
            assertFalse(world.join(1,new SessionCharacterSelection("Teste REA","reaper","rea_h999","none"),5));
            assertTrue(world.snapshot().actors().isEmpty());
            assertTrue(world.join(1,new SessionCharacterSelection("Teste REA","reaper","rea_h013","rea_c001"),5));
            assertFalse(world.appearance(1,new Protocol.AppearanceRequest(1,"rea_h999","none")));
            assertEquals("rea_h013",world.appearances().get(0).hair());
            assertEquals("rea_c001",world.appearances().get(0).clothing());
        } finally {world.closed();}
    }

    @Test void malformedOptionalManifestKeepsLegacyCatalogAndReportsFallback(@TempDir Path temporary) throws Exception {
        Path legacy=temporary.resolve("assets/dev/generated/corujao-iv-v1");Files.createDirectories(legacy);
        Files.copy(PROJECT.resolve("assets/dev/generated/corujao-iv-v1/manifest.properties"),legacy.resolve("manifest.properties"));
        Path pack=temporary.resolve(ReaCharacterAssets.FOLDER);Files.createDirectories(pack);
        Files.writeString(pack.resolve("manifest.properties"),"schema=999\n");
        var catalog=CosmeticCatalog.session(temporary,false);
        catalog.validate(new CosmeticCatalog.Selection("hair_short","tunic"));
        assertThrows(IllegalArgumentException.class,()->catalog.validate(new CosmeticCatalog.Selection("rea_h013","none")));
        assertTrue(catalog.warnings().stream().anyMatch(w->w.contains("REA recusado")));
        assertFalse(NetworkPlayerVisuals.forSession(temporary,null).approved());
    }

    @Test void twoTcpPeersSeeReaperInitialAndChangedCosmetics(@TempDir Path temporary) throws Exception {
        var catalog=CosmeticCatalog.session(PROJECT,false);
        try(var server=LauncherSession.start(InetAddress.getLoopbackAddress(),0,catalog,temporary)) {
            var chosen=new SessionCharacterSelection("Reaper REA","reaper","rea_h013","rea_c001");
            try(var first=LocalClient.character(InetAddress.getLoopbackAddress(),server.port(),chosen,false,false,null,Task201CharacterSessionTest.EMPTY);
                var second=Task201CharacterSessionTest.client(server,"Observador REA","human")) {
                first.revisions().renderer(p->CompletableFuture.completedFuture(null));
                Task201CharacterSessionTest.ready(first,second);
                Task201CharacterSessionTest.waitFor(()->first.appearances().size()==2&&second.appearances().size()==2,first,second);
                for(var peer:List.of(first,second)) {
                    assertEquals("rea_h013",peer.appearances().get(first.id()).hair());
                    assertEquals("rea_c001",peer.appearances().get(first.id()).clothing());
                }
                first.appearance("rea_h002","rea_p011");
                Task201CharacterSessionTest.waitFor(()->List.of(first,second).stream().allMatch(peer->peer.appearances().get(first.id()).hair().equals("rea_h002")&&peer.appearances().get(first.id()).clothing().equals("rea_p011")),first,second);
                assertThrows(IllegalArgumentException.class,()->catalog.validate(new CosmeticCatalog.Selection("rea_h999","none")));
                assertNull(server.failure());
            }
        }
    }
}
