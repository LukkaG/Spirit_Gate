package com.projetok.rpg;

import com.projetok.domain.entity.Position;
import com.projetok.domain.movement.CollisionService;
import com.projetok.domain.network.SessionCapacity;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import static org.junit.jupiter.api.Assertions.*;

/** Catélogo completo e sobreposição legal: medições observadas, sem alegação de máximo global. */
class ScaleEventWorkloadTest {
    static Stream<RpgSkillCatalog.Definition> skills(){return RpgSkillCatalog.all().stream();}
    static final class Fixture {
        final Map<Integer,RpgWorld> players=new LinkedHashMap<>();
        final RpgWorld caster,ally;
        final SharedRpgEncounter encounter;
        final RpgSkillEngine engine;
        final ScaleEventStream stream;
        final ScaleEventStream.Consumer consumer;
        final List<ScaleEventStream.Entry> history=new ArrayList<>();
        long peak,windowPeak;
        final ArrayDeque<Long> window=new ArrayDeque<>();
        Fixture(String kit,boolean capture){
            String domain=switch(kit){case "aetheri"->"bow_long";case "spirit"->"darkness_debuff";default->kit;};
            String race=Domains.get(domain).race();
            var space=new CollisionService.Space(960,640,List.of(),List.of());
            var regions=Map.of("forest",space);
            var definitions=new LinkedHashMap<String,String>();
            // Corpos separados, todos próximos o suficiente para exercitar áreas sem mudar catélogo.
            definitions.put("one","slime|forest|185|300");definitions.put("two","slime|forest|225|300");
            definitions.put("three","slime|forest|185|340");definitions.put("four","slime|forest|225|340");
            encounter=SharedRpgEncounter.scaleLaboratory(regions,definitions,SharedRpgEncounter.RewardPolicy.DISABLED,10000,new SessionCapacity(2));
            stream=capture?new ScaleEventStream(new ScaleEventStream.Identity(UUID.randomUUID(),1,1),2):null;
            if(capture)encounter.captureScaleEvents(stream);
            engine=capture?RpgSkillEngine.scaleLaboratory(stream,2):new RpgSkillEngine();
            caster=make("Conjurador",race,space,new Position(140,300),definitions);
            ally=make("Aliado",race,space,new Position(100,300),definitions);
            encounter.join(1,caster);encounter.join(2,ally);players.put(1,caster);players.put(2,ally);
            assertTrue(caster.chooseDomain(domain));assertTrue(ally.chooseDomain(domain));
            if(capture){stream.bind(1,1);stream.bind(2,2);consumer=stream.subscribe(1,1,0);
                assertTrue(engine.bindExecution(new RpgSkillEngine.ExecutionBinding(stream.identity().authority(),1,1,caster)));}
            else consumer=null;
        }
        static RpgWorld make(String name,String race,CollisionService.Space space,Position origin,Map<String,String> definitions){
            var scenes=new RpgSceneSet("forest",Map.of("forest",new RpgSceneSet.Geometry(space,origin)),definitions,Map.of(),Map.of(),Map.of());
            var world=new RpgWorld(CharacterIdentity.create(name,race,"azure"),scenes);
            world.useNetworkFootprint();world.awardExperience(RpgProgression.builtin().threshold(20));return world;
        }
        boolean cast(RpgSkillCatalog.Definition skill){
            var enemy=caster.skillEnemies().stream().min(Comparator.comparingDouble(e->Math.hypot(e.getPosition().x()-caster.skillPosition().x(),e.getPosition().y()-caster.skillPosition().y()))).orElseThrow();
            int target=1_000_000+enemy.getId();long generation=enemy.generation;
            if(skill.targeting()==RpgSkillCatalog.Targeting.ALLY){target=2;generation=0;}
            return engine.cast(1,caster,new RpgSkillEngine.Cast(skill.slot(),target,generation,185,300),players);
        }
        void tick(int tick){caster.tick(0,0);ally.tick(0,0);encounter.step(tick);engine.clock(tick);engine.tick(players);drain();}
        void drain(){if(stream==null)return;
            long before=history.size();
            while(true){var page=stream.page(consumer);assertEquals(ScaleEventStream.Status.READY,page.status());
                if(page.events().isEmpty())break;history.addAll(page.events());stream.receipt(consumer,page.through());}
            long count=history.size()-before;peak=Math.max(peak,count);window.addLast(count);if(window.size()>30)window.removeFirst();
            windowPeak=Math.max(windowPeak,window.stream().mapToLong(Long::longValue).sum());
            for(var terminal:stream.terminalPage(consumer))assertEquals(ScaleEventStream.Receipt.ACCEPTED,stream.terminalReceipt(consumer,terminal.identity(),2));
        }
    }
    @ParameterizedTest @MethodSource("skills")
    void everySkillHasAcceptedRealExecutionAndIdenticalDamageWithCapture(RpgSkillCatalog.Definition skill){
        var captured=new Fixture(skill.kit(),true);var baseline=new Fixture(skill.kit(),false);
        for(var f:List.of(captured,baseline)){
            if(skill.id().equals("light_2"))f.ally.receiveDamage(20);
            if(skill.id().equals("light_3"))f.ally.receiveDamage(10000);
            if(skill.id().equals("wind_5")){
                assertTrue(f.cast(RpgSkillCatalog.get("wind_4")));
                for(int tick=1;tick<=5;tick++)f.tick(tick);
            }
            assertTrue(f.cast(skill),skill.id());f.drain();
        }
        int start=skill.id().equals("wind_5")?6:1;
        for(int tick=start;tick<start+150;tick++){
            captured.tick(tick);baseline.tick(tick);
            assertEquals(baseline.caster.networkState().hp(),captured.caster.networkState().hp(),skill.id());
            assertEquals(baseline.ally.networkState().hp(),captured.ally.networkState().hp(),skill.id());
            assertEquals(baseline.encounter.enemies(tick),captured.encounter.enemies(tick),skill.id());
        }
        assertEquals(captured.engine.emittedEvents()+captured.encounter.emittedEvents()
                +(skill.id().equals("thunder_5")?2:0),captured.history.size());
        System.out.println("SCALE004 skill="+skill.id()+" cooldown="+skill.cooldownTicks()+" duration="+skill.mechanics().durationTicks()
                +" hits="+skill.mechanics().hits()+" total="+captured.history.size()+" peakTick="+captured.peak+" peak30="+captured.windowPeak);
    }
    @Test void legalOverlapAndBasicSentryPressureUseCooldownsEnergyAndRealEnemyAi(){
        for(String kit:List.of("water","wind","thunder","fire","spirit","aetheri","light","martial")){
            var f=new Fixture(kit,true);int accepted=0;
            for(int tick=1;tick<=600;tick++){
                for(int attempt=0;attempt<3;attempt++){var skill=RpgSkillCatalog.forKit(kit).get((tick+attempt)%5);if(f.cast(skill))accepted++;}
                if(kit.equals("aetheri")){
                    var enemy=f.caster.skillEnemies().get(0);
                    if(f.engine.state(1).sentryShots()>0)f.engine.sentryAttack(1,f.caster,new RpgSkillEngine.Cast(2,1_000_000+enemy.getId(),enemy.generation,185,300),f.players);
                    else f.engine.basicArrow(1,f.caster,f.players);
                }else f.caster.attack();
                f.tick(tick);
            }
            assertTrue(accepted>0);assertFalse(f.stream.promotionBlocked(),kit);
            System.out.println("SCALE004 overlap="+kit+" accepted="+accepted+" total="+f.history.size()+" peakTick="+f.peak+" peak30="+f.windowPeak);
        }
    }
}
