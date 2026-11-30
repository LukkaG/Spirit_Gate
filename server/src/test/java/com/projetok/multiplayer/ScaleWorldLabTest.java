package com.projetok.multiplayer;

import com.projetok.domain.entity.GameEntity;
import com.projetok.domain.entity.Position;
import com.projetok.domain.movement.CollisionService;
import com.projetok.domain.movement.RpgSessionGeometry;
import com.projetok.domain.network.SessionCapacity;
import java.net.InetAddress;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

/** Mundo real e mapa sintético existente, sem TCP ampliado, codec novo ou save. */
class ScaleWorldLabTest {
    static RpgSessionWorld world(int capacity){
        var profiles=IntStream.range(0,capacity).mapToObj(i->i%2==0?"reaper":"human").toList();
        return RpgSessionWorld.scaleLaboratory(new SessionCapacity(capacity),profiles,20);
    }
    static RpgSessionWorld.LaboratoryParticipant participant(RpgSessionWorld world,int id){
        return world.observeLaboratory().participants().stream().filter(p->p.id()==id).findFirst().orElseThrow();
    }

    @ParameterizedTest @ValueSource(ints={2,5,10,20,30,50})
    void deterministicSpawnAdmissionMovementAndReentryPreserveEveryOtherParticipant(int capacity){
        var world=world(capacity);var repeat=world(capacity);
        for(int id=1;id<=capacity;id++){
            assertTrue(world.joinLaboratory(id,"Jogador "+id),"Capacidade interna "+capacity+", posição "+id);
            assertTrue(repeat.joinLaboratory(id,"Jogador "+id));
        }
        assertFalse(world.joinLaboratory(capacity+1,"Excesso"));
        var before=world.observeLaboratory();assertEquals(capacity,before.participants().size());
        assertEquals(capacity,before.participants().stream().map(p->p.state().identity().id()).distinct().count());
        assertEquals(capacity,before.participants().stream().map(RpgSessionWorld.LaboratoryParticipant::seat).distinct().count());
        for(var p:before.participants()){
            var other=participant(repeat,p.id());assertEquals(p.state().x(),other.state().x());assertEquals(p.state().y(),other.state().y());
            assertEquals(p.seat()%2==0?"reaper":"human",p.state().identity().race());
            assertTrue(world.accept(p.id(),new Protocol.Intent(1,Protocol.Action.MOVE,1,0)));
        }
        world.step();var moved=world.observeLaboratory();
        assertTrue(moved.participants().stream().anyMatch(p->p.state().x()!=participant(repeat,p.id()).state().x()));
        assertNoOverlap(moved);
        var removed=participant(world,1);var survivors=world.observeLaboratory().participants().stream().filter(p->p.id()!=1).toList();
        world.leave(1);world.leave(1);assertFalse(world.joinLaboratory(1,"ID antigo"));
        assertFalse(world.accept(1,new Protocol.Intent(2,Protocol.Action.MOVE,-1,0)));
        assertTrue(world.joinLaboratory(capacity+1,"Reposicao"));
        var replacement=participant(world,capacity+1);assertEquals(removed.seat(),replacement.seat());
        assertNotEquals(removed.state().identity().id(),replacement.state().identity().id());assertTrue(replacement.generation()>removed.generation());
        for(var p:survivors)assertEquals(p,participant(world,p.id()));
        assertEquals(capacity,world.observeLaboratory().participants().size());
        assertThrows(IllegalStateException.class,world::snapshot);
        assertThrows(IllegalArgumentException.class,()->new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,world));
        for(var p:List.copyOf(world.observeLaboratory().participants()))world.leave(p.id());
        assertTrue(world.observeLaboratory().participants().isEmpty());
        assertEquals(capacity,repeat.observeLaboratory().participants().size());
    }

    private static void assertNoOverlap(RpgSessionWorld.LaboratoryObservation observation){
        var people=observation.participants();
        for(int i=0;i<people.size();i++)for(int j=i+1;j<people.size();j++){
            var a=people.get(i).state();var b=people.get(j).state();
            assertTrue(Math.abs(a.x()-b.x())>=24-.001||Math.abs(a.y()-b.y())>=24-.001,
                    "Corpos de participantes não podem se sobrepor");
        }
    }

    @Test void spawnSearchIsBoundedUniqueAndRefusesBlockedMapWithoutMovingOccupants(){
        var origin=new Position(140,300);var candidates=ScaleSpawnSearch.candidates(origin);
        assertEquals(256,candidates.size());assertEquals(256,candidates.stream().distinct().count());
        assertEquals(List.of(new Position(140,300),new Position(180,300),new Position(100,300),
                new Position(220,300),new Position(60,300)),candidates.subList(0,5));
        var probe=new GameEntity(1,"Teste",origin){};
        var occupied=new GameEntity(2,"Ocupante",origin){};
        var space=new CollisionService.Space(960,640,RpgSessionGeometry.raw().obstacles(),
                List.of(CollisionService.Body.block(occupied,12)));
        var next=ScaleSpawnSearch.find(probe,origin,12,space);assertNotNull(next);assertNotEquals(origin,next);
        assertEquals(origin,occupied.getPosition());
        var blocked=new CollisionService.Space(960,640,List.of(new CollisionService.Obstacle(0,0,960,640)),List.of());
        assertNull(ScaleSpawnSearch.find(probe,origin,12,blocked));assertEquals(origin,probe.getPosition());
    }

    @Test void alliedTargetNeverBecomesEnemyAndLeavingTargetIsCleared(){
        var world=world(5);for(int i=1;i<=5;i++)assertTrue(world.joinLaboratory(i,"Jogador "+i));
        assertTrue(world.gameplay(1,new GameplayProtocol.Request(1,GameplayProtocol.Operation.SELECT_TARGET,"ally_5")));
        assertEquals(5,participant(world,1).allyTarget());
        int hp=participant(world,5).state().hp();
        assertFalse(world.accept(1,new Protocol.Intent(2,Protocol.Action.ATTACK,0,0)));
        assertEquals(hp,participant(world,5).state().hp());
        world.leave(5);world.step();assertEquals(0,participant(world,1).allyTarget());
    }

    @ParameterizedTest @ValueSource(ints={2,5,10,20,30,50})
    void legalSimultaneousVolleyExposesInsufficientCandidateEventBudget(int capacity){
        var world=RpgSessionWorld.scaleLaboratory(new SessionCapacity(capacity),
                java.util.Collections.nCopies(capacity,"aetheri"),20);
        for(int id=1;id<=capacity;id++){
            assertTrue(world.joinLaboratory(id,"Arqueiro "+id));
            assertTrue(world.gameplay(id,new GameplayProtocol.Request(1,GameplayProtocol.Operation.CHOOSE_DOMAIN,"bow_long")));
            assertTrue(world.skill(id,new SkillProtocol.Request(2,5,0,0,0,0)));
        }
        var observed=world.observeLaboratory();
        assertEquals(7L*capacity,observed.skillEventsEmitted());
        int candidate=16+2*capacity;
        boolean fits=observed.skillEventsEmitted()<=candidate;
        assertEquals(capacity==2,fits,"Este workload impede promover os candidatos C>=5");
        System.out.println("SCALE003 capacity="+capacity+" acceptedVolleys="+capacity
                +" emittedK="+observed.skillEventsEmitted()+" candidateK="+candidate+" fits="+fits);
    }
}
