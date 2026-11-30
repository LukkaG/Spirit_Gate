package com.projetok.multiplayer;

import java.net.InetAddress;
import java.net.Socket;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

/** Proof é chamado depois de lease.admit e antes de admitFuture/Welcome/publish. */
@Timeout(10)
class ScaleLeasePublicationTest {
    private static final class World implements SessionSimulation {
        final CountDownLatch afterAdmit=new CountDownLatch(1),release=new CountDownLatch(1),left=new CountDownLatch(1);
        volatile int actors;volatile Thread joinedBy,leftBy;
        public boolean supportsPresentationProtocol(){return true;}
        public boolean join(int id,String name){actors++;joinedBy=Thread.currentThread();return true;}
        public boolean join(int id,SessionCharacterSelection selection,int application){return join(id,selection.name());}
        public PresentationProtocol.Proof presentationProofFor(int id,int hz){
            afterAdmit.countDown();boolean interrupted=false;
            for(;;)try{if(!release.await(5,TimeUnit.SECONDS))throw new IllegalStateException("Barreira não liberada");break;}
            catch(InterruptedException stopped){interrupted=true;}
            if(interrupted)Thread.currentThread().interrupt();
            return new PresentationProtocol.Proof(new UUID(1,2),1,hz);
        }
        public void leave(int id){actors=0;leftBy=Thread.currentThread();left.countDown();}
        public boolean accept(int id,Protocol.Intent intent){return false;}
        public void step(){}
        public Protocol.State snapshot(){return new Protocol.State(0,List.of());}
    }

    @Test void closeAfterLeaseAdmissionBeforePublicationReleasesActorOnSameOwner()throws Exception{
        var world=new World();
        try(var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,world)){
            server.start();
            try(var socket=new Socket(InetAddress.getLoopbackAddress(),server.port())){
                socket.setSoTimeout(2000);
                Protocol.write(socket.getOutputStream(),new Protocol.Hello(8,"Corrida"));
                Protocol.write(socket.getOutputStream(),new Protocol.CharacterCreate("human","none","none"));
                try{
                    assertTrue(world.afterAdmit.await(2,TimeUnit.SECONDS));assertEquals(1,world.actors);
                    assertEquals(1,server.connections());assertEquals(0,server.players());
                    server.close();server.close();assertEquals(0,server.connections());
                }finally{world.release.countDown();}
                assertTrue(world.left.await(2,TimeUnit.SECONDS));
                assertEquals(0,world.actors);assertSame(world.joinedBy,world.leftBy);
                assertEquals(0,server.players());assertEquals(-1,socket.getInputStream().read());
                assertNull(server.failure());
            }
        }
    }
}
