package com.projetok.multiplayer;

import com.projetok.domain.entity.Position;
import com.projetok.domain.movement.CollisionService;
import com.projetok.rpg.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static com.projetok.multiplayer.PresentationSnapshot.*;
import static org.junit.jupiter.api.Assertions.*;

/** Componentes reais de retenção/engine, com relógio explícito e writer controlado por barreiras. */
class PresentationChannelTest {
    /** Adaptador sem socket/IA: conserva owner, tokens, recursos e cooldowns reais. */
    private static final class Backend implements SessionSimulation {
        final PresentationOwner owner=new PresentationOwner();
        boolean failReceiver;
        final RpgSkillEngine engine=new RpgSkillEngine(transition->{owner.accept(transition);if(failReceiver)throw new IllegalStateException("Falha sintética");});
        final Map<Integer,RpgWorld> worlds=new LinkedHashMap<>();
        final String hash="a".repeat(64);
        long tick;
        Backend() {
            var space=new CollisionService.Space(960,640,List.of(),List.of());
            var scenes=new RpgSceneSet("forest",Map.of("forest",new RpgSceneSet.Geometry(space,new Position(140,300))),Map.of(),Map.of(),Map.of(),Map.of());
            var encounter=new SharedRpgEncounter(Map.of("forest",space),Map.of(),SharedRpgEncounter.RewardPolicy.DISABLED);
            for(int id=1;id<=2;id++) {
                var world=new RpgWorld(CharacterIdentity.create("Raio"+id,"reaper","azure"),scenes);
                world.useNetworkFootprint();world.awardExperience(RpgProgression.builtin().threshold(20));
                assertTrue(world.chooseDomain("thunder"));
                encounter.join(id,world);worlds.put(id,world);
            }
            owner.reconcile(worlds,hash,engine,false);
        }
        void cast(){assertTrue(engine.cast(1,worlds.get(1),new RpgSkillEngine.Cast(5,0,0,0,0),worlds));}
        void advance(int count){for(int i=0;i<count;i++)step();}
        void reset(){engine.clear();owner.reconcile(worlds,hash,engine,true);}
        void ready(){int limit=10000;while(engine.state(1).cooldowns().get(4)>0||worlds.get(1).networkState().stamina()<400){assertTrue(limit-->0);step();}}
        public void step(){owner.invalidateCaptures();tick++;worlds.values().forEach(w->w.tick(0,0));engine.clock(tick);engine.tick(worlds);owner.reconcile(worlds,hash,engine,false);}
        public Protocol.State snapshot(){return new Protocol.State(tick,worlds.entrySet().stream().map(e->{var s=e.getValue().networkState();return new Protocol.Actor(e.getKey(),s.identity().name(),s.x(),s.y(),s.hp(),s.maxHp(),s.stamina(),s.coins(),false);}).toList());}
        public PresentationSnapshot presentationSnapshotFor(int id){
            var gameplay=new GameplayProtocol.State(hash,new Protocol.CombatState(new Protocol.SessionState(snapshot(),List.of()),List.of()),new GameplayProtocol.Sheet(Map.of(),Map.of()));
            var state=engine.state(id);var skills=new SkillProtocol.State(hash,tick,List.of(),state.cooldowns(),state.sentryShots(),state.windCheckpoint());
            return owner.capture(id,tick,hash,false,gameplay,skills,engine);
        }
        public boolean reservePresentationFor(int id,PresentationSnapshot s){return owner.reserve(id,s,engine);}
        public void presentationWritten(int id,PresentationSnapshot s){owner.written(id,s);}
        public void presentationDiscarded(int id,PresentationSnapshot s){owner.discard(id,s);}
        public void presentationAcknowledged(int id,long context,List<RpgSkillEngine.ExecutionIdentity> keys){owner.acknowledge(id,context,keys);}
        public void presentationPressure(int id,long context){owner.pressure(id,context);}
        public boolean recoverPresentation(int id,long context){return owner.recover(id,context,engine);}
        public boolean join(int id,String name){return false;}
        public void leave(int id){owner.depart(id,engine);worlds.remove(id);}
        public boolean accept(int id,Protocol.Intent intent){return false;}
        int debt(){return presentationSnapshotFor(2).terminals().size();}
    }
    private static PresentationProtocol.Ack ack(PresentationChannel.Delivery delivery) {
        var s=delivery.snapshot();return new PresentationProtocol.Ack(s.authority(),s.context(),s.cut(),s.frontier());
    }
    /** Publicação simulada comprova a fronteira de flush; não substitui o ensaio TCP separado. */
    private static PresentationChannel.Delivery publish(Backend backend,PresentationChannel channel) {
        var d=channel.captureAndOffer(backend,2);assertNotNull(d);assertSame(d,channel.claim());
        channel.complete(d,true);channel.consume(backend,2);return d;
    }

    @Test void activeAckAfterTerminalDoesNotReleaseItsFutureReceipt() {
        var backend=new Backend();var channel=new PresentationChannel();backend.cast();
        var active=publish(backend,channel);backend.advance(32);assertEquals(1,backend.debt());
        assertTrue(channel.offerAck(ack(active),0));channel.consume(backend,2);
        assertEquals(1,backend.debt());assertEquals(0,channel.ledgerSize());
        var terminal=publish(backend,channel);assertEquals(1,terminal.snapshot().terminals().size());
        assertTrue(channel.offerAck(ack(terminal),1));channel.consume(backend,2);
        assertEquals(0,backend.debt());assertEquals(0,channel.ledgerSize());
        assertTrue(channel.offerAck(ack(terminal),2));channel.consume(backend,2);assertEquals(0,backend.debt());
    }

    @Test void earlyAckWaitsForSuccessfulWriteCompletionInBothOrders() {
        for(boolean ackDuringWrite:List.of(false,true)) {
            var backend=new Backend();var channel=new PresentationChannel();backend.cast();publish(backend,channel);backend.advance(32);
            var terminal=channel.captureAndOffer(backend,2);assertSame(terminal,channel.claim());
            if(!ackDuringWrite)channel.complete(terminal,true);
            assertTrue(channel.offerAck(ack(terminal),0));
            if(ackDuringWrite){channel.consume(backend,2);assertEquals(1,backend.debt());assertNull(channel.claim());channel.complete(terminal,true);}
            channel.consume(backend,2);assertEquals(0,backend.debt());
        }
    }

    @Test void failedWriteNeverPromotesEarlyAckOrRecoversChannel() {
        var backend=new Backend();var channel=new PresentationChannel();backend.cast();publish(backend,channel);backend.advance(32);
        var terminal=channel.captureAndOffer(backend,2);channel.claim();
        channel.offerAck(ack(terminal),0);channel.consume(backend,2);assertEquals(1,backend.debt());
        channel.complete(terminal,false);channel.consume(backend,2);
        assertEquals(1,backend.debt());assertNull(channel.captureAndOffer(backend,2));
    }

    @Test void replacedUnclaimedActiveDoesNotCreateRetrospectiveDebt() {
        var backend=new Backend();var channel=new PresentationChannel();backend.cast();
        var old=channel.captureAndOffer(backend,2);backend.advance(32);assertEquals(1,backend.debt());
        var next=channel.captureAndOffer(backend,2);assertSame(next,channel.claim());
        assertTrue(next.snapshot().terminals().isEmpty());assertEquals(0,backend.debt());
        assertTrue(channel.offerAck(ack(old),0));channel.consume(backend,2);
        assertEquals(1,channel.ledgerSize());channel.complete(next,true);channel.consume(backend,2);
    }

    @Test void claimWinsReplacementWithoutMixingBatchOrAllowingOverlappingWrite()throws Exception {
        var backend=new Backend();var channel=new PresentationChannel();backend.cast();
        var old=channel.captureAndOffer(backend,2);
        var claimed=new CountDownLatch(1);var finish=new CountDownLatch(1);
        var writer=CompletableFuture.supplyAsync(()->{
            var d=channel.claim();claimed.countDown();
            try {if(!finish.await(2,TimeUnit.SECONDS))throw new AssertionError("Owner não liberou writer");}
            catch(InterruptedException e){Thread.currentThread().interrupt();throw new CompletionException(e);}
            channel.complete(d,true);return d;
        });
        try {
            assertTrue(claimed.await(2,TimeUnit.SECONDS));backend.advance(32);
            var next=channel.captureAndOffer(backend,2);assertEquals(1,next.snapshot().terminals().size());
            assertNull(channel.claim());finish.countDown();assertSame(old,writer.get(2,TimeUnit.SECONDS));
            assertNull(channel.claim());channel.consume(backend,2);assertSame(next,channel.claim());
            channel.complete(next,true);channel.consume(backend,2);
            channel.offerAck(ack(next),0);channel.consume(backend,2);assertEquals(0,backend.debt());
        } finally {finish.countDown();}
    }

    @Test void forgedOrWrongContextAcksCannotReleaseReceipts() {
        var backend=new Backend();var channel=new PresentationChannel();backend.cast();publish(backend,channel);backend.advance(32);
        var terminal=publish(backend,channel);var good=ack(terminal);
        for(var bad:List.of(new PresentationProtocol.Ack(UUID.randomUUID(),good.context(),good.cut(),good.frontier()),
                new PresentationProtocol.Ack(good.authority(),good.context()+1,good.cut(),good.frontier()),
                new PresentationProtocol.Ack(good.authority(),good.context(),good.cut()+100,good.frontier()),
                new PresentationProtocol.Ack(good.authority(),good.context(),good.cut(),good.frontier()-1)))channel.offerAck(bad,0);
        channel.consume(backend,2);assertEquals(1,backend.debt());
        channel.offerAck(good,1);channel.consume(backend,2);assertEquals(0,backend.debt());
    }

    @Test void oldContextInFlightAndAckCannotReleaseNewGeneration() {
        var backend=new Backend();var channel=new PresentationChannel();backend.cast();
        var old=channel.captureAndOffer(backend,2);channel.claim();
        backend.reset();backend.cast();var fresh=channel.captureAndOffer(backend,2);
        assertTrue(fresh.snapshot().context()>old.snapshot().context());assertTrue(fresh.reset());
        channel.offerAck(ack(old),0);channel.consume(backend,2);channel.complete(old,true);channel.consume(backend,2);
        assertSame(fresh,channel.claim());channel.complete(fresh,true);channel.consume(backend,2);
        backend.advance(32);assertEquals(1,backend.debt());
        channel.offerAck(ack(old),1);channel.consume(backend,2);assertEquals(1,backend.debt());
        var terminal=publish(backend,channel);channel.offerAck(ack(terminal),2);channel.consume(backend,2);assertEquals(0,backend.debt());
    }

    @Test void fullLedgerWithoutAckNeverResetsAndDrainsOnlyExactTerminal() {
        var backend=new Backend();var channel=new PresentationChannel();backend.cast();
        var active=publish(backend,channel);backend.advance(32);
        for(int i=1;i<32;i++)publish(backend,channel);
        assertEquals(32,channel.ledgerSize());assertEquals(1,backend.debt());
        var ineligible=publish(backend,channel);
        assertFalse(ineligible.eligible());assertEquals(Coverage.DEGRADED,ineligible.snapshot().coverage());
        assertEquals(Reason.LEDGER,ineligible.snapshot().reason());assertTrue(ineligible.snapshot().terminals().isEmpty());
        assertEquals(32,channel.ledgerSize());assertEquals(1,backend.debt());
        channel.offerAck(ack(active),0);channel.consume(backend,2);assertEquals(1,backend.debt());
        var drain=channel.captureAndOffer(backend,2);assertTrue(drain.eligible());assertEquals(1,drain.snapshot().terminals().size());
        channel.consume(backend,2);assertSame(drain,channel.claim()); // pending com recibo não é apagado por recovery.
        channel.complete(drain,true);channel.consume(backend,2);assertEquals(1,backend.debt());
        channel.offerAck(ack(drain),1);channel.consume(backend,2);assertEquals(0,backend.debt());
        var reset=channel.captureAndOffer(backend,2);assertTrue(reset.snapshot().context()>active.snapshot().context());
        assertTrue(reset.reset());assertTrue(reset.eligible());assertEquals(1,channel.ledgerSize());
        assertEquals(238,backend.engine.state(1).cooldowns().get(4)); // Reset visual não apaga cooldown autoritativo.
    }

    @Test void idleFullLedgerStillRequiresAckBeforeResetEvenWithoutSkillDebt() {
        var backend=new Backend();var channel=new PresentationChannel();PresentationChannel.Delivery last=null;
        for(int i=0;i<32;i++)last=publish(backend,channel);
        long context=last.snapshot().context();
        for(int i=0;i<3;i++){var d=publish(backend,channel);assertFalse(d.eligible());assertEquals(context,d.snapshot().context());}
        assertEquals(32,channel.ledgerSize());channel.offerAck(ack(last),0);channel.consume(backend,2);
        var next=channel.captureAndOffer(backend,2);assertTrue(next.snapshot().context()>context);assertTrue(next.reset());
    }

    @Test void ledgerDrainCannotRecoverFailedEngineOrInterruptItsPhysicalEnd() {
        var backend=new Backend();var channel=new PresentationChannel();PresentationChannel.Delivery last=null;
        for(int i=0;i<32;i++)last=publish(backend,channel);
        var pressured=publish(backend,channel);assertFalse(pressured.eligible());
        backend.failReceiver=true;backend.cast();
        assertTrue(backend.worlds.get(1).skillFixedExecution());
        assertEquals(RpgSkillEngine.LifecycleStatus.FAILED,backend.engine.readLifecycle().status());
        channel.offerAck(ack(last),0);channel.consume(backend,2);
        var failed=publish(backend,channel);
        assertEquals(last.snapshot().context(),failed.snapshot().context());
        assertEquals(Coverage.DEGRADED,failed.snapshot().coverage());assertEquals(Reason.ENGINE_FAILED,failed.snapshot().reason());
        assertTrue(failed.snapshot().active().isEmpty());
        backend.advance(32);
        assertEquals(238,backend.engine.state(1).cooldowns().get(4));
        assertTrue(backend.engine.readLifecycle().active().isEmpty());
        assertEquals(RpgSkillEngine.LifecycleStatus.FAILED,backend.engine.readLifecycle().status());
        assertFalse(backend.worlds.get(1).skillFixedExecution());
    }

    @Test void inboxAndSlidingRateHaveSeparateBoundedFailureSignals() {
        var backend=new Backend();var channel=new PresentationChannel();
        var a=new PresentationProtocol.Ack(new UUID(7,11),1,1,0);
        for(int i=0;i<4;i++)assertTrue(channel.offerAck(a,i));assertFalse(channel.offerAck(a,4));
        assertEquals(1,channel.droppedAcks());channel.consume(backend,2);
        var rate=new PresentationChannel();
        for(int i=0;i<30;i++){assertTrue(rate.offerAck(a,i));rate.consume(backend,2);}
        assertFalse(rate.offerAck(a,999_999_999L));assertTrue(rate.offerAck(a,1_000_000_000L));
        assertEquals(1,rate.droppedAcks());
    }
}
