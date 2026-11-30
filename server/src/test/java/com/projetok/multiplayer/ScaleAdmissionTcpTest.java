package com.projetok.multiplayer;

import com.projetok.domain.network.SessionCapacity;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

/** Clientes headless com codecs reais; nenhum LocalClient, Swing ou save. */
@Timeout(12)
class ScaleAdmissionTcpTest {
    /** Backend propositalmente sem limite próprio: o transporte deve impedir o terceiro. */
    private static final class World implements SessionSimulation {
        private final Map<Integer,Protocol.Actor> actors=new TreeMap<>();
        private final boolean reject;
        private final CountDownLatch joining,proceed,left=new CountDownLatch(1);
        private long tick;
        World(boolean reject,CountDownLatch joining,CountDownLatch proceed) {
            this.reject=reject;this.joining=joining;this.proceed=proceed;
        }
        public SessionCapacity capacity(){return new SessionCapacity(50);}
        public boolean join(int id,String name) {
            if(joining!=null) {
                joining.countDown();boolean interrupted=false;
                for(;;)try{if(!proceed.await(5,TimeUnit.SECONDS))return false;break;}
                catch(InterruptedException stopped){interrupted=true;}
                if(interrupted)Thread.currentThread().interrupt();
            }
            if(reject)return false;
            actors.put(id,new Protocol.Actor(id,name,140,300,100,100,100,0,false));return true;
        }
        public void leave(int id){actors.remove(id);left.countDown();}
        public boolean accept(int id,Protocol.Intent intent){return actors.containsKey(id);}
        public void step(){tick++;}
        public Protocol.State snapshot(){return new Protocol.State(tick,new ArrayList<>(actors.values()));}
    }

    @Test void thirdSocketIsRefusedAndDepartureAllowsFreshIdentity() throws Exception {
        var world=new World(false,null,null);
        try(var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,world)) {
            server.start();
            try(var a=connect(server);var b=connect(server)) {
                int old=hello(a,"Primeiro");int survivor=hello(b,"Segundo");
                await(()->server.players()==2);
                try(var rejected=connect(server)) {
                    assertEquals(-1,rejected.getInputStream().read());
                }
                assertEquals(2,server.connections());
                Protocol.write(a.getOutputStream(),new Protocol.Bye());
                await(()->server.connections()==1&&server.snapshot().actors().size()==1);
                try(var next=connect(server)) {
                    int fresh=hello(next,"Reposicao");assertNotEquals(old,fresh);assertNotEquals(survivor,fresh);
                    await(()->server.snapshot().actors().size()==2);
                    assertTrue(server.snapshot().actors().stream().noneMatch(v->v.id()==old));
                    assertTrue(server.snapshot().actors().stream().anyMatch(v->v.id()==survivor));
                }
                assertNull(server.failure());
            }
            server.close();assertEquals(0,server.connections());assertEquals(0,server.players());
        }
    }

    @Test void rejectedJoinAndMalformedHelloReturnBothReservations() throws Exception {
        try(var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,new World(true,null,null))) {
            server.start();
            for(int i=0;i<4;i++) {
                try(var rejected=connect(server)) {
                    Protocol.write(rejected.getOutputStream(),new Protocol.Hello(1,"Recusado"));
                    assertInstanceOf(Protocol.Error.class,Protocol.read(rejected.getInputStream()));
                }
                await(()->server.connections()==0);
            }
            try(var malformed=connect(server)) {
                Protocol.write(malformed.getOutputStream(),new Protocol.Bye());
                assertInstanceOf(Protocol.Error.class,Protocol.read(malformed.getInputStream()));
            }
            await(()->server.connections()==0);
            assertTrue(server.snapshot().actors().isEmpty());assertNull(server.failure());
        }
    }

    @Test void shutdownDuringJoinRollsBackActorOnOwnerAndCannotPublishPeer() throws Exception {
        var joining=new CountDownLatch(1);var proceed=new CountDownLatch(1);
        var world=new World(false,joining,proceed);
        try(var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,world)) {
            server.start();
            try(var socket=connect(server)) {
                Protocol.write(socket.getOutputStream(),new Protocol.Hello(1,"Interrompido"));
                try {
                    assertTrue(joining.await(2,TimeUnit.SECONDS));
                    server.close();assertEquals(0,server.connections());assertEquals(0,server.players());
                } finally {proceed.countDown();}
                assertTrue(world.left.await(2,TimeUnit.SECONDS));
                assertTrue(world.snapshot().actors().isEmpty());assertEquals(0,server.players());
                assertEquals(-1,socket.getInputStream().read());
            }
        }
    }

    private static Socket connect(LocalSimulationServer server) throws IOException {
        var socket=new Socket(InetAddress.getLoopbackAddress(),server.port());socket.setSoTimeout(3000);return socket;
    }
    private static int hello(Socket socket,String name) throws IOException {
        Protocol.write(socket.getOutputStream(),new Protocol.Hello(1,name));
        return assertInstanceOf(Protocol.Welcome.class,Protocol.read(socket.getInputStream())).id();
    }
    /** Espera estado observável; o prazo é proteção e não determina a ordem da corrida. */
    private static void await(BooleanSupplier condition) throws Exception {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
        while(!condition.getAsBoolean()&&System.nanoTime()<deadline)Thread.sleep(5);
        assertTrue(condition.getAsBoolean());
    }
}
