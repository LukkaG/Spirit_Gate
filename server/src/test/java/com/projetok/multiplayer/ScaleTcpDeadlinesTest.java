package com.projetok.multiplayer;

import java.io.*;
import java.net.*;
import java.util.*;
import com.projetok.studio.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/** Prazos reais e socket sem leitura; relógios exatos de reservas/montagem têm testes determinísticos próprios. */
@Timeout(30)
class ScaleTcpDeadlinesTest {
    private record Raw(Socket socket,ScaleProtocol.Contract contract,ScaleProtocol.Destination destination) implements AutoCloseable {public void close()throws IOException{socket.close();}}
    private static Raw admit(int port)throws Exception {
        var socket=new Socket();socket.setReceiveBufferSize(1024);socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(),port),2000);socket.setSoTimeout(12000);
        ScaleProtocol.writeFrame(socket.getOutputStream(),ScaleProtocol.encode(new ScaleProtocol.Control(47,null,null,List.of(9,"Bloqueado","human","none","none")),null));
        byte[] offer=ScaleProtocol.readFrame(socket.getInputStream());var contract=ScaleProtocol.decodeOffer(offer);
        ScaleProtocol.writeFrame(socket.getOutputStream(),ScaleProtocol.encode(new ScaleProtocol.Control(33,contract.identity(),null,List.of(ScaleProtocol.digest(offer))),contract));
        var welcome=ScaleProtocol.decodeControl(ScaleProtocol.readFrame(socket.getInputStream()),contract,null);assertEquals(48,welcome.opcode());return new Raw(socket,contract,welcome.destination());
    }
    @Test void incompleteHelloCannotRenewNegotiationOrStopAnotherParticipant()throws Exception {
        try(var server=ScaleTcpServer.experimentalLoopback(0,ScaleTcpTest.travelContent())){server.start();var applied=new ScaleTcpTest.Applied();
            try(var healthy=ScaleTcpTest.client(server,"Saudavel","human",applied);var socket=new Socket(InetAddress.getLoopbackAddress(),server.port())){
                socket.getOutputStream().write(new byte[]{0,0});ScaleTcpTest.pumpUntil(healthy,null,()->server.connections()==2,1500);long start=System.nanoTime();int before=applied.snapshots;
                ScaleTcpTest.pumpUntil(healthy,null,()->server.connections()==1,3500);assertTrue(System.nanoTime()-start>=1_500_000_000L);assertTrue(applied.snapshots>before+5);assertNull(server.failure());assertEquals(1,server.players());
            }
        }
    }
    @Test void missingContentReadyExpiresAbsoluteBootstrapWhileOtherWorldContinues()throws Exception {
        try(var server=ScaleTcpServer.experimentalLoopback(0,ScaleTcpTest.travelContent())){server.start();var applied=new ScaleTcpTest.Applied();
            try(var healthy=ScaleTcpTest.client(server,"Saudavel","human",applied);var raw=admit(server.port())){
                long start=System.nanoTime();boolean end=false;
                while(!end){var c=ScaleProtocol.decodeControl(ScaleProtocol.readFrame(raw.socket.getInputStream()),raw.contract,raw.destination);assertEquals(50,c.opcode());end=((Number)c.fields().get(0)).intValue()==2;}
                ScaleTcpTest.pumpUntil(healthy,null,()->server.players()==1,12000);assertTrue(System.nanoTime()-start>=9_000_000_000L);assertTrue(((Number)server.metrics().snapshot().get("bootstrapTimeouts")).longValue()>=1);assertNull(server.failure());
            }
        }
    }
    @Test void actuallyBlockedSocketWriterIsClosedAtCandidateFiveSecondsOutsideOwner()throws Exception {
        var base=ScaleTcpTest.travelContent();var maps=new TreeMap<>(base.bundle().maps());var metadata=new TreeMap<String,String>();for(int i=0;i<120;i++)metadata.put("padding"+i,"x".repeat(4096));maps.put("forest",maps.get("forest").withMetadata(metadata));
        var content=LiveRevision.prepare(0,"forest",maps,ScaleTcpTest.EMPTY);assertTrue(WorldContent.encode(content).length>400_000);
        try(var server=ScaleTcpServer.experimentalLoopback(0,content)){server.start();var applied=new ScaleTcpTest.Applied();
            try(var healthy=ScaleTcpTest.client(server,"Saudavel","human",applied);var raw=admit(server.port())){
                long start=System.nanoTime();int before=applied.snapshots;ScaleTcpTest.pumpUntil(healthy,null,()->server.players()==1,7500);
                assertTrue(System.nanoTime()-start>=4_500_000_000L);assertTrue(applied.snapshots>before+10);assertTrue(((Number)server.metrics().snapshot().get("writeTimeouts")).longValue()>=1);assertNull(server.failure());
            }
        }
    }
    @Test void revisionOneReceivesExplicitIncompatibleRefusalWithoutDowngrade()throws Exception {
        try(var server=ScaleTcpServer.experimentalLoopback(0,ScaleTcpTest.travelContent())){server.start();var applied=new ScaleTcpTest.Applied();
            try(var healthy=ScaleTcpTest.client(server,"Saudavel","human",applied);var socket=new Socket(InetAddress.getLoopbackAddress(),server.port())){
                socket.setSoTimeout(2500);byte[] hello=ScaleProtocol.encode(new ScaleProtocol.Control(47,null,null,List.of(9,"Antigo","human","none","none")),null);hello[5]=1;ScaleProtocol.writeFrame(socket.getOutputStream(),hello);
                var refused=ScaleProtocol.decodeControl(ScaleProtocol.readFrame(socket.getInputStream()),null,null);assertEquals(34,refused.opcode());assertEquals(1,refused.fields().get(0));assertArrayEquals(new byte[32],(byte[])refused.fields().get(1));
                healthy.pump();assertEquals(1,server.players());assertNull(server.failure());
            }
        }
    }
    @Test void prematureReadyAndActiveCannotBootstrapBeforeContentWasWritten()throws Exception {
        var base=ScaleTcpTest.travelContent();var maps=new TreeMap<>(base.bundle().maps());var metadata=new TreeMap<String,String>();for(int i=0;i<120;i++)metadata.put("padding"+i,"x".repeat(4096));maps.put("forest",maps.get("forest").withMetadata(metadata));
        var content=LiveRevision.prepare(0,"forest",maps,ScaleTcpTest.EMPTY);
        try(var server=ScaleTcpServer.experimentalLoopback(0,content)){server.start();try(var raw=admit(server.port())){
            var begin=ScaleProtocol.decodeControl(ScaleProtocol.readFrame(raw.socket.getInputStream()),raw.contract,raw.destination);assertEquals(0,begin.fields().get(0));
            int total=((Number)begin.fields().get(3)).intValue();assertTrue(total>400_000);
            for(int kind:List.of(3,5))ScaleProtocol.writeFrame(raw.socket.getOutputStream(),ScaleProtocol.encode(new ScaleProtocol.Control(50,raw.contract.identity(),raw.destination,List.of(kind,1L,raw.contract.hash(),kind==3?total:0,new byte[0])),raw.contract));
            long before=server.metrics().count("owner"),until=System.nanoTime()+2_000_000_000L;
            while(server.metrics().count("owner")<before+15&&System.nanoTime()<until)java.util.concurrent.locks.LockSupport.parkNanos(1_000_000L);
            assertTrue(server.metrics().count("owner")>=before+15);assertEquals(0,server.metrics().count("capture"),"Não publicar G/K/P antes de END e ACTIVATE realmente escritos");assertNull(server.failure());
        }}
    }
}
