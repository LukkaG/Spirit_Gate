package com.projetok.multiplayer;

import java.io.*;
import java.util.*;
import com.projetok.studio.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/** TCP loopback real: o consumidor aplica os fatos antes dos recibos; nenhuma GUI ou publicação. */
@Timeout(30)
class ScaleTcpTest {
    static final AssetCatalog.Result EMPTY=new AssetCatalog.Result(List.of(),List.of(),List.of());
    static class Applied implements ScaleConsumer.Application {
        ScaleCutCodec.State state;final List<ScalePageCodec.Event> events=new ArrayList<>();final List<ScalePageCodec.Lifecycle> terminals=new ArrayList<>();int snapshots;
        public void snapshot(ScaleCutCodec.State value){state=value;snapshots++;}
        public void event(ScalePageCodec.Event value){events.add(value);}
        public void terminal(ScalePageCodec.Lifecycle value){terminals.add(value);}
    }
    static ScaleTcpClient client(ScaleTcpServer server,String name,String race,Applied applied)throws Exception {return new ScaleTcpClient(server.port(),new SessionCharacterSelection(name,race,"none","none"),applied,EMPTY);}
    @Test void bootstrapAndRealMovementUseIndependentWriterAndAuthoritativeWorld()throws Exception {
        var server=ScaleTcpServer.experimentalLoopback(0,WorldContent.baseline());
        try(server){server.start();var applied=new Applied();try(var client=client(server,"Primeiro","reaper",applied)){
            assertTrue(client.resumed());assertEquals(1,applied.snapshots);assertEquals(2,client.contract().capacity());assertEquals(2,ScaleProtocol.REVISION);
            var before=client.state().actors().stream().filter(a->a.id()==client.destination().participant()).findFirst().orElseThrow();
            client.request(44,1L,0,0f,1f);long deadline=System.nanoTime()+3_000_000_000L;boolean moved=false;
            while(!moved&&System.nanoTime()<deadline){client.pump();moved=client.state().actors().stream().anyMatch(a->a.id()==before.id()&&a.y()>before.y());}
            assertTrue(moved);assertNull(server.failure());assertEquals(1,server.players());
        }}
        assertTrue(server.terminated());assertEquals(0,server.players());assertEquals(0,server.connections());
    }
    static void pumpUntil(ScaleTcpClient first,ScaleTcpClient second,java.util.function.BooleanSupplier condition,long millis)throws Exception {
        long deadline=System.nanoTime()+millis*1_000_000L;while(!condition.getAsBoolean()&&System.nanoTime()<deadline){first.pump();if(second!=null)second.pump();}assertTrue(condition.getAsBoolean(),"Condição TCP não atingida");
    }
    static String portal(LiveRevision revision,String region){return revision.bundle().scenes().portals().entrySet().stream().filter(e->e.getValue().startsWith(region+"|")).findFirst().orElseThrow().getKey();}
    static LiveRevision travelContent()throws Exception {
        var maps=new TreeMap<>(WorldContent.baseline().bundle().maps());var forest=maps.get("forest");maps.put("forest",forest.withElements(forest.elements().stream().filter(e->e.kind()!=WorldDocument.Kind.ENEMY).toList()));return LiveRevision.prepare(0,"forest",maps,EMPTY);
    }
    static LiveRevision deathContent()throws Exception {
        var maps=new TreeMap<>(WorldContent.baseline().bundle().maps());var forest=maps.get("forest");var enemy=forest.elements().stream().filter(e->e.kind()==WorldDocument.Kind.ENEMY).findFirst().orElseThrow();
        var elements=new ArrayList<>(forest.elements().stream().filter(e->e.kind()!=WorldDocument.Kind.ENEMY).toList());int id=0;
        for(int[] point:new int[][]{{205,300},{192,262},{160,238},{120,238},{88,262}})elements.add(enemy.at("fatal"+id++,point[0],point[1]));
        maps.put("forest",forest.withElements(elements));return LiveRevision.prepare(0,"forest",maps,EMPTY);
    }
    @Test void twoRealConsumersReceiveFourTerminalImpactsAndThirdIsRefused()throws Exception {
        try(var server=ScaleTcpServer.experimentalLoopback(0,WorldContent.baseline())){server.start();var one=new Applied();var two=new Applied();
            try(var first=client(server,"Primeiro","reaper",one);var second=client(server,"Segundo","human",two)){
                assertThrows(IOException.class,()->client(server,"Terceiro","human",new Applied()));assertEquals(2,server.players());
                first.request(45,1L,4,"thunder");first.request(46,2L,5,0,0L,0f,0f);
                pumpUntil(first,second,()->one.events.stream().anyMatch(e->e.kind()==2&&((ScalePageCodec.Lifecycle)e.payload()).phase()==0),3000);
                var origin=one.state.actors().stream().filter(a->a.id()==first.destination().participant()).findFirst().orElseThrow();
                first.request(44,3L,0,0f,1f);
                pumpUntil(first,second,()->!one.terminals.isEmpty()&&!two.terminals.isEmpty(),5000);
                for(var a:List.of(one,two)){
                    assertEquals(1,a.terminals.size());assertEquals(1,a.terminals.get(0).phase());assertEquals(32,a.terminals.get(0).deadline()-a.terminals.get(0).start());
                    var impacts=a.events.stream().filter(e->e.participant()==first.destination().participant()&&e.kind()==1&&((ScalePageCodec.Combat)e.payload()).type()==1).toList();
                    assertEquals(4,impacts.size());assertEquals(1,impacts.stream().map(ScalePageCodec.Event::tick).distinct().count());assertEquals(a.terminals.get(0).deadline(),a.terminals.get(0).sample());
                }
                var after=one.state.actors().stream().filter(a->a.id()==origin.id()).findFirst().orElseThrow();assertEquals(origin.x(),after.x());assertEquals(origin.y(),after.y());
                pumpUntil(first,second,()->((Number)server.metrics().snapshot().get("terminalDebt")).longValue()==0,2000);assertNull(server.failure());
                var metrics=server.metrics().snapshot();assertTrue(((Number)metrics.get("peakSharedLedgerSlots")).longValue()>=1);assertEquals(0,((Number)metrics.get("sharedLedgerSlots")).longValue());
                System.out.println("SCALE004B_LEDGER "+ScaleWorkloadMain.json(Map.of("peakSharedSlots",metrics.get("peakSharedLedgerSlots"),"peakConsumerDebt",metrics.get("peakTerminalDebt"),"remainingSharedSlots",metrics.get("sharedLedgerSlots"))));
            }
        }
    }
    @Test void oneTravelsThenSimultaneousOppositeTripsKeepContextsAndPrivacyIndependent()throws Exception {
        var revision=travelContent();try(var server=ScaleTcpServer.experimentalLoopback(0,revision)){server.start();var one=new Applied();var two=new Applied();
            try(var first=client(server,"Primeiro","reaper",one);var second=client(server,"Segundo","human",two)){
                var original=first.contract();long otherGeneration=second.contract().identity().generation();long[] sequence={0,0};
                first.request(53,++sequence[0],4,portal(revision,"forest"));
                pumpUntil(first,second,()->first.contract().identity().generation()==2&&first.resumed(),5000);
                assertEquals(otherGeneration,second.contract().identity().generation());assertEquals(List.of(first.destination().participant()),first.state().roster().stream().map(ScaleCutCodec.Roster::participant).toList());
                assertEquals("village",first.region());assertEquals("forest",second.region());
                assertTrue(first.state().actors().stream().noneMatch(a->a.kind()==1));assertTrue(second.state().actors().stream().noneMatch(a->a.kind()==2));
                var oldAck=new ScaleProtocol.Control(37,original.identity(),first.destination(),List.of(0L));first.sendFrame(ScaleProtocol.encode(oldAck,original));
                first.request(45,++sequence[0],4,"thunder");first.request(46,++sequence[0],5,0,0L,0f,0f);
                pumpUntil(first,second,()->!one.terminals.isEmpty(),4000);assertTrue(two.events.stream().noneMatch(e->e.participant()==first.destination().participant()));assertTrue(two.terminals.isEmpty());
                long moveDeadline=System.nanoTime()+4_000_000_000L;
                while(first.state().actors().stream().filter(a->a.id()==first.destination().participant()).findFirst().orElseThrow().y()<350&&System.nanoTime()<moveDeadline){first.request(44,++sequence[0],0,0f,1f);first.pump();second.pump();}first.request(44,++sequence[0],0,0f,0f);
                while(second.state().actors().stream().filter(a->a.id()==second.destination().participant()).findFirst().orElseThrow().y()>355&&System.nanoTime()<moveDeadline){second.request(44,++sequence[1],0,0f,-1f);first.pump();second.pump();}
                second.request(44,++sequence[1],0,0f,0f);
                first.pump();second.pump();
                first.request(53,++sequence[0],4,portal(revision,"village"));second.request(53,++sequence[1],4,portal(revision,"forest"));
                pumpUntil(first,second,()->first.contract().identity().generation()==3&&first.resumed()&&second.contract().identity().generation()==2&&second.resumed(),6000);
                assertEquals("forest",first.region(),"primeiro="+first.state());assertEquals("village",second.region(),"segundo="+second.state());assertTrue(first.state().actors().stream().noneMatch(a->a.kind()==2));
                assertTrue(second.state().actors().stream().anyMatch(a->a.kind()==2));assertTrue(second.state().actors().stream().noneMatch(a->a.kind()==1));
                assertTrue(((Number)server.metrics().snapshot().get("staleFrames")).longValue()>=1);assertNull(server.failure());assertEquals(2,server.players());
            }
        }
    }
    @Test void contextOfferCanWaitSeveralOwnerTicksForAccept()throws Exception {
        var revision=travelContent();
        try(var server=ScaleTcpServer.experimentalLoopback(0,revision)){
            server.start();
            try(var first=client(server,"Primeiro","reaper",new Applied());
                var second=client(server,"Segundo","human",new Applied())){
                first.beforeContextAccept(()->{
                    long cycle=server.metrics().count("owner");
                    pumpUntil(second,null,()->server.metrics().count("owner")>=cycle+6,1000);
                    assertEquals(2,server.players());
                    assertEquals(1L,server.metrics().snapshot().get("liveObservations"));
                    assertNull(server.failure());
                });
                first.request(53,1L,4,portal(revision,"forest"));
                pumpUntil(first,second,()->first.contract().identity().generation()==2&&first.resumed(),5000);
                assertEquals("village",first.region());
                assertEquals("forest",second.region());
            }
        }
    }

    @Test void invalidBridgeGenerationAndPartialFrameTimeoutCannotStopHealthyPeer()throws Exception {
        try(var server=ScaleTcpServer.experimentalLoopback(0,WorldContent.baseline())){server.start();var alive=new Applied();
            try(var first=client(server,"Invalido","reaper",new Applied());var second=client(server,"Saudavel","human",alive)){
                first.request(46,1L,1,0,1_000_000_000_001L,140f,300f);
                pumpUntil(second,null,()->server.players()==1,3000);assertNull(server.failure());long before=alive.snapshots;
                try(var replacement=client(server,"Reposicao","human",new Applied())){
                    assertNotEquals(first.destination(),replacement.destination());replacement.sendFragment(new byte[]{0,0});
                    pumpUntil(second,null,()->server.players()==1,3500);assertTrue(alive.snapshots>before);assertNull(server.failure());
                }
            }
        }
    }
    @Test void noReceiptDuringTravelAndNoReadingAreIsolatedWithDistinctReentry()throws Exception {
        for(boolean keepReading:List.of(true,false)){
            try(var server=ScaleTcpServer.experimentalLoopback(0,WorldContent.baseline())){server.start();var slow=new Applied();var healthy=new Applied();
                try(var first=client(server,"Lento","reaper",slow);var second=client(server,"Saudavel","human",healthy)){
                    first.receipts(false,true);first.request(45,1L,4,"thunder");first.request(46,2L,5,0,0L,0f,0f);
                    if(keepReading)pumpUntil(first,second,()->!slow.events.isEmpty(),2500);
                    first.request(53,3L,4,portal(WorldContent.baseline(),"forest"));
                    long until=System.nanoTime()+7_000_000_000L;boolean disconnected=false;long sequence=0;int before=healthy.snapshots;
                    while(server.players()!=1&&System.nanoTime()<until){
                        second.request(44,++sequence,0,1f,0f);second.pump();
                        if(keepReading&&!disconnected)try{first.poll();}catch(EOFException|java.net.SocketException expected){disconnected=true;}
                    }
                    assertEquals(1,server.players());assertTrue(healthy.snapshots>before+10);assertEquals(1,second.contract().identity().generation());assertNull(server.failure());
                    try(var replacement=client(server,"Nova entrada","reaper",new Applied())){assertTrue(replacement.destination().participant()>first.destination().participant());assertTrue(replacement.destination().generation()>first.destination().generation());assertNotEquals(first.contract().identity(),replacement.contract().identity());}
                }
            }
        }
    }
    @Test void twoPlayersCannotWalkThroughEachOther()throws Exception {
        var revision=travelContent();try(var server=ScaleTcpServer.experimentalLoopback(0,revision)){server.start();var one=new Applied();var two=new Applied();
            try(var first=client(server,"Primeiro","human",one);var second=client(server,"Segundo","human",two)){
                for(long sequence=1;sequence<=16;sequence++){
                    first.request(44,sequence,0,0f,1f);second.request(44,sequence,0,0f,-1f);first.pump();second.pump();
                    var actors=one.state.actors().stream().filter(a->a.kind()==0).toList();if(actors.size()==2){float distance=Math.abs(actors.get(0).y()-actors.get(1).y());assertTrue(distance>=2*revision.profile().actorRadius()-.01);assertTrue(actors.get(0).y()<actors.get(1).y());}
                }
                var actors=one.state.actors().stream().filter(a->a.kind()==0).toList();assertEquals(2,actors.size());assertTrue(Math.abs(actors.get(0).y()-actors.get(1).y())<40);assertNull(server.failure());
            }
        }
    }
    @Test @Timeout(55) void deathAndRespawnRemainAuthoritativeAndOpenFreshObservation()throws Exception {
        try(var server=ScaleTcpServer.experimentalLoopback(0,deathContent())){server.start();var one=new Applied();var two=new Applied();
            try(var first=client(server,"Primeiro","human",one);var second=client(server,"Segundo","human",two)){
                var home=first.state().actors().stream().filter(a->a.kind()==0&&a.id()==first.destination().participant()).findFirst().orElseThrow();
                pumpUntil(first,second,()->first.state().actors().stream().anyMatch(a->a.id()==first.destination().participant()&&a.hp()==0),45000);
                assertEquals(2,server.players());var identity=first.destination();long generation=first.contract().identity().generation();
                pumpUntil(first,second,()->first.state().actors().stream().filter(a->a.kind()==1&&a.hp()>0).allMatch(a->Math.hypot(a.x()-home.x(),a.y()-home.y())>50),5000);
                first.request(53,1L,0,"self");pumpUntil(first,second,()->first.contract().identity().generation()==generation+1&&first.resumed(),5000);
                assertEquals(identity,first.destination());assertTrue(first.state().actors().stream().anyMatch(a->a.id()==identity.participant()&&a.hp()>0));assertNull(server.failure());
            }
        }
    }
    /** RECOVER reoferta o mesmo destino com recibos independentes para fato e terminal. */
    @Test void recoveryCountsReoffersWithoutCreatingNewDestinations()throws Exception {
        try(var server=ScaleTcpServer.experimentalLoopback(0,travelContent())){
            server.start();var applied=new Applied();
            try(var client=client(server,"Reoferta","reaper",applied)){
                assertEquals(0L,server.metrics().snapshot().get("eventsProduced"));
                client.receipts(false,false);
                client.request(45,1L,4,"thunder");
                client.request(46,2L,5,0,0L,0f,0f);
                pumpUntil(client,null,()->!applied.events.isEmpty(),3000);
                long firstFrontier=ScalePageCodec.through(applied.events.get(applied.events.size()-1));
                sendReceipt(client,41,0L);
                pumpUntil(client,null,()->(long)server.metrics().snapshot().get("eventDestinationsReoffered")>0,3000);
                assertEquals((long)applied.events.size(),server.metrics().snapshot().get("eventDestinationsOffered"));
                sendReceipt(client,37,firstFrontier);
                client.receipts(true,false);
                pumpUntil(client,null,()->!applied.terminals.isEmpty()
                        &&(long)server.metrics().snapshot().get("backlogGlobalSequences")==0,4000);
                var terminal=applied.terminals.get(0);
                long frontier=ScalePageCodec.through(applied.events.get(applied.events.size()-1));
                sendReceipt(client,41,frontier);
                pumpUntil(client,null,()->(long)server.metrics().snapshot().get("terminalDestinationsReoffered")==1,3000);
                assertEquals(1L,server.metrics().snapshot().get("terminalDestinationsOffered"));
                assertEquals(0L,server.metrics().snapshot().get("terminalReceipts"));
                sendReceipt(client,40,terminal.participant(),terminal.generation(),terminal.execution(),terminal.version());
                pumpUntil(client,null,()->(long)server.metrics().snapshot().get("terminalReceipts")==1,3000);
                assertEquals(1,applied.terminals.size());
                assertNull(server.failure());
            }
        }
    }

    private static void sendReceipt(ScaleTcpClient client,int opcode,Object...fields)throws IOException {
        var contract=client.contract();
        client.sendFrame(ScaleProtocol.encode(new ScaleProtocol.Control(opcode,contract.identity(),
                client.destination(),List.of(fields)),contract));
    }

    /** Injeta a ocupa??o no owner durante DRAIN, antes da chamada real ao mundo. */
    @Test void respawnRechecksSpawnOccupancyDuringDrain()throws Exception {
        var decisions=new java.util.concurrent.atomic.AtomicInteger();
        try(var server=ScaleTcpServer.experimentalLoopback(0,travelContent())){
            server.beforeRespawn((world,id)->{
                try{
                    var sessions=(java.util.Map<?,?>)fixtureField(world,"sessions");
                    var dead=sessions.get(id);
                    var occupant=sessions.entrySet().stream().filter(entry->!entry.getKey().equals(id)).findFirst().orElseThrow().getValue();
                    var actor=(com.projetok.rpg.RpgWorld)fixtureField(dead,"world");
                    var proxy=(com.projetok.domain.entity.GameEntity)fixtureField(occupant,"proxy");
                    var home=(com.projetok.domain.entity.Position)fixtureField(dead,"home");
                    if(decisions.getAndIncrement()==0){
                        actor.receiveDamage(10000);
                        if(Math.hypot(proxy.getPosition().x()-home.x(),proxy.getPosition().y()-home.y())<=40)throw new IllegalStateException("Casa ocupada antes da injecao");
                        proxy.setPosition(home);
                    }
                }catch(ReflectiveOperationException brokenFixture){throw new IllegalStateException(brokenFixture);}
            });
            server.start();
            try(var first=client(server,"Primeiro","human",new Applied());var second=client(server,"Segundo","human",new Applied())){
                var destination=first.destination();
                var otherContext=second.contract().identity();
                long generation=first.contract().identity().generation();
                first.request(53,1L,0,"self");
                pumpUntil(first,second,()->first.contract().identity().generation()==generation+1&&first.resumed(),5000);
                assertEquals(0,first.state().actors().stream().filter(a->a.id()==destination.participant()&&a.kind()==0).findFirst().orElseThrow().hp());
                first.request(53,2L,0,"self");
                pumpUntil(first,second,()->first.contract().identity().generation()==generation+2&&first.resumed(),5000);
                assertTrue(first.state().actors().stream().anyMatch(a->a.id()==destination.participant()&&a.kind()==0&&a.hp()>0));
                assertEquals(2,decisions.get());
                assertEquals(destination,first.destination());
                assertEquals(otherContext,second.contract().identity());
                assertEquals(2,server.players());
                assertNull(server.failure());
            }
        }
    }

    /** A fixture controla dados privados sem adicionar mutadores ao mundo de produ??o. */
    private static Object fixtureField(Object target,String name)throws ReflectiveOperationException {
        var field=target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    @Test void closeReleasesMonitorBeforeWaitingForAcceptedSocketPublication()throws Exception {
        var accepted=new java.util.concurrent.CountDownLatch(1);var release=new java.util.concurrent.CountDownLatch(1);
        try(var server=ScaleTcpServer.experimentalLoopback(0,travelContent(),()->{accepted.countDown();try{if(!release.await(3,java.util.concurrent.TimeUnit.SECONDS))throw new IllegalStateException("Barreira não liberada");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}})){
            server.start();try(var socket=new java.net.Socket(java.net.InetAddress.getLoopbackAddress(),server.port())){
                assertTrue(accepted.await(1,java.util.concurrent.TimeUnit.SECONDS));long start=System.nanoTime();var closer=new Thread(server::close,"scale-test-closer");closer.start();
                long until=start+1_000_000_000L;while(server.running()&&System.nanoTime()<until)Thread.onSpinWait();assertFalse(server.running());release.countDown();closer.join(2500);
                assertFalse(closer.isAlive());assertTrue(server.terminated());assertTrue(System.nanoTime()-start<900_000_000L,"Join não pode aguardar monitor retido pelo próprio close");
            }finally{release.countDown();}
        }
    }
}
