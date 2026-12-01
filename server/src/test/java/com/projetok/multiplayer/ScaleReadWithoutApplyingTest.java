package com.projetok.multiplayer;

import com.projetok.studio.WorldContent;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/** Prova TCP do perfil R opt-in sem confundir leitura física com aplicação/recibo. */
@Timeout(15)
class ScaleReadWithoutApplyingTest {
    @Test void readsFramesWhileFreezingApplicationAndPreservingHealthyPeer()throws Exception {
        try(var server=ScaleTcpServer.experimentalLoopback(0,WorldContent.baseline())){
            server.start();var paused=new ScaleTcpTest.Applied();var healthy=new ScaleTcpTest.Applied();
            try(var r=ScaleTcpTest.client(server,"Leitura sem aplicar","aetheri",paused);
                    var n=ScaleTcpTest.client(server,"Saudável","aetheri",healthy)){
                int oldSnapshots=paused.snapshots,oldEvents=paused.events.size(),healthySnapshots=healthy.snapshots;
                long beforeBytes=r.bytesRead();r.readWithoutApplying();
                n.request(45,1L,4,"bow_long");n.request(46,2L,5,0,0L,0f,0f);
                n.request(46,3L,3,0,0L,220f,300f);
                long timeout=System.nanoTime()+3_000_000_000L;
                while((healthy.events.isEmpty()||healthy.snapshots<=healthySnapshots||r.bytesRead()<=beforeBytes)&&System.nanoTime()<timeout){
                    r.poll();n.poll();
                }
                assertTrue(r.bytesRead()>beforeBytes,"R deve ler frames reais");
                assertEquals(oldSnapshots,paused.snapshots,"R não deve aplicar novos cortes");
                assertEquals(oldEvents,paused.events.size(),"R não deve aplicar páginas");
                assertTrue(healthy.snapshots>healthySnapshots);assertFalse(healthy.events.isEmpty());
                assertEquals(2,server.players());assertNull(server.failure());
                assertTrue(((Number)server.metrics().snapshot().get("backlogGlobalSequences")).longValue()>0,
                        "Leitura sem recibo não pode quitar a dívida do servidor");
            }
        }
    }
}
