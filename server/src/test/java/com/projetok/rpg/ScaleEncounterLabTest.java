package com.projetok.rpg;

import com.projetok.domain.entity.Position;
import com.projetok.domain.movement.CollisionService;
import com.projetok.domain.network.SessionCapacity;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

/** Encontros C em memória; mortes e impactos usam o motor autoritativo existente. */
class ScaleEncounterLabTest {
    @ParameterizedTest @ValueSource(ints={2,5,10,20,30,50})
    void multiParticipantLightningDeathTargetGenerationAndForkKeepGameplayRules(int capacity){
        var space=new CollisionService.Space(960,640,List.of(),List.of());
        var regions=Map.of("forest",space);
        var definitions=Map.of("target","slime|forest|185|300");
        var encounter=SharedRpgEncounter.scaleLaboratory(regions,definitions,SharedRpgEncounter.RewardPolicy.DISABLED,10000,new SessionCapacity(capacity));
        var players=new LinkedHashMap<Integer,RpgWorld>();
        for(int id=1;id<=capacity;id++){
            var origin=id==1?new Position(140,300):new Position(400+(id%10)*40,40+(id/10)*40);
            var scenes=new RpgSceneSet("forest",Map.of("forest",new RpgSceneSet.Geometry(space,origin)),definitions,Map.of(),Map.of(),Map.of());
            var world=new RpgWorld(CharacterIdentity.create("Jogador "+id,"reaper","azure"),scenes);
            world.useNetworkFootprint();world.awardExperience(RpgProgression.builtin().threshold(20));
            assertTrue(world.chooseDomain("thunder"));encounter.join(id,world);players.put(id,world);
        }
        var caster=players.get(1);var enemy=caster.skillEnemies().get(0);
        var original=caster.networkState();var origin=caster.skillPosition();var engine=new RpgSkillEngine();
        assertTrue(engine.cast(1,caster,new RpgSkillEngine.Cast(5,0,0,0,0),players));
        int enemyHp=enemy.hp;
        for(int tick=1;tick<=31;tick++){
            caster.receiveDamage(10);assertEquals(original.hp(),caster.networkState().hp());
            for(var w:players.values())w.tick(0,0);encounter.step(tick);engine.clock(tick);engine.tick(players);
            assertEquals(origin,caster.skillPosition());assertEquals(enemyHp,enemy.hp);
        }
        for(var w:players.values())w.tick(0,0);encounter.step(32);engine.clock(32);engine.tick(players);
        assertFalse(caster.skillFixedExecution());assertEquals(origin,caster.skillPosition());
        assertEquals(original.identity(),caster.networkState().identity());
        assertEquals(4,encounter.events().stream().filter(e->e.kind().equals("HIT")&&e.player()==1).count());
        assertTrue(enemy.hp<enemyHp);
        int afterTerminal=caster.networkState().hp();
        caster.receiveDamage(1);assertEquals(afterTerminal-1,caster.networkState().hp());
        var target=caster.combatTarget(enemy.getId());assertNotNull(target);assertEquals(enemy.generation,target.generation());
        var victim=players.get(capacity);victim.receiveDamage(10000);assertEquals(0,victim.networkState().hp());
        engine.clock(33);engine.tick(players);assertFalse(engine.cast(capacity,victim,new RpgSkillEngine.Cast(5,0,0,0,0),players));
        int casterHp=caster.networkState().hp();encounter.leave(victim);players.remove(capacity);engine.remove(capacity);
        assertEquals(casterHp,caster.networkState().hp());
        var next=encounter.fork(regions,definitions);
        for(int id=1;id<=capacity;id++){
            var scenes=new RpgSceneSet("forest",Map.of("forest",new RpgSceneSet.Geometry(space,new Position(140,300))),definitions,Map.of(),Map.of(),Map.of());
            next.join(100+id,new RpgWorld(CharacterIdentity.create("Novo "+id,"human","azure"),scenes));
        }
        assertThrows(IllegalArgumentException.class,()->next.join(999,caster));
    }
}
