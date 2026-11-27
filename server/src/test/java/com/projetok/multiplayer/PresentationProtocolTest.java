package com.projetok.multiplayer;

import com.projetok.domain.entity.Position;
import com.projetok.rpg.RpgSkillEngine;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import static com.projetok.multiplayer.PresentationProtocol.*;
import static org.junit.jupiter.api.Assertions.*;

/** Contrato B1.3: limites wire, roundtrip, corte inteiro e recusa de dados/negociação incompletos. */
class PresentationProtocolTest {
    private static final UUID AUTHORITY=new UUID(11,19);
    private static final String HASH="a".repeat(64);

    /** G/K reais no formato público; idade da execução deliberadamente difere do tick global. */
    private static PresentationSnapshot snapshot(int seed) {
        long tick=100+seed;float x=140+seed%50,y=300+seed%25;
        var actor=new Protocol.Actor(1,seed%2==0?"Raio":"Viajante á",x,y,100,100,600,0,false);
        var state=new Protocol.State(tick,List.of(actor));
        var combat=new Protocol.CombatState(new Protocol.SessionState(state,List.of(new Protocol.Appearance(1,"reaper","none","none"))),List.of());
        var sheet=new GameplayProtocol.Sheet(Map.of("0:crystal",1+seed%99),Map.of());
        var gameplay=new GameplayProtocol.State(HASH,combat,sheet);
        var events=List.of(new SkillProtocol.Event(1,tick,1,"water_1",x,y,200,300),
                new SkillProtocol.Event(2,tick,1,"thunder_5",x,y,x+1,y));
        var skills=new SkillProtocol.State(HASH,tick,events,List.of(0,0,0,0,270),0,false);
        var identity=new RpgSkillEngine.ExecutionIdentity(AUTHORITY,1,2,1+seed);
        var execution=new RpgSkillEngine.ExecutionTransition(identity,RpgSkillEngine.ExecutionPhase.ATIVA,
                "forest","thunder",new Position(x,y),0,32,seed%32,1,RpgSkillEngine.ExecutionReason.NONE);
        return new PresentationSnapshot(AUTHORITY,1,1+seed,tick,1,HASH,"forest",false,
                PresentationSnapshot.Coverage.FULL,PresentationSnapshot.Reason.NONE,gameplay,skills,
                List.of(new PresentationSnapshot.Participant(1,2)),
                List.of(new PresentationSnapshot.OrderedTransition(execution,1)),List.of());
    }
    private static byte[] wire(Protocol.Message message)throws IOException {
        var out=new ByteArrayOutputStream();Protocol.write(out,message);return out.toByteArray();
    }
    private static Part roundtrip(Part part)throws IOException {
        var read=(Part)Protocol.read(new ByteArrayInputStream(wire(part)));
        assertEquals(part.header(),read.header());assertEquals(part.section(),read.section());
        assertEquals(part.index(),read.index());assertEquals(part.count(),read.count());
        assertEquals(part.total(),read.total());assertArrayEquals(part.payload(),read.payload());return read;
    }
    private static PresentationCutCodec.Decoded decode(List<Part> parts)throws IOException {
        var assembly=new PresentationCutCodec.Assembly();PresentationCutCodec.Decoded result=null;
        for(var part:parts){var next=assembly.offer(roundtrip(part),100);if(next!=null){assertNull(result);result=next;}}
        return Objects.requireNonNull(result);
    }

    @Test void proofAckRefusalHaveExactApprovedBytesAndRoundtrip()throws Exception {
        var messages=List.of(new Proof(AUTHORITY,1,30),new Ack(AUTHORITY,1,2,3),new Refusal(1));
        int[] sizes={44,48,13};int index=0;
        for(var message:messages){var bytes=wire(message);assertEquals(sizes[index++],bytes.length);
            assertEquals(message,Protocol.read(new ByteArrayInputStream(bytes)));}
        assertThrows(IllegalArgumentException.class,()->new Proof(AUTHORITY,1,60));
        assertThrows(IllegalArgumentException.class,()->new Ack(AUTHORITY,0,1,1));
        assertThrows(IllegalArgumentException.class,()->new Ack(AUTHORITY,1,0,1));
    }

    @TestFactory Stream<DynamicTest> generatedRoundtripPreservesCoherentGKPAndLocalAge() {
        return IntStream.range(0,128).mapToObj(seed->DynamicTest.dynamicTest("corte-"+seed,()->{
            var original=snapshot(seed);var encoded=PresentationCutCodec.encode(original,true,true);
            var decoded=decode(encoded);
            assertEquals(original.gameplay(),decoded.gameplay());
            assertEquals(original.globalTick(),decoded.skills().tick());
            assertEquals(original.skills().cooldowns(),decoded.skills().cooldowns());
            assertEquals(List.of("water_1"),decoded.skills().events().stream().map(SkillProtocol.Event::skill).toList());
            assertEquals(original.roster(),decoded.roster());assertEquals(1,decoded.active().size());
            var a=decoded.active().get(0);assertEquals(seed%32,a.sample());assertEquals(32,a.deadline()-a.start());
            assertEquals(original.active().get(0).execution().center(),a.center());
            assertEquals(1+seed,a.key().execution());assertTrue(decoded.receipts().isEmpty());
            assertTrue(encoded.stream().allMatch(p->{try{return wire(p).length<=Protocol.MAX_FRAME+4;}catch(IOException e){throw new UncheckedIOException(e);}}));
        }));
    }

    @Test void budgetsAllowFourFragmentsButNeverOneOversizeFrame()throws Exception {
        var h=new Header(AUTHORITY,1,1,0,0,HASH,"forest",FULL,0);
        var parts=PresentationCutCodec.split(h,new byte[][]{new byte[G_BYTES],new byte[K_BYTES],new byte[P_BYTES]});
        assertEquals(4,parts.size());assertEquals(7337,parts.stream().mapToInt(p->p.payload().length).sum());
        assertEquals(3971,parts.get(0).payload().length);assertEquals(1326,parts.get(1).payload().length);
        for(var p:parts){assertTrue(wire(p).length<=4100);roundtrip(p);}
        assertThrows(IllegalArgumentException.class,()->new Part(h,0,0,1,3972,new byte[3972]));
        assertThrows(IOException.class,()->PresentationCutCodec.split(h,new byte[][]{new byte[G_BYTES+1],new byte[1],new byte[1]}));
        byte[] copy=parts.get(0).payload();copy[0]=1;assertEquals(0,parts.get(0).payload()[0]);
    }

    @Test void partialOrDuplicateDoesNotPublishOrRenewTimeout()throws Exception {
        var parts=PresentationCutCodec.encode(snapshot(0),true,true);var assembly=new PresentationCutCodec.Assembly(100);
        assertNull(assembly.offer(parts.get(0),0));assertNull(assembly.offer(parts.get(0),90));
        assertTrue(assembly.expire(100));assertNull(assembly.offer(parts.get(1),101));
        assertNull(assembly.offer(parts.get(2),102));assertNull(assembly.offer(parts.get(0),103));
        parts=PresentationCutCodec.encode(snapshot(1),true,true);
        assertNull(assembly.offer(parts.get(0),104));assertNull(assembly.offer(parts.get(1),105));
        var result=assembly.offer(parts.get(2),106);assertNotNull(result);
        assertNull(assembly.offer(parts.get(0),107));
        byte[] changed=parts.get(0).payload();changed[0]^=1;
        var bad=new Part(parts.get(0).header(),0,0,1,changed.length,changed);
        assertThrows(IOException.class,()->assembly.offer(bad,108));
    }

    @Test void mixedHeadersInvalidSectionsAndExtraBytesNeverBecomeFull()throws Exception {
        var parts=PresentationCutCodec.encode(snapshot(0),true,true);
        var assembly=new PresentationCutCodec.Assembly();assertNull(assembly.offer(parts.get(0),0));
        var h=parts.get(1).header();var mixed=new Header(h.authority(),h.context(),h.cut(),h.tick()+1,h.frontier(),h.hash(),h.region(),h.flags(),h.reason());
        var p=parts.get(1);var bad=new Part(mixed,p.section(),p.index(),p.count(),p.total(),p.payload());
        assertThrows(IOException.class,()->assembly.offer(bad,1));
        var g=parts.get(0);byte[] garbage=g.payload();garbage[6]=(byte)255;
        var malformed=new ArrayList<>(parts);malformed.set(0,new Part(g.header(),0,0,1,garbage.length,garbage));
        assertThrows(IOException.class,()->decode(malformed));
        byte[] extra=Arrays.copyOf(g.payload(),g.total()+1);extra[extra.length-1]=1;
        malformed.set(0,new Part(g.header(),0,0,1,extra.length,extra));
        assertThrows(IOException.class,()->decode(malformed));
    }

    @Test void malformedLengthsSchemaFlagsAndTruncationAreRejected()throws Exception {
        var good=wire(PresentationCutCodec.encode(snapshot(0),true,true).get(0));
        for(int length=0;length<good.length;length++) {
            final byte[] truncated=Arrays.copyOf(good,length);
            assertThrows(IOException.class,()->Protocol.read(new ByteArrayInputStream(truncated)),"prefixo="+length);
        }
        var schema=good.clone();schema[7]=2;assertThrows(IOException.class,()->Protocol.read(new ByteArrayInputStream(schema)));
        int payloadStart=good.length-PresentationCutCodec.encode(snapshot(0),true,true).get(0).payload().length;
        for(int offset:new int[]{payloadStart-4,payloadStart-2}) {
            var bytes=good.clone();bytes[offset]=(byte)255;bytes[offset+1]=(byte)255;
            assertThrows(IOException.class,()->Protocol.read(new ByteArrayInputStream(bytes)));
        }
        var flags=good.clone();flags[payloadStart-9]=(byte)128;
        assertThrows(IOException.class,()->Protocol.read(new ByteArrayInputStream(flags)));
        var oversize=good.clone();ByteBuffer.wrap(oversize).putInt(4097);
        assertThrows(IOException.class,()->Protocol.read(new ByteArrayInputStream(oversize)));
    }

    @Test void unavailableMixedClocksDuplicateRosterAndInvalidPhysicalValuesAreRejected()throws Exception {
        var s=snapshot(0);
        var unavailable=new PresentationSnapshot(s.authority(),s.context(),0,s.globalTick(),s.frontier(),s.hash(),s.region(),s.frozen(),
                PresentationSnapshot.Coverage.UNAVAILABLE,PresentationSnapshot.Reason.IDENTITY_EXHAUSTED,s.gameplay(),s.skills(),s.roster(),s.active(),s.terminals());
        assertThrows(IOException.class,()->PresentationCutCodec.encode(unavailable,false,true));
        var duplicate=new PresentationSnapshot(s.authority(),s.context(),s.cut(),s.globalTick(),s.frontier(),s.hash(),s.region(),false,s.coverage(),s.reason(),s.gameplay(),s.skills(),List.of(s.roster().get(0),s.roster().get(0)),s.active(),List.of());
        assertThrows(IOException.class,()->PresentationCutCodec.encode(duplicate,false,true));
        var parts=PresentationCutCodec.encode(s,true,true);var g=parts.get(0);var bytes=g.payload();
        ByteBuffer.wrap(bytes).putInt(10,Float.floatToRawIntBits(Float.NaN));
        var bad=new ArrayList<>(parts);bad.set(0,new Part(g.header(),0,0,1,bytes.length,bytes));
        assertThrows(IOException.class,()->decode(bad));
    }

    @Test void normalAndCancelledReceiptsKeepIdentityWithoutInventingCenter()throws Exception {
        var s=snapshot(0);
        for(var phase:List.of(RpgSkillEngine.ExecutionPhase.NORMAL,RpgSkillEngine.ExecutionPhase.CANCELADA)) {
            var reason=phase==RpgSkillEngine.ExecutionPhase.NORMAL?RpgSkillEngine.ExecutionReason.NONE:RpgSkillEngine.ExecutionReason.REMOVAL;
            var fact=new RpgSkillEngine.ExecutionTransition(new RpgSkillEngine.ExecutionIdentity(AUTHORITY,2,1,1),phase,
                    "forest","thunder",new Position(200,300),0,32,32,2,reason);
            var source=new PresentationSnapshot(s.authority(),s.context(),s.cut(),s.globalTick(),2,s.hash(),s.region(),false,s.coverage(),s.reason(),s.gameplay(),s.skills(),s.roster(),s.active(),List.of(new PresentationSnapshot.OrderedTransition(fact,2)));
            var decoded=decode(PresentationCutCodec.encode(source,true,true));
            var receipt=decoded.receipts().get(0);assertEquals(2,receipt.key().participant());
            assertEquals(phase==RpgSkillEngine.ExecutionPhase.NORMAL,receipt.normal());assertEquals(32,receipt.worldTick());
            assertEquals(2,receipt.transition());assertEquals(1,decoded.active().size());
        }
    }

    @Test void newContextNeedsResetAndOldCutsCannotReplaceAppliedOne()throws Exception {
        var first=PresentationCutCodec.encode(snapshot(0),true,true);var a=new PresentationCutCodec.Assembly();
        for(var p:first)a.offer(p,0);
        var later=PresentationCutCodec.encode(snapshot(1),false,true);for(var p:later)a.offer(p,1);
        for(var p:first)assertNull(a.offer(p,2));
        var p=first.get(0);var h=p.header();
        var changed=new Header(h.authority(),2,3,h.tick(),h.frontier(),h.hash(),h.region(),FULL,0);
        assertThrows(IOException.class,()->a.offer(new Part(changed,0,0,1,p.total(),p.payload()),3));
    }

    @Test void applicationEightIsRefusedBeforeAdmissionWhileTransportIsIncomplete()throws Exception {
        var world=new RpgSessionWorld();
        try(var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,world)) {
            server.start();
            try(var socket=new Socket(InetAddress.getLoopbackAddress(),server.port())) {
                socket.setSoTimeout(2000);Protocol.write(socket.getOutputStream(),new Protocol.Hello(8,"Raio"));
                assertEquals(new Refusal(1),Protocol.read(socket.getInputStream()));
                assertThrows(EOFException.class,()->Protocol.read(socket.getInputStream()));
                assertTrue(server.snapshot().actors().isEmpty());assertNull(server.failure());
            }
        }
    }

    @Test void completedAndPendingContextRejectRegressionAndScopeChanges()throws Exception {
        var parts=PresentationCutCodec.encode(snapshot(0),true,true);var original=parts.get(0);var h=original.header();
        var candidates=List.of(
                new Header(AUTHORITY,1,2,h.tick()-1,h.frontier(),HASH,"forest",FULL,0),
                new Header(AUTHORITY,1,2,h.tick(),0,HASH,"forest",FULL,0),
                new Header(AUTHORITY,1,2,h.tick(),h.frontier(),"b".repeat(64),"forest",FULL,0),
                new Header(AUTHORITY,1,2,h.tick(),h.frontier(),HASH,"village",FULL,0),
                new Header(AUTHORITY,2,2,h.tick(),h.frontier(),HASH,"forest",FULL,0));
        for(var changed:candidates)for(boolean complete:List.of(false,true)) {
            var assembly=new PresentationCutCodec.Assembly();
            if(complete)for(var p:parts)assembly.offer(p,0);else assembly.offer(original,0);
            var bad=new Part(changed,original.section(),original.index(),original.count(),original.total(),original.payload());
            assertThrows(IOException.class,()->assembly.offer(bad,1));
        }
    }

    @Test void noncanonicalBooleanAndTwoActivesForOneParticipantAreRejected()throws Exception {
        var s=snapshot(0);var parts=new ArrayList<>(PresentationCutCodec.encode(s,true,true));
        var k=parts.get(1);var bytes=k.payload();bytes[bytes.length-1]=2;
        parts.set(1,new Part(k.header(),1,0,1,bytes.length,bytes));
        assertThrows(IOException.class,()->decode(parts));
        var original=s.active().get(0).execution();
        var other=new RpgSkillEngine.ExecutionTransition(new RpgSkillEngine.ExecutionIdentity(AUTHORITY,1,2,2),original.phase(),
                original.region(),original.domain(),original.center(),original.startTick(),original.deadlineTick(),original.sampleTick(),1,original.reason());
        var duplicated=new PresentationSnapshot(s.authority(),s.context(),s.cut(),s.globalTick(),2,s.hash(),s.region(),false,s.coverage(),s.reason(),s.gameplay(),s.skills(),s.roster(),
                List.of(s.active().get(0),new PresentationSnapshot.OrderedTransition(other,2)),List.of());
        assertThrows(IOException.class,()->PresentationCutCodec.encode(duplicated,true,true));
    }

    @Test void observedContextFenceSurvivesTimeoutBeforeBaselineCompletes()throws Exception {
        var old=PresentationCutCodec.encode(snapshot(0),true,true);var assembly=new PresentationCutCodec.Assembly(100);
        for(var p:old)assembly.offer(p,0);
        var base=old.get(0);var h=base.header();
        var newHeader=new Header(AUTHORITY,2,2,h.tick(),h.frontier(),HASH,"forest",FULL|RESET_BASELINE,0);
        assembly.offer(new Part(newHeader,0,0,1,base.total(),base.payload()),1);
        assertTrue(assembly.expire(101));
        var olderContext=PresentationCutCodec.encode(snapshot(3),false,true);
        for(var p:olderContext)assertNull(assembly.offer(p,102));
        assertNull(assembly.offer(new Part(newHeader,0,0,1,base.total(),base.payload()),103));
        var nextHeader=new Header(AUTHORITY,2,5,h.tick(),h.frontier(),HASH,"forest",FULL|RESET_BASELINE,0);
        PresentationCutCodec.Decoded decoded=null;
        for(var p:old)decoded=assembly.offer(new Part(nextHeader,p.section(),p.index(),p.count(),p.total(),p.payload()),104);
        assertNotNull(decoded);assertEquals(2,decoded.header().context());
    }

    @Test void expiredPartialBaselineCannotRemoveResetRequirement()throws Exception {
        var assembly=new PresentationCutCodec.Assembly(100);
        assembly.offer(PresentationCutCodec.encode(snapshot(0),true,true).get(0),0);
        assertTrue(assembly.expire(100));
        var missingReset=PresentationCutCodec.encode(snapshot(1),false,true);
        assertThrows(IOException.class,()->assembly.offer(missingReset.get(0),101));
        PresentationCutCodec.Decoded decoded=null;
        for(var part:PresentationCutCodec.encode(snapshot(2),true,true))decoded=assembly.offer(part,102);
        assertNotNull(decoded);assertEquals(3,decoded.header().cut());
    }
}
