package com.projetok.multiplayer;

import java.io.ByteArrayOutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Regressão do perfil N: cortes completos em uma única rajada usam o reader real do harness. */
class PresentationCalibrationAckTest {
    /** G/K/P vazio válido dispensa engine e relógios de parede para montar a rajada. */
    private static PresentationSnapshot snapshot(long cut) {
        String hash="a".repeat(64);
        var combat=new Protocol.CombatState(new Protocol.SessionState(new Protocol.State(cut,List.of()),List.of()),List.of());
        return new PresentationSnapshot(new UUID(1,2),1,cut,cut,0,hash,"forest",false,
                PresentationSnapshot.Coverage.FULL,PresentationSnapshot.Reason.NONE,
                new GameplayProtocol.State(hash,combat,new GameplayProtocol.Sheet(Map.of(),Map.of())),
                new SkillProtocol.State(hash,cut,List.of(),List.of(0,0,0,0,0),0,false),List.of(),List.of(),List.of());
    }

    @Test void everyAppliedEligibleCutIsAcknowledgedInTheSameReadBurst() throws Exception {
        try(var listener=new ServerSocket(0,1,InetAddress.getLoopbackAddress());
            var source=new Socket(InetAddress.getLoopbackAddress(),listener.getLocalPort());
            var destination=listener.accept();var peer=new PresentationCalibration.Peer(destination)) {
            source.setTcpNoDelay(true);source.setSoTimeout(2000);
            var burst=new ByteArrayOutputStream();
            for(int cut=1;cut<=2;cut++)for(var part:PresentationCutCodec.encode(snapshot(cut),cut==1,true))Protocol.write(burst,part);
            source.getOutputStream().write(burst.toByteArray());source.getOutputStream().flush();
            assertEquals(1,((PresentationProtocol.Ack)Protocol.read(source.getInputStream())).cut());
            assertEquals(2,((PresentationProtocol.Ack)Protocol.read(source.getInputStream())).cut());
            synchronized(peer){assertEquals(2,peer.eligibleCuts);assertEquals(2,peer.acksSent);}
            assertNull(peer.failure.get());
        }
    }
}
