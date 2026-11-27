package com.projetok.multiplayer;

import com.projetok.rpg.SharedRpgEncounter;
import com.projetok.studio.LiveRevision;
import com.projetok.studio.WorldContent;
import java.net.*;
import java.io.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

/** Ensaio TCP real em memória: negociação, bootstrap, legado e cortes completos. */
@Timeout(15)
class PresentationTransportTest {
    /** Habilita exclusivamente o opt-in de teste, sem arquivos de personagem ou serviços externos. */
    private static RpgSessionWorld backend() throws Exception {
        var world=new RpgSessionWorld(List.of("reaper","reaper"),null,true,20,
                SharedRpgEncounter.RewardPolicy.DISABLED,true);
        world.enableRevisions(LiveRevision.prepare(0,"forest",WorldContent.baseline().bundle().maps(),
                Task201CharacterSessionTest.EMPTY));
        return world;
    }

    /** Cliente mínimo do teste; montagem validada precede qualquer ACK. Não aplica GUI. */
    private static final class Peer implements AutoCloseable {
        final Socket socket;
        final PresentationCutCodec.Assembly assembly=new PresentationCutCodec.Assembly();
        final boolean presentation;
        PresentationProtocol.Proof proof;
        String hash;
        boolean resumed;
        Peer(LocalSimulationServer server,int application) throws Exception {
            presentation=application==8;
            socket=new Socket(InetAddress.getLoopbackAddress(),server.port());socket.setSoTimeout(3500);
            send(new Protocol.Hello(application,"Teste"+application));
            send(new Protocol.CharacterCreate("reaper","none","none"));
            assertInstanceOf(Protocol.Welcome.class,read());
            if(presentation)proof=assertInstanceOf(PresentationProtocol.Proof.class,read());
        }
        void send(Protocol.Message message)throws IOException {Protocol.write(socket.getOutputStream(),message);}
        Protocol.Message read()throws IOException {return Protocol.read(socket.getInputStream());}
        void bootstrap()throws Exception {
            for(int i=0;i<5000&&!resumed;i++) {
                var message=read();
                if(message instanceof Protocol.Content c) {
                    hash=c.hash();
                    if(c.kind()==Protocol.ContentKind.END)send(new Protocol.Content(Protocol.ContentKind.READY,c.transaction(),c.hash(),0,new byte[0]));
                    if(c.kind()==Protocol.ContentKind.ACTIVATE)send(new Protocol.Content(Protocol.ContentKind.ACTIVE,c.transaction(),c.hash(),0,new byte[0]));
                    if(c.kind()==Protocol.ContentKind.RESUME)resumed=true;
                } else if(presentation)fail("Corte antes de RESUME: "+message.getClass().getSimpleName());
            }
            assertTrue(resumed);
        }
        PresentationCutCodec.Decoded cut()throws Exception {
            for(int i=0;i<1000;i++) {
                var part=assertInstanceOf(PresentationProtocol.Part.class,read());
                var decoded=assembly.offer(part,System.nanoTime());
                if(decoded==null)continue;
                var h=decoded.header();assertEquals(proof.authority(),h.authority());
                if((h.flags()&PresentationProtocol.ACK_INELIGIBLE)==0)
                    send(new PresentationProtocol.Ack(h.authority(),h.context(),h.cut(),h.frontier()));
                return decoded;
            }
            throw new AssertionError("Lote não completou");
        }
        public void close()throws IOException {socket.close();}
    }

    @Test void mixedSevenAndEightKeepLegacyFramesAndDeliverExactNormalReceipt()throws Exception {
        try(var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,backend())) {
            server.start();
            try(var legacy=new Peer(server,7)) {
                legacy.bootstrap();
                assertInstanceOf(GameplayProtocol.State.class,legacy.read());
                assertInstanceOf(SkillProtocol.State.class,legacy.read());
                try(var modern=new Peer(server,8)) {
                    modern.bootstrap();var first=modern.cut();assertTrue(first.header().full());
                    assertTrue((first.header().flags()&PresentationProtocol.RESET_BASELINE)!=0);
                    modern.send(new Protocol.RevisionCommand(modern.hash,new GameplayProtocol.Request(1,GameplayProtocol.Operation.CHOOSE_DOMAIN,"thunder")));
                    modern.send(new Protocol.RevisionCommand(modern.hash,new SkillProtocol.Request(2,5,0,0,0,0)));
                    PresentationCutCodec.Active active=null;PresentationCutCodec.Receipt terminal=null;
                    long deadline=System.nanoTime()+6_000_000_000L;
                    while(terminal==null&&System.nanoTime()<deadline) {
                        var cut=modern.cut();
                        if(!cut.active().isEmpty())active=cut.active().get(0);
                        if(!cut.receipts().isEmpty())terminal=cut.receipts().get(0);
                    }
                    assertNotNull(active);assertNotNull(terminal);assertEquals(active.key(),terminal.key());
                    assertTrue(terminal.normal());assertEquals(0,terminal.reason());
                    boolean drained=false;
                    for(int i=0;i<30&&!drained;i++)drained=modern.cut().receipts().isEmpty();
                    assertTrue(drained,"ACK do corte terminal deve liberar o recibo");
                    long legacyGameplayTick=0,legacySkillTick=0;
                    for(int i=0;i<200&&(legacyGameplayTick<terminal.worldTick()||legacySkillTick<terminal.worldTick());i++) {
                        var gameplay=assertInstanceOf(GameplayProtocol.State.class,legacy.read());
                        var skills=assertInstanceOf(SkillProtocol.State.class,legacy.read());
                        legacyGameplayTick=gameplay.combat().session().world().tick();
                        legacySkillTick=skills.tick();
                    }
                    assertTrue(legacyGameplayTick>=terminal.worldTick(),"Peer7 segue recebendo G enquanto peer8 executa a skill");
                    assertTrue(legacySkillTick>=terminal.worldTick(),"Peer7 segue recebendo K enquanto peer8 executa a skill");
                    assertNull(server.failure());assertTrue(server.running());
                }
            }
        }
    }

    @Test void frozenBootstrapKeepsIndependentCutCadenceWithoutAdvancingWorldTick()throws Exception {
        try(var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,backend())) {
            server.start();
            try(var modern=new Peer(server,8)) {
                modern.bootstrap();modern.cut();
                try(var waiting=new Peer(server,7)) {
                    // O segundo peer não envia READY: o coordenador real mantém o mundo congelado.
                    Protocol.Content begin=null;
                    for(int i=0;i<100&&begin==null;i++)if(waiting.read() instanceof Protocol.Content c
                            &&c.kind()==Protocol.ContentKind.BEGIN)begin=c;
                    assertNotNull(begin);
                    PresentationProtocol.Header first=null,second=null;
                    for(int i=0;i<60&&second==null;i++) {
                        var h=modern.cut().header();
                        if((h.flags()&PresentationProtocol.FROZEN)!=0){if(first==null)first=h;else second=h;}
                    }
                    assertNotNull(first);assertNotNull(second);
                    assertEquals(first.tick(),second.tick());assertTrue(second.cut()>first.cut());
                    assertNull(server.failure());
                }
            }
        }
    }
}
