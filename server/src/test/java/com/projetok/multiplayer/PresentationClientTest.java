package com.projetok.multiplayer;

import com.projetok.rpg.SharedRpgEncounter;
import com.projetok.studio.*;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.UUID;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

/** Cliente de produção e EDT reais, sem JFrame, renderer de assets ou persistência. */
@Timeout(18)
class PresentationClientTest {
    private static final AssetCatalog.Result EMPTY=new AssetCatalog.Result(List.of(),List.of(),List.of());
    private interface Check {boolean get()throws Exception;}
    private static RpgSessionWorld world()throws Exception {
        var world=new RpgSessionWorld(List.of("reaper","reaper"),null,true,20,SharedRpgEncounter.RewardPolicy.DISABLED,true);
        world.enableRevisions(LiveRevision.prepare(0,"forest",WorldContent.baseline().bundle().maps(),EMPTY));return world;
    }
    private static LocalClient connect(LocalSimulationServer server,boolean modern)throws Exception {
        var selection=new SessionCharacterSelection(modern?"Novo":"Legado","reaper","none","none");
        var client=modern?LocalClient.presentationGame(InetAddress.getLoopbackAddress(),server.port(),selection,false,false,null,EMPTY)
                :LocalClient.skillGame(InetAddress.getLoopbackAddress(),server.port(),selection,false,false,null,EMPTY);
        client.revisions().renderer(prepared->CompletableFuture.completedFuture(null));return client;
    }
    /** Espera por condição observável, com prazo externo; não estabelece interleaving por sleep. */
    private static void await(LocalSimulationServer server,Check check)throws Exception {
        long until=System.nanoTime()+6_000_000_000L;
        while(System.nanoTime()<until){assertNull(server.failure());if(check.get())return;Thread.sleep(10);}
        assertTrue(check.get(),"Estado não chegou pelo TCP/EDT");
    }
    private static PresentationConsumer.View pump(LocalClient client)throws Exception {
        var result=new AtomicReference<PresentationConsumer.View>();
        SwingUtilities.invokeAndWait(()->result.set(client.applyPresentation()));return result.get();
    }

    @Test void readerDoesNotAckBeforeEdtAndLastEligibleSurvivesMailboxPressure()throws Exception {
        try(var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,world())) {
            server.start();try(var client=connect(server,true)) {
                await(server,()->!client.revisions().blocked());
                long start=server.snapshot().tick();long[] heartbeat={start};
                // Mais de32 cortes mesmo a10Hz. EDT não aplica nenhum durante essa fase.
                await(server,()->{
                    long tick=server.snapshot().tick();
                    if(tick-heartbeat[0]>=30){assertTrue(client.send(Protocol.Action.MOVE,0,0));heartbeat[0]=tick;}
                    return tick-start>=110;
                });
                assertNull(client.presentationCut());assertNull(client.snapshot());assertTrue(client.connected());
                assertThrows(IllegalStateException.class,client::applyPresentation);
                var first=pump(client);assertNotNull(first.cut());long context=first.cut().header().context();
                assertEquals(PresentationConsumer.Reason.STALE,first.reason());
                // Só o ACK emitido depois da EDT permite drenar e criar um contexto novo.
                await(server,()->{var view=pump(client);return view.cut()!=null&&view.cut().header().context()>context&&view.cut().header().full();});
                assertTrue(client.connected());assertNull(server.failure());
            }
        }
    }

    @Test void realClientAppliesPhysicalSkillsAndLifecycleTogetherWithLegacyObserver()throws Exception {
        try(var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,world())) {
            server.start();try(var modern=connect(server,true);var legacy=connect(server,false)) {
                await(server,()->{pump(modern);return modern.snapshot()!=null&&legacy.snapshot()!=null&&!modern.revisions().blocked()&&!legacy.revisions().blocked();});
                assertTrue(modern.presentationApplication());assertFalse(legacy.presentationApplication());
                assertTrue(modern.gameplay(GameplayProtocol.Operation.CHOOSE_DOMAIN,"thunder"));
                await(server,()->{pump(modern);return "thunder".equals(modern.playerSheet().progress().domain());});
                var origin=modern.snapshot().actors().stream().filter(a->a.id()==modern.id()).findFirst().orElseThrow();
                assertTrue(modern.castSkill(5,0,0,0,0));
                var active=new AtomicReference<PresentationConsumer.Projection>();
                await(server,()->{var view=pump(modern);view.projections().stream().filter(p->p.key().participant()==modern.id()).findFirst().ifPresent(active::set);return active.get()!=null;});
                assertTrue(modern.send(Protocol.Action.MOVE,1,0));
                var terminal=new AtomicReference<PresentationCutCodec.Receipt>();
                await(server,()->{
                    pump(modern);modern.presentationCut().receipts().stream().filter(r->r.key().equals(active.get().key())).findFirst().ifPresent(terminal::set);
                    return terminal.get()!=null;
                });
                assertTrue(terminal.get().normal());assertEquals(0,terminal.get().reason());
                var cut=modern.presentationCut();assertEquals(cut.skills(),modern.skills());assertEquals(cut.gameplay().sheet(),modern.playerSheet());
                assertEquals(cut.header().tick(),modern.snapshot().tick());assertEquals(cut.header().hash(),modern.revisions().hash());
                var actual=modern.snapshot().actors().stream().filter(a->a.id()==modern.id()).findFirst().orElseThrow();
                assertEquals(origin.x(),actual.x());assertEquals(origin.y(),actual.y());
                assertTrue(modern.skills().cooldowns().get(4)>0);assertTrue(modern.skills().events().stream().noneMatch(e->e.skill().equals("thunder_5")));
                await(server,()->legacy.skills()!=null&&legacy.skills().events().stream().anyMatch(e->e.player()==modern.id()&&e.skill().equals("thunder_5")));
                modern.close();assertFalse(pump(modern).bodyMasked(modern.id()));
                assertTrue(legacy.connected());assertNull(server.failure());
            }
        }
    }

    @Test void explicitPresentationFactoryDoesNotFallbackWhenServerIsDisabled()throws Exception {
        try(var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,new RpgSessionWorld())) {
            server.start();
            assertThrows(IOException.class,()->connect(server,true));
            assertTrue(server.snapshot().actors().isEmpty());assertNull(server.failure());
        }
    }

    /** Fonte TCP controlada conserva negociação/codec reais e retém os fragmentos após o fence. */
    @Test void firstNewContextFragmentRestoresOldBodyBeforeCompleteBaseline()throws Exception {
        var revision=WorldContent.baseline();var bytes=WorldContent.encode(revision);String hash=revision.hash();
        var authority=new UUID(11,17);var activeApplied=new CountDownLatch(1);var partialSent=new CountDownLatch(1);var release=new CountDownLatch(1);var finish=new CountDownLatch(1);
        try(var listener=new ServerSocket(0,2,InetAddress.getLoopbackAddress())) {
            listener.setSoTimeout(4000);
            var source=CompletableFuture.runAsync(()->{
                try(var socket=listener.accept()) {
                    socket.setSoTimeout(4000);var in=socket.getInputStream();var out=socket.getOutputStream();
                    assertEquals(8,assertInstanceOf(Protocol.Hello.class,Protocol.read(in)).version());
                    assertInstanceOf(Protocol.CharacterCreate.class,Protocol.read(in));
                    Protocol.write(out,new Protocol.Welcome(1));Protocol.write(out,new PresentationProtocol.Proof(authority,1,30));
                    Protocol.write(out,new Protocol.Content(Protocol.ContentKind.BEGIN,1,hash,bytes.length,new byte[0]));
                    for(int offset=0;offset<bytes.length;offset+=512)
                        Protocol.write(out,new Protocol.Content(Protocol.ContentKind.CHUNK,1,hash,offset,java.util.Arrays.copyOfRange(bytes,offset,Math.min(bytes.length,offset+512))));
                    Protocol.write(out,new Protocol.Content(Protocol.ContentKind.END,1,hash,0,new byte[0]));
                    assertEquals(Protocol.ContentKind.READY,assertInstanceOf(Protocol.Content.class,Protocol.read(in)).kind());
                    Protocol.write(out,new Protocol.Content(Protocol.ContentKind.ACTIVATE,1,hash,0,new byte[0]));
                    assertEquals(Protocol.ContentKind.ACTIVE,assertInstanceOf(Protocol.Content.class,Protocol.read(in)).kind());
                    Protocol.write(out,new Protocol.Content(Protocol.ContentKind.RESUME,1,hash,0,new byte[0]));
                    var actor=new Protocol.Actor(1,"Novo",140,300,100,100,400,0,false);
                    var g=new GameplayProtocol.State(hash,new Protocol.CombatState(new Protocol.SessionState(new Protocol.State(100,List.of(actor)),List.of()),List.of()),new GameplayProtocol.Sheet(java.util.Map.of(),java.util.Map.of()));
                    var k=new SkillProtocol.State(hash,100,List.of(),List.of(0,0,0,0,0),0,false);
                    var execution=new com.projetok.rpg.RpgSkillEngine.ExecutionTransition(new com.projetok.rpg.RpgSkillEngine.ExecutionIdentity(authority,1,1,1),
                            com.projetok.rpg.RpgSkillEngine.ExecutionPhase.ATIVA,"forest","thunder",new com.projetok.domain.entity.Position(140,300),0,32,0,1,com.projetok.rpg.RpgSkillEngine.ExecutionReason.NONE);
                    var first=new PresentationSnapshot(authority,1,1,100,1,hash,"forest",false,PresentationSnapshot.Coverage.FULL,PresentationSnapshot.Reason.NONE,
                            g,k,List.of(new PresentationSnapshot.Participant(1,1)),List.of(new PresentationSnapshot.OrderedTransition(execution,1)),List.of());
                    for(var part:PresentationCutCodec.encode(first,true,true))Protocol.write(out,part);
                    assertTrue(activeApplied.await(3,TimeUnit.SECONDS));
                    assertEquals(1,assertInstanceOf(PresentationProtocol.Ack.class,Protocol.read(in)).context());
                    var next=new PresentationSnapshot(authority,2,2,100,1,hash,"forest",false,PresentationSnapshot.Coverage.FULL,PresentationSnapshot.Reason.NONE,
                            g,k,first.roster(),first.active(),List.of());
                    var parts=PresentationCutCodec.encode(next,true,true);
                    Protocol.write(out,parts.get(0));partialSent.countDown();
                    assertTrue(release.await(3,TimeUnit.SECONDS));
                    for(int i=1;i<parts.size();i++)Protocol.write(out,parts.get(i));
                    assertEquals(2,assertInstanceOf(PresentationProtocol.Ack.class,Protocol.read(in)).context());
                    assertTrue(finish.await(3,TimeUnit.SECONDS));
                }catch(Exception error){throw new java.util.concurrent.CompletionException(error);}
            });
            try(var client=LocalClient.presentationGame(InetAddress.getLoopbackAddress(),listener.getLocalPort(),new SessionCharacterSelection("Novo","reaper","none","none"),false,false,null,EMPTY)) {
                client.revisions().renderer(prepared->CompletableFuture.completedFuture(null));
                long until=System.nanoTime()+3_000_000_000L;boolean masked=false;
                while(System.nanoTime()<until&&!masked){masked=pump(client).bodyMasked(1);if(!masked)Thread.sleep(5);}
                assertTrue(masked);activeApplied.countDown();assertTrue(partialSent.await(3,TimeUnit.SECONDS));
                var observed=new AtomicReference<PresentationConsumer.View>();
                until=System.nanoTime()+2_000_000_000L;
                do {
                    SwingUtilities.invokeAndWait(()->observed.set(client.presentationView()));
                    if(observed.get().reason()==PresentationConsumer.Reason.SCOPE)break;
                    Thread.sleep(5);
                }while(System.nanoTime()<until);
                assertEquals(PresentationConsumer.Reason.SCOPE,observed.get().reason());
                assertFalse(observed.get().bodyMasked(1));assertEquals(1,observed.get().cut().header().context());
                var duringPartial=pump(client);
                assertEquals(PresentationConsumer.Reason.SCOPE,duringPartial.reason());
                assertFalse(duringPartial.bodyMasked(1));assertEquals(1,duringPartial.cut().header().context());
                release.countDown();until=System.nanoTime()+2_000_000_000L;
                while(System.nanoTime()<until&&(client.presentationCut()==null||client.presentationCut().header().context()!=2)){pump(client);Thread.sleep(5);}
                assertNotNull(client.presentationCut());assertEquals(2,client.presentationCut().header().context());
                finish.countDown();
                source.get(4,TimeUnit.SECONDS);
            }finally {activeApplied.countDown();release.countDown();finish.countDown();}
        }
    }
}
