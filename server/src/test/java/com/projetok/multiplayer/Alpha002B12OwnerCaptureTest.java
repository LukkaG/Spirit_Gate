package com.projetok.multiplayer;

import com.projetok.rpg.*;
import com.projetok.domain.entity.Position;
import com.projetok.domain.movement.CollisionService;
import com.projetok.studio.LiveRevision;
import com.projetok.studio.WorldContent;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;
import static com.projetok.multiplayer.PresentationSnapshot.*;
import static org.junit.jupiter.api.Assertions.*;

/** Owner real em memória: geração/corte, reservas e fail-closed sem socket ou publicação. */
class Alpha002B12OwnerCaptureTest {
    private record Fixture(RpgSessionWorld world, LiveRevision revision) { }

    /** Bootstrap de conteúdo existente, sem exportar ou instalar conteúdo externo. */
    private static Fixture fixture(boolean enabled) throws Exception {
        var world=new RpgSessionWorld(List.of("reaper","reaper"),null,true,20,
                SharedRpgEncounter.RewardPolicy.SYNTHETIC_PARTICIPANTS,enabled);
        var revision=LiveRevision.prepare(0,"forest",WorldContent.baseline().bundle().maps(),Task201CharacterSessionTest.EMPTY);
        world.enableRevisions(revision);
        join(world,1);
        return new Fixture(world,revision);
    }

    /** Admissão segue READY/ACTIVE/RESUME, sem fabricar uma sessão via reflexão. */
    private static void join(RpgSessionWorld world,int id) {
        join(world,id,"reaper","thunder");
    }
    private static void join(RpgSessionWorld world,int id,String race,String domain) {
        assertTrue(world.join(id,new SessionCharacterSelection("Raio"+id,race,"none","none"),7));
        boolean resumed=false;
        for(int i=0;i<5000&&!resumed;i++) {
            var message=world.nextContent(id);assertNotNull(message);
            if(message.kind()==Protocol.ContentKind.END)
                world.contentAck(id,new Protocol.Content(Protocol.ContentKind.READY,message.transaction(),message.hash(),0,new byte[0]));
            if(message.kind()==Protocol.ContentKind.ACTIVATE)
                world.contentAck(id,new Protocol.Content(Protocol.ContentKind.ACTIVE,message.transaction(),message.hash(),0,new byte[0]));
            resumed=message.kind()==Protocol.ContentKind.RESUME;
        }
        assertTrue(resumed);
        assertTrue(world.gameplay(id,new GameplayProtocol.Request(1,GameplayProtocol.Operation.CHOOSE_DOMAIN,domain)));
    }

    @Test void defaultHasNoCaptureAndOptInDoesNotChangeLegacyState() throws Exception {
        var legacy=fixture(false).world();var observed=fixture(true).world();
        assertFalse(legacy.supportsPresentationCapture());
        assertThrows(IllegalStateException.class,()->legacy.presentationSnapshotFor(1));
        assertTrue(observed.supportsPresentationCapture());
        assertTrue(legacy.skill(1,new SkillProtocol.Request(2,5,0,0,0,0)));
        assertTrue(observed.skill(1,new SkillProtocol.Request(2,5,0,0,0,0)));
        for(int i=0;i<33;i++) {
            assertEquals(legacy.snapshot(),observed.snapshot());
            assertEquals(legacy.skillsSnapshotFor(1),observed.skillsSnapshotFor(1));
            assertEquals(legacy.gameplaySnapshotFor(1),observed.gameplaySnapshotFor(1));
            legacy.step();observed.step();
        }
    }

    @Test void captureAndFreezeKeepOnePhysicalResourceLifecycleCut() throws Exception {
        var world=fixture(true).world();
        assertTrue(world.skill(1,new SkillProtocol.Request(2,5,0,0,0,0)));
        world.step();var first=world.presentationSnapshotFor(1);
        assertEquals(Coverage.FULL,first.coverage());
        assertEquals(first.globalTick(),first.gameplay().combat().session().world().tick());
        assertEquals(first.globalTick(),first.skills().tick());
        assertEquals(1,first.active().size());
        var active=first.active().get(0);
        assertEquals(first.roster().get(0).generation(),active.execution().identity().generation());
        assertEquals(32,active.execution().deadlineTick()-active.execution().startTick());
        assertThrows(UnsupportedOperationException.class,()->first.roster().clear());
        assertTrue(world.reservePresentationFor(1,first));
        world.freeze(true);world.step();var frozen=world.presentationSnapshotFor(1);
        assertTrue(frozen.frozen());assertTrue(frozen.cut()>first.cut());
        assertEquals(first.globalTick(),frozen.globalTick());
        assertEquals(active.execution().sampleTick(),frozen.active().get(0).execution().sampleTick());
        assertEquals(first.frontier(),frozen.frontier());
        assertFalse(world.reservePresentationFor(1,first));
        world.freeze(false);for(int i=0;i<31;i++)world.step();
        var end=world.presentationSnapshotFor(1);
        assertTrue(end.active().isEmpty());assertEquals(1,end.terminals().size());
        assertEquals(RpgSkillEngine.ExecutionPhase.NORMAL,end.terminals().get(0).execution().phase());
        assertTrue(end.terminals().get(0).frontier()>active.frontier());
        assertEquals(32,end.terminals().get(0).execution().sampleTick());
    }

    @Test void neverAnnouncedExecutionCreatesNoRetrospectiveTerminalDebt() throws Exception {
        var world=fixture(true).world();
        assertTrue(world.skill(1,new SkillProtocol.Request(2,5,0,0,0,0)));
        var capturedOnly=world.presentationSnapshotFor(1);
        assertEquals(1,capturedOnly.active().size());
        for(int i=0;i<32;i++)world.step();
        var end=world.presentationSnapshotFor(1);
        assertTrue(end.active().isEmpty());assertTrue(end.terminals().isEmpty());
        assertFalse(world.reservePresentationFor(1,capturedOnly));
        assertEquals(Coverage.FULL,end.coverage());
    }

    @Test void leaveKeepsTerminalForOtherObserverAndFreesMonotonicConnectionIds() throws Exception {
        var world=fixture(true).world();join(world,2);
        var old=world.presentationSnapshotFor(1);
        assertTrue(world.skill(1,new SkillProtocol.Request(2,5,0,0,0,0)));
        var exposed=world.presentationSnapshotFor(2);
        assertTrue(world.reservePresentationFor(2,exposed));
        world.leave(1);
        var remaining=world.presentationSnapshotFor(2);
        assertEquals(1,remaining.roster().size());assertEquals(2,remaining.roster().get(0).id());
        assertEquals(RpgSkillEngine.ExecutionPhase.CANCELADA,remaining.terminals().get(0).execution().phase());
        assertEquals(1,remaining.terminals().get(0).execution().identity().participant());
        join(world,3);
        assertTrue(world.skill(3,new SkillProtocol.Request(2,5,0,0,0,0)));
        var next=world.presentationSnapshotFor(3);
        assertEquals(Coverage.FULL,next.coverage());
        assertTrue(next.roster().stream().filter(p->p.id()==3).findFirst().orElseThrow().generation()>old.roster().get(0).generation());
        assertEquals(old.authority(),next.authority());
    }

    @Test void revisionAndRestoredHashReceiveNewGenerationsAndContexts() throws Exception {
        var f=fixture(true);var world=f.world();
        var original=world.capture();var first=world.presentationSnapshotFor(1);
        assertTrue(world.skill(1,new SkillProtocol.Request(2,5,0,0,0,0)));
        var active=world.presentationSnapshotFor(1);assertTrue(world.reservePresentationFor(1,active));
        world.freeze(true);
        world.installRevision(world.prepareRevision(f.revision()));
        var installed=world.presentationSnapshotFor(1);
        world.installRevision(original);
        var restored=world.presentationSnapshotFor(1);
        assertEquals(first.hash(),installed.hash());assertEquals(first.hash(),restored.hash());
        assertTrue(installed.context()>first.context());assertTrue(restored.context()>installed.context());
        assertTrue(installed.roster().get(0).generation()>first.roster().get(0).generation());
        assertTrue(restored.roster().get(0).generation()>installed.roster().get(0).generation());
        assertEquals(first.authority(),restored.authority());
        assertEquals(first.globalTick(),restored.globalTick());
        assertTrue(restored.active().isEmpty());assertTrue(restored.terminals().isEmpty());
        assertFalse(world.reservePresentationFor(1,active));
    }

    @Test void failedEngineCannotRegainFullAcrossRevisionOrContextReset() throws Exception {
        var f=fixture(true);var world=f.world();
        assertTrue(world.skill(1,new SkillProtocol.Request(2,5,0,0,0,0)));
        var good=world.presentationSnapshotFor(1);assertTrue(world.reservePresentationFor(1,good));
        var engine=(RpgSkillEngine)get(world,"skills");
        // Estado FAILED injetado: falhas reais do receptor já são exercitadas pela matriz B1.1.
        set(engine,"observationFailure",RpgSkillEngine.ObservationFailure.RECEIVER_EXCEPTION);
        var failed=world.presentationSnapshotFor(1);
        assertEquals(Coverage.DEGRADED,failed.coverage());assertEquals(Reason.ENGINE_FAILED,failed.reason());
        assertTrue(failed.active().isEmpty());assertFalse(world.reservePresentationFor(1,good));
        world.installRevision(world.prepareRevision(f.revision()));
        var reset=world.presentationSnapshotFor(1);
        assertTrue(reset.context()>good.context());
        assertEquals(Coverage.DEGRADED,reset.coverage());assertEquals(Reason.ENGINE_FAILED,reset.reason());
        assertSame(engine,get(world,"skills"));
    }

    @Test void captureRejectsForeignThreadBeforeReadingWorld() throws Exception {
        var world=fixture(true).world();world.presentationSnapshotFor(1);
        var request=CompletableFuture.supplyAsync(()->world.presentationSnapshotFor(1));
        var error=assertThrows(CompletionException.class,request::join);
        assertInstanceOf(IllegalStateException.class,error.getCause());
    }

    @Test void respawnInSameWorldStartsAnotherGeneration() throws Exception {
        var world=fixture(true).world();var before=world.presentationSnapshotFor(1);
        var actor=participantWorld(world,1);actor.receiveDamage(10_000);world.step();
        assertTrue(world.request(1,new Protocol.WorldRequest(2,Protocol.WorldAction.RESPAWN,"home")));
        var after=world.presentationSnapshotFor(1);
        assertSame(actor,participantWorld(world,1));
        assertTrue(after.roster().get(0).generation()>before.roster().get(0).generation());
        assertTrue(after.context()>before.context());assertEquals(before.authority(),after.authority());
    }

    @Test void stalePhysicalCutCannotBeReservedEvenWithoutSkillTransition() throws Exception {
        var world=fixture(true).world();
        var old=world.presentationSnapshotFor(1);
        world.step();
        assertFalse(world.reservePresentationFor(1,old));
        var fresh=world.presentationSnapshotFor(1);assertTrue(world.reservePresentationFor(1,fresh));
        world.accept(1,new Protocol.Intent(2,Protocol.Action.MOVE,1,0));
        assertFalse(world.reservePresentationFor(1,fresh));
    }

    @Test void realLightReviveChangesGenerationAndPreservesOtherObserversOldTerminal() throws Exception {
        var world=fixture(true).world();join(world,2,"human","light");
        assertTrue(world.skill(1,new SkillProtocol.Request(2,5,0,0,0,0)));
        var before=world.presentationSnapshotFor(2);assertTrue(world.reservePresentationFor(2,before));
        set(participantWorld(world,1),"hp",0);world.step(); // Morte administrativa sintética antes do revive real.
        assertTrue(world.skill(2,new SkillProtocol.Request(2,3,1,0,0,0)));
        var after=world.presentationSnapshotFor(2);
        long oldGeneration=before.roster().stream().filter(p->p.id()==1).findFirst().orElseThrow().generation();
        long newGeneration=after.roster().stream().filter(p->p.id()==1).findFirst().orElseThrow().generation();
        assertTrue(newGeneration>oldGeneration);assertEquals(before.context(),after.context());
        assertEquals(oldGeneration,after.terminals().get(0).execution().identity().generation());
        assertEquals(RpgSkillEngine.ExecutionPhase.CANCELADA,after.terminals().get(0).execution().phase());
    }

    /** Núcleo de capacidade sem IA ou disco; custos/cooldowns reais são aguardados, nunca relaxados. */
    private static final class Core {
        final PresentationOwner owner=new PresentationOwner();
        final RpgSkillEngine engine=new RpgSkillEngine(owner::accept);
        final Map<Integer,RpgWorld> worlds=new LinkedHashMap<>();
        final String hash="a".repeat(64);
        long tick;
        Core() {
            var space=new CollisionService.Space(960,640,List.of(),List.of());
            var scenes=new RpgSceneSet("forest",Map.of("forest",new RpgSceneSet.Geometry(space,new Position(140,300))),Map.of(),Map.of(),Map.of(),Map.of());
            var encounter=new SharedRpgEncounter(space,SharedRpgEncounter.RewardPolicy.DISABLED);
            for(int id=1;id<=2;id++) {
                var world=new RpgWorld(CharacterIdentity.create("Raio"+id,"reaper","azure"),scenes);
                world.useNetworkFootprint();world.awardExperience(RpgProgression.builtin().threshold(20));
                assertTrue(world.chooseDomain("thunder"));encounter.join(id,world);worlds.put(id,world);
            }
            owner.reconcile(worlds,hash,engine,false);
        }
        void advance(int count) {
            for(int i=0;i<count;i++) {
                owner.invalidateCaptures();tick++;worlds.values().forEach(w->w.tick(0,0));
                engine.clock(tick);engine.tick(worlds);owner.reconcile(worlds,hash,engine,false);
            }
        }
        void ready(int id) {
            int limit=10_000;
            while(engine.state(id).cooldowns().get(4)>0 || worlds.get(id).networkState().stamina()<400) {
                assertTrue(limit-->0,"Recursos não regeneraram no orçamento sintético");advance(1);
            }
        }
        void cast(int id) {assertTrue(engine.cast(id,worlds.get(id),new RpgSkillEngine.Cast(5,0,0,0,0),worlds));}
        PresentationSnapshot capture() {
            var actors=worlds.entrySet().stream().map(e->{var s=e.getValue().networkState();
                return new Protocol.Actor(e.getKey(),s.identity().name(),s.x(),s.y(),s.hp(),s.maxHp(),s.stamina(),s.coins(),false);}).toList();
            var state=new Protocol.State(tick,actors);
            var gameplay=new GameplayProtocol.State(hash,new Protocol.CombatState(new Protocol.SessionState(state,List.of()),List.of()),
                    new GameplayProtocol.Sheet(Map.of(),Map.of()));
            var resources=engine.state(2);
            var skills=new SkillProtocol.State(hash,tick,List.of(),resources.cooldowns(),resources.sentryShots(),resources.windCheckpoint());
            return owner.capture(2,tick,hash,false,gameplay,skills,engine);
        }
    }

    @Test void terminalCreditSurvivesFrontierAndCaptureExhaustion() throws Exception {
        for(String exhaustedCounter:List.of("frontier","cut","context")) {
            var core=new Core();
            set(core.owner,"frontier",Long.MAX_VALUE-2);
            core.cast(1);var active=core.capture();assertTrue(core.owner.reserve(2,active,core.engine));
            if(exhaustedCounter.equals("cut")) {set(core.owner,"cut",Long.MAX_VALUE);core.capture();}
            if(exhaustedCounter.equals("context")) {
                set(core.owner,"context",Long.MAX_VALUE);
                core.owner.reconcile(core.worlds,"b".repeat(64),core.engine,false);
            }
            core.advance(32);var end=core.capture();
            assertEquals(1,end.terminals().size(),exhaustedCounter);
            assertEquals(RpgSkillEngine.ExecutionPhase.NORMAL,end.terminals().get(0).execution().phase());
            assertEquals(Long.MAX_VALUE,end.terminals().get(0).frontier());
            if(!exhaustedCounter.equals("frontier")) {
                assertEquals(Coverage.UNAVAILABLE,end.coverage());assertEquals(0,end.cut());
                assertFalse(end.publishable());assertFalse(core.capture().publishable());
            }
        }
        var rejected=new Core();set(rejected.owner,"frontier",Long.MAX_VALUE-1);
        rejected.cast(1);var unavailable=rejected.capture();
        assertEquals(Coverage.DEGRADED,unavailable.coverage());
        assertFalse(rejected.owner.reserve(2,unavailable,rejected.engine));
        rejected.advance(32);assertFalse(rejected.worlds.get(1).skillFixedExecution());
    }

    @Test void pressurePreservesTerminalSlotsAndNeverBlocksCasts() {
        var core=new Core();
        for(int i=0;i<15;i++) {
            core.ready(1);core.cast(1);var cut=core.capture();assertTrue(core.owner.reserve(2,cut,core.engine));
            core.advance(32);
        }
        core.ready(1);core.cast(1);core.cast(2);
        var both=core.capture();assertEquals(15,both.terminals().size());assertEquals(2,both.active().size());
        assertTrue(core.owner.reserve(2,both,core.engine));core.advance(32);
        var seventeen=core.capture();assertEquals(17,seventeen.terminals().size());
        assertFalse(core.owner.reserve(2,seventeen,core.engine));
        core.ready(1);core.cast(1);core.advance(32);
        var degraded=core.capture();assertEquals(Coverage.DEGRADED,degraded.coverage());
        assertEquals(Reason.PRESSURE,degraded.reason());assertEquals(17,degraded.terminals().size());
        assertTrue(degraded.active().isEmpty());assertFalse(core.worlds.get(1).skillFixedExecution());
    }

    @Test void exhaustedGenerationCannotRepeatedlyRemoveGameplayAfterRespawn() throws Exception {
        var core=new Core();var world=core.worlds.get(1);
        set(core.owner,"generation",Long.MAX_VALUE);
        set(world,"hp",0);core.advance(1);
        set(world,"hp",1);core.owner.reconcile(core.worlds,core.hash,core.engine,false);
        core.cast(1);
        for(int i=0;i<10;i++) {
            core.owner.reconcile(core.worlds,core.hash,core.engine,false);
            assertEquals(Coverage.UNAVAILABLE,core.capture().coverage());
            assertTrue(world.skillFixedExecution());
            assertEquals(270,core.engine.state(1).cooldowns().get(4));
        }
        core.advance(32);assertFalse(world.skillFixedExecution());
        assertEquals(238,core.engine.state(1).cooldowns().get(4));
    }

    /** Inspeção focalizada para representar estados administrativos sem alterar APIs de gameplay. */
    private static Object get(Object object,String name) throws Exception {
        Field field=object.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(object);
    }
    private static void set(Object object,String name,Object value) throws Exception {
        Field field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.set(object,value);
    }
    private static RpgWorld participantWorld(RpgSessionWorld world,int id) throws Exception {
        return (RpgWorld)get(((java.util.Map<?,?>)get(world,"sessions")).get(id),"world");
    }
}
