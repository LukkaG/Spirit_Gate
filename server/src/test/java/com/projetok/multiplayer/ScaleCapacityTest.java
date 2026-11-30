package com.projetok.multiplayer;

import com.projetok.domain.network.SessionCapacity;
import com.projetok.rpg.SharedRpgEncounter;
import java.net.InetAddress;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

/** Fundação interna: configuração ampla nunca autoriza terceiro participante. */
@Timeout(10)
class ScaleCapacityTest {
    @Test void validatesConfigurationBeforeStartup() {
        for(int value:new int[]{Integer.MIN_VALUE,-1,0,1,51,Integer.MAX_VALUE})
            assertThrows(IllegalArgumentException.class,()->new SessionCapacity(value));
        for(int value=2;value<=50;value++) {
            var capacity=new SessionCapacity(value);
            assertEquals(2,capacity.admittedPlayers());
            assertEquals(2,capacity.connectionReservations());
        }
        assertEquals(new SessionCapacity(2),new CoopWorld().capacity());
        assertEquals(SessionCapacity.DEFAULT,new RpgSessionWorld().capacity());
    }

    @Test void invalidStartupOptionCannotReachListener() {
        for(String value:new String[]{"1","51","invalid"})
            assertThrows(IllegalArgumentException.class,()->LocalSimulationServer.main(new String[]{"--capacity",value}));
        assertThrows(IllegalArgumentException.class,()->LocalSimulationServer.main(new String[]{"--capacity"}));
    }

    @Test void closedNegotiationCannotBecomeAdmittedOrReleaseTwice() throws Exception {
        var reservations=new ConnectionReservations(new SessionCapacity(50));
        var first=reservations.acquire();var second=reservations.acquire();
        assertNotNull(first);assertNotNull(second);assertNull(reservations.acquire());
        var closed=new CountDownLatch(1);
        var closer=new Thread(()->{first.close();first.close();closed.countDown();});
        closer.start();
        assertTrue(closed.await(2,TimeUnit.SECONDS));closer.join(2000);
        assertFalse(first.admit());
        try(var replacement=reservations.acquire()) {
            assertNotNull(replacement);assertNull(reservations.acquire());
            assertTrue(replacement.admit());assertFalse(replacement.admit());
        }
        second.close();second.close();
        try(var a=reservations.acquire();var b=reservations.acquire()) {
            assertNotNull(a);assertNotNull(b);assertNull(reservations.acquire());
        }
    }

    @Test void reservationsAreIsolatedBetweenServers() {
        var a=new ConnectionReservations(SessionCapacity.DEFAULT);
        var b=new ConnectionReservations(new SessionCapacity(30));
        try(var a1=a.acquire();var a2=a.acquire();var b1=b.acquire();var b2=b.acquire()) {
            assertNotNull(a1);assertNotNull(a2);assertNotNull(b1);assertNotNull(b2);
            assertNull(a.acquire());assertNull(b.acquire());
        }
    }

    @Test void plannedFiftyPreservesTwoSeatsRaceAndStaleSessionIsolation() {
        var capacity=new SessionCapacity(50);
        var world=new RpgSessionWorld(List.of("reaper","human"),null,true,1,
                SharedRpgEncounter.RewardPolicy.DISABLED,false,capacity);
        assertTrue(world.join(1,"Primeiro"));assertTrue(world.join(2,"Segundo"));
        assertFalse(world.join(3,"Terceiro"));
        var survivor=world.snapshot().actors().stream().filter(a->a.id()==2).findFirst().orElseThrow();
        assertEquals("human",world.race(2));assertEquals("reaper",world.race(1));
        world.leave(1);world.leave(1);
        assertTrue(world.join(3,"Reposicao"));assertEquals("reaper",world.race(3));
        assertEquals(survivor,world.snapshot().actors().stream().filter(a->a.id()==2).findFirst().orElseThrow());
        assertFalse(world.accept(1,new Protocol.Intent(1,Protocol.Action.MOVE,1,0)));
        assertFalse(world.join(4,"Quarto"));
        world.leave(2);assertTrue(world.join(4,"Novo Segundo"));assertEquals("human",world.race(4));
        assertFalse(world.join(5,"Quinto"));
        var isolated=new RpgSessionWorld();assertTrue(isolated.join(1,"Outro Mundo"));
        assertEquals(1,isolated.snapshot().actors().size());
    }

    @Test void coopKeepsTwoEvenWhenPlanningThirty() {
        var world=new CoopWorld(new SessionCapacity(30));
        assertTrue(world.join(1,"Primeiro"));assertTrue(world.join(2,"Dois"));assertFalse(world.join(3,"Tres"));
        world.leave(1);assertTrue(world.join(3,"Tres"));assertFalse(world.join(4,"Quatro"));
    }

    @Test void encounterAndItsForkKeepAdmissionGuardAndReleaseDepartedParticipant() {
        var geometry=com.projetok.domain.movement.RpgSessionGeometry.raw();
        var regions=java.util.Map.of("forest",geometry);
        var definitions=java.util.Map.of("coop_slime","slime|forest|220|300");
        var scenes=new com.projetok.rpg.RpgSceneSet("forest",java.util.Map.of("forest",
                new com.projetok.rpg.RpgSceneSet.Geometry(geometry,new com.projetok.domain.entity.Position(140,300))),
                java.util.Map.of(),java.util.Map.of(),java.util.Map.of(),java.util.Map.of());
        var original=new SharedRpgEncounter(regions,definitions,SharedRpgEncounter.RewardPolicy.DISABLED,1,new SessionCapacity(50));
        for(var encounter:List.of(original,original.fork(regions,definitions))) {
            var a=syntheticWorld(scenes);var b=syntheticWorld(scenes);
            var c=syntheticWorld(scenes);
            encounter.join(1,a);encounter.join(2,b);
            assertThrows(IllegalArgumentException.class,()->encounter.join(3,c));
            encounter.leave(a);encounter.leave(a);encounter.join(3,c);
            assertThrows(IllegalArgumentException.class,()->encounter.join(4,syntheticWorld(scenes)));
        }
    }

    /** Encontros aceitam exclusivamente mundos sintéticos, sem restaurar saves. */
    private static com.projetok.rpg.RpgWorld syntheticWorld(com.projetok.rpg.RpgSceneSet scenes) {
        return new com.projetok.rpg.RpgWorld(com.projetok.rpg.CharacterIdentity.create("Sintetico","reaper","azure"),scenes);
    }
}
