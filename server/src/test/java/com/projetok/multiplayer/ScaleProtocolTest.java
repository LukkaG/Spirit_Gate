package com.projetok.multiplayer;

import java.io.*;
import java.nio.*;
import java.security.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Oráculos wire independentes, adversários finitos e contextos obsoletos, sem transporte ou imagens. */
class ScaleProtocolTest {
    static final ScaleProtocol.Identity I=new ScaleProtocol.Identity(new UUID(1,2),1,1);
    static final ScaleProtocol.Destination D=new ScaleProtocol.Destination(1,1);
    static ScaleProtocol.Contract contract(){return new ScaleProtocol.Contract(I,new byte[32],2,10);}
    static ScaleProtocol.Control control(int op,Object...fields){return new ScaleProtocol.Control(op,op==34||op==47||op==51||op==52?null:I,op==33||op==34||op==47||op==51||op==52?null:D,Arrays.asList(fields));}
    static ScaleProtocol.Part header(){return new ScaleProtocol.Part(I,1,10,0,new byte[32],"forest",1,0,0,0,1,1,D,new byte[]{0});}
    static ScaleCutCodec.State state(){
        var actor=new ScaleCutCodec.Actor(1,1,0,"Teste",140,300,100,100,1000,0,false,1,0,0);
        return new ScaleCutCodec.State(List.of(actor),List.of(new Protocol.Appearance(1,"human","none","none")),List.of(),new GameplayProtocol.Sheet(Map.of(),Map.of()),
                new ScaleCutCodec.Skills("0".repeat(64),10,List.of(0,0,0,0,0),0,false),List.of(new ScaleCutCodec.Roster(1,1,1)),List.of());
    }
    @Test void offersAreCanonicalAndDigestUsesExactlyTheNormativeRanges()throws Exception {
        for(int capacity:List.of(2,5,10,20,30,50))for(int hz:List.of(10,15,30)){
            var c=new ScaleProtocol.Contract(I,new byte[32],capacity,hz);byte[] bytes=ScaleProtocol.offer(c);assertEquals(195,bytes.length);
            assertArrayEquals(bytes,ScaleProtocol.offer(ScaleProtocol.decodeOffer(bytes)));
            var oracle=new ByteArrayOutputStream();oracle.write(bytes,2,36);oracle.write(bytes,70,125);
            assertArrayEquals(MessageDigest.getInstance("SHA-256").digest(oracle.toByteArray()),Arrays.copyOfRange(bytes,38,70));
            for(int i=0;i<bytes.length;i++){byte[] bad=bytes.clone();bad[i]^=0x80;assertThrows(IOException.class,()->ScaleProtocol.decodeOffer(bad),"offset="+i);}
        }
    }
    @Test void revisionTwoMatchesLiteralGoldenOfferAndReceipt()throws Exception {
        // Oráculo materializado separadamente por struct big-endian e hashlib SHA256, não pelo codec.
        byte[] golden=HexFormat.of().parseHex("0120000100020000000000000001000000000000000200000000000000010000000000000001797159bc0dda61cfaea6bd7e35de651facc86cca7ae11e785f0bc4ad80a1a233000000000000000000000000000000000000000000000000000000000000000002020008021e0a080404000007d000002710000001f4000000fa000013880000006410000f83000012a4000011a9000000610000009a020101040018100000a00000020000014000020020002018010104040028010007010000138802");
        assertArrayEquals(golden,ScaleProtocol.offer(contract()));
        byte[] receipt=HexFormat.of().parseHex("01250001000200000000000000010000000000000002000000000000000100000000000000010000000100000000000000010000000000000001");
        assertArrayEquals(receipt,ScaleProtocol.encode(control(37,1L),contract()));
    }
    @Test void controlsMatchGoldenFieldWidthsAndRoundTrip()throws Exception {
        byte[] digest=ScaleProtocol.digest(ScaleProtocol.offer(contract()));UUID nonce=new UUID(3,4);
        var messages=List.of(control(33,digest),control(34,8,new byte[32]),control(37,1L),control(38,1L,0L),control(40,1,1L,1L,2),control(41,0L),
                control(42,0,1L,1L,0L,0L,0,nonce,0L,1L,0,0,5000,0),control(43,1L,0L,0L,digest,nonce),control(44,1L,0,1f,0f),
                control(45,1L,0,"x".repeat(31)),control(46,1L,5,0,0L,140f,300f),control(47,9,"Teste","human","none","none"),
                control(48,digest,0L,nonce),control(49,nonce,8,0L,1L,0L,0L,0,0,1),control(50,1,1L,new byte[32],0,new byte[2800]),
                control(51,1L),control(52,1L),control(53,1L,0,"x".repeat(31)),control(54,1L,"x".repeat(31),"y".repeat(31)),
                control(55,new byte[32],1,1,1,1,0),control(56,new byte[32],1L,1L,0,1000,1000,1000));
        int[] sizes={70,39,58,66,71,58,128,122,67,91,79,29,106,104,2897,14,14,91,122,102,114};
        for(int i=0;i<messages.size();i++){
            byte[] body=ScaleProtocol.encode(messages.get(i),contract());assertEquals(sizes[i],body.length,"op="+messages.get(i).opcode());
            assertArrayEquals(body,ScaleProtocol.encode(ScaleProtocol.decodeControl(body,contract(),D),contract()));
            byte[] revision1=body.clone();revision1[5]=1;assertThrows(IOException.class,()->ScaleProtocol.decodeControl(revision1,contract(),D));
            for(int length=0;length<body.length;length++){byte[] truncated=Arrays.copyOf(body,length);assertThrows(IOException.class,()->ScaleProtocol.decodeControl(truncated,contract(),D));}
            byte[] trailing=Arrays.copyOf(body,body.length+1);assertThrows(IOException.class,()->ScaleProtocol.decodeControl(trailing,contract(),D));
            var framed=new ByteArrayOutputStream();ScaleProtocol.writeFrame(framed,body);assertArrayEquals(body,ScaleProtocol.readFrame(new ByteArrayInputStream(framed.toByteArray())));
        }
    }
    @Test void rejectsInvalidUtf8OverflowContextDigestEnumsAndPrivateValues()throws Exception {
        for(int prefix:new int[]{-1,0,5,4097,Integer.MAX_VALUE})assertThrows(IOException.class,()->ScaleProtocol.readFrame(new ByteArrayInputStream(ByteBuffer.allocate(4).putInt(prefix).array())));
        byte[] hello=ScaleProtocol.encode(control(47,9,"Teste","human","none","none"),contract());hello[8]=(byte)0xff;
        assertThrows(IOException.class,()->ScaleProtocol.decodeControl(hello,contract(),null));
        assertThrows(IOException.class,()->ScaleProtocol.encode(control(33,new byte[32]),contract()));
        assertThrows(IOException.class,()->ScaleProtocol.encode(control(55,new byte[32],1,1,1,0,0),contract()));
        assertThrows(IOException.class,()->ScaleProtocol.encode(control(56,new byte[32],1L,0L,0,1001,1000,1000),contract()));
        assertThrows(IOException.class,()->ScaleProtocol.encode(control(44,1L,4,0f,0f),contract()));
        assertThrows(IOException.class,()->ScaleProtocol.encode(control(44,1L,0,Float.NaN,0f),contract()));
        byte[] receipt=ScaleProtocol.encode(control(37,1L),contract());receipt[37]=2;
        assertThrows(IOException.class,()->ScaleProtocol.decodeControl(receipt,contract(),D));
        byte[] other=ScaleProtocol.encode(control(37,1L),contract());other[49]=2;
        assertThrows(IOException.class,()->ScaleProtocol.decodeControl(other,contract(),D));
    }
    @Test void maximumSectionFixturesSplitWithExactRealHeaderAndRejectUnsignedOverflow()throws Exception {
        for(int capacity:List.of(2,5,10,20,30,50)){
            var c=new ScaleProtocol.Contract(I,new byte[32],capacity,10);byte[][] sections={ScaleWireProposalFixtureTest.g(capacity),ScaleWireProposalFixtureTest.k(),ScaleWireProposalFixtureTest.p(capacity)};
            for(int s=0;s<3;s++){byte[] section=sections[s];int count=(section.length+3970)/3971;
                for(int index=0;index<count;index++){
                    byte[] data=Arrays.copyOfRange(section,index*3971,Math.min(section.length,(index+1)*3971));
                    var p=new ScaleProtocol.Part(I,1,10,0,new byte[32],"village",1,0,s,index,count,section.length,D,data);byte[] body=ScaleProtocol.encodePart(p,c);
                    assertEquals(125+data.length,body.length);assertArrayEquals(body,ScaleProtocol.encodePart(ScaleProtocol.decodePart(body,c,D),c));
                    for(int at=0;at<body.length;at++){byte[] truncated=Arrays.copyOf(body,at);assertThrows(IOException.class,()->ScaleProtocol.decodePart(truncated,c,D));}
                    byte[] bad=body.clone();ByteBuffer.wrap(bad).putInt(107,-1); // totalSeção u32, após região village e cinco u8.
                    assertThrows(IOException.class,()->ScaleProtocol.decodePart(bad,c,D));
                    for(int offset:new int[]{104,105,106}){byte[] invalid=body.clone();invalid[offset]=(byte)255;assertThrows(IOException.class,()->ScaleProtocol.decodePart(invalid,c,D));}
                    byte[] length=body.clone();ByteBuffer.wrap(length).putShort(111,(short)65535);assertThrows(IOException.class,()->ScaleProtocol.decodePart(length,c,D));
                }
            }
        }
    }
    @Test void atomicSectionsRoundTripAndRejectBooleanRosterAndMixedHash()throws Exception {
        byte[][] sections=ScaleCutCodec.encode(state(),header(),contract());assertEquals(state(),ScaleCutCodec.decode(sections,header(),contract()));
        byte[][] bad=sections.clone();bad[1]=sections[1].clone();bad[1][96]=2;assertThrows(IOException.class,()->ScaleCutCodec.decode(bad,header(),contract()));
        byte[][] wrong=sections.clone();wrong[2]=sections[2].clone();wrong[2][16]=2;assertThrows(IOException.class,()->ScaleCutCodec.decode(wrong,header(),contract()));
    }
    @Test void eventAndTerminalPagesHaveIndependentLayoutsAndRejectGapsAndTrailingBytes()throws Exception {
        var e=new ScalePageCodec.Event(1,10,1,1,0,new ScalePageCodec.Visual(1,"thunder_1",140,300,150,300));
        var page=new ScalePageCodec.Page(I,D,0,1,1,List.of(e),List.of(),false);byte[] body=ScalePageCodec.encode(page,contract());
        assertEquals(80+54+9,body.length);assertEquals(page,ScalePageCodec.decode(body,contract(),D));
        var l=new ScalePageCodec.Lifecycle(1,1,1,32,1,0,2,"forest","thunder",140,300,0,32);
        var terminal=new ScalePageCodec.Page(I,D,0,0,1,List.of(),List.of(l),true);byte[] bytes=ScalePageCodec.encode(terminal,contract());
        assertEquals(150,bytes.length);assertEquals(terminal,ScalePageCodec.decode(bytes,contract(),D));
        assertThrows(IOException.class,()->ScalePageCodec.encode(new ScalePageCodec.Page(I,D,0,2,2,List.of(e),List.of(),false),contract()));
        assertThrows(IOException.class,()->ScalePageCodec.encode(new ScalePageCodec.Page(I,D,0,0,1,List.of(),List.of(l,l),true),contract()));
        for(int length=0;length<body.length;length++){byte[] truncated=Arrays.copyOf(body,length);assertThrows(IOException.class,()->ScalePageCodec.decode(truncated,contract(),D));}
    }
    @Test void allCombatKindsAndCancelledLifecyclePreserveFactsAndVersions()throws Exception {
        var events=new ArrayList<ScalePageCodec.Event>();int sequence=0;
        for(String kind:List.of("HIT","DEATH","REWARD_REFUSED","SYNTHETIC_REWARD")){
            sequence++;var source=new com.projetok.rpg.SharedRpgEncounter.Event(sequence,10,kind,1,1,1,kind.equals("HIT")?20:0);
            var entry=new com.projetok.rpg.ScaleEventStream.Entry(sequence,10,1,1,com.projetok.rpg.ScaleEventStream.Kind.COMBAT,source,54);var event=ScalePageCodec.from(entry);
            assertEquals(sequence,((ScalePageCodec.Combat)event.payload()).type());events.add(event);
        }
        var page=new ScalePageCodec.Page(I,D,0,4,4,events,List.of(),false);assertEquals(page,ScalePageCodec.decode(ScalePageCodec.encode(page,contract()),contract(),D));
        var key=new com.projetok.rpg.RpgSkillEngine.ExecutionIdentity(I.authority(),1,1,1);
        var source=new com.projetok.rpg.RpgSkillEngine.ExecutionTransition(key,com.projetok.rpg.RpgSkillEngine.ExecutionPhase.CANCELADA,"forest","thunder",new com.projetok.domain.entity.Position(140,300),0,32,10,2,com.projetok.rpg.RpgSkillEngine.ExecutionReason.REMOVAL);
        var terminal=ScalePageCodec.from(source);var p=new ScalePageCodec.Page(I,D,0,0,4,List.of(),List.of(terminal),true);assertEquals(p,ScalePageCodec.decode(ScalePageCodec.encode(p,contract()),contract(),D));
        var invalid=new com.projetok.rpg.RpgSkillEngine.ExecutionTransition(key,source.phase(),source.region(),source.domain(),source.center(),0,32,10,99,source.reason());
        assertThrows(IOException.class,()->ScalePageCodec.encode(new ScalePageCodec.Page(I,D,0,0,4,List.of(),List.of(ScalePageCodec.from(invalid)),true),contract()));
    }
    @Test void assemblyIsAtomicAndDuplicateDivergenceAndAbsoluteDeadlineAreEnforced()throws Exception {
        var time=new java.util.concurrent.atomic.AtomicLong();var assembly=new ScaleAssembly(contract(),D,time::get);
        var parts=ScaleCutCodec.split(ScaleCutCodec.encode(state(),header(),contract()),header(),contract());
        assertNull(assembly.accept(parts.get(0)));time.set(499_999_999L);assertNull(assembly.accept(parts.get(0)));
        assertNull(assembly.accept(parts.get(1)));assertEquals(state(),assembly.accept(parts.get(2)).state());assertEquals(0,assembly.reservedBytes());
        assertNull(assembly.accept(parts.get(0)));
        byte[] data=parts.get(0).data();data[0]^=1;var p=parts.get(0);
        var divergent=new ScaleProtocol.Part(p.identity(),p.cut(),p.tick(),p.frontier(),p.hash(),p.region(),p.flags(),p.reason(),p.section(),p.index(),p.count(),p.total(),p.destination(),data);
        assertThrows(IOException.class,()->assembly.accept(divergent));
        var partial=new ScaleAssembly(contract(),D,()->0);assertNull(partial.accept(p));assertThrows(IOException.class,()->partial.accept(divergent));assertEquals(0,partial.reservedBytes());
        var expired=new ScaleAssembly(contract(),D,time::get);assertNull(expired.accept(p));time.addAndGet(500_000_000L);
        assertThrows(IOException.class,()->expired.accept(p));assertEquals(0,expired.reservedBytes());
        var mixed=new ScaleAssembly(contract(),D,()->0);mixed.accept(p);var q=parts.get(1);
        assertThrows(IOException.class,()->mixed.accept(new ScaleProtocol.Part(q.identity(),2,q.tick(),q.frontier(),q.hash(),q.region(),q.flags(),q.reason(),q.section(),q.index(),q.count(),q.total(),q.destination(),q.data())));
    }
    @Test void encoderRejectsValuesBeforeNarrowingAndCountsBeyondCaps()throws Exception {
        var s=state();for(int flags:new int[]{256,-256,8}){
            var a=s.actors().get(0);var invalid=new ScaleCutCodec.Actor(a.id(),a.generation(),a.kind(),a.name(),a.x(),a.y(),a.hp(),a.maxHp(),a.energy(),a.coins(),a.boss(),a.facingX(),a.facingY(),flags);
            var bad=new ScaleCutCodec.State(List.of(invalid),s.appearances(),s.quests(),s.sheet(),s.skills(),s.roster(),s.active());
            assertThrows(IOException.class,()->ScaleCutCodec.encode(bad,header(),contract()));
        }
        for(int enemies:new int[]{6,7}){
            var actors=new ArrayList<>(s.actors());for(int id=2;id<2+enemies;id++)actors.add(new ScaleCutCodec.Actor(id,1,1,"Inimigo",220,300,100,100,0,0,true,1,0,0));
            var expanded=new ScaleCutCodec.State(actors,s.appearances(),s.quests(),s.sheet(),s.skills(),s.roster(),s.active());
            if(enemies==6)assertNotNull(ScaleCutCodec.encode(expanded,header(),contract()));
            else assertThrows(IOException.class,()->ScaleCutCodec.encode(expanded,header(),contract()));
        }
    }
    @Test void revisionTwoRequiresNotDestinedCapabilityAndRejectsOverlapsOrForeignIdentity()throws Exception {
        var c=contract();byte[] offer=ScaleProtocol.offer(c);assertEquals(2,offer[5]);assertEquals(1,offer[189]);
        byte[] rev1=offer.clone();rev1[5]=1;System.arraycopy(ScaleProtocol.digest(rev1),0,rev1,38,32);assertThrows(IOException.class,()->ScaleProtocol.decodeOffer(rev1));
        byte[] missing=offer.clone();missing[189]=0;System.arraycopy(ScaleProtocol.digest(missing),0,missing,38,32);assertThrows(IOException.class,()->ScaleProtocol.decodeOffer(missing));
        var skip=new ScalePageCodec.Event(1,0,1,1,3,new ScalePageCodec.NotDestined(100));
        var p=new ScalePageCodec.Page(I,D,0,100,100,List.of(skip),List.of(),false);byte[] bytes=ScalePageCodec.encode(p,c);assertEquals(117,bytes.length);assertEquals(p,ScalePageCodec.decode(bytes,c,D));
        var foreign=new ScalePageCodec.Event(1,0,2,1,3,new ScalePageCodec.NotDestined(100));
        assertThrows(IOException.class,()->ScalePageCodec.encode(new ScalePageCodec.Page(I,D,0,100,100,List.of(foreign),List.of(),false),c));
        var overlap=new ScalePageCodec.Event(100,0,1,1,3,new ScalePageCodec.NotDestined(101));
        assertThrows(IOException.class,()->ScalePageCodec.encode(new ScalePageCodec.Page(I,D,0,101,101,List.of(skip,overlap),List.of(),false),c));
        byte[] inverted=bytes.clone();ByteBuffer.wrap(inverted).putLong(109,0);assertThrows(IOException.class,()->ScalePageCodec.decode(inverted,c,D));
    }
    @Test void assemblyCrossingDeadlineDuringLastDecodeCannotCommit()throws Exception {
        var calls=new java.util.concurrent.atomic.AtomicInteger();var assembly=new ScaleAssembly(contract(),D,()->switch(calls.incrementAndGet()){case 1,2->0;case 3->499_999_999L;default->500_000_000L;});
        var parts=ScaleCutCodec.split(ScaleCutCodec.encode(state(),header(),contract()),header(),contract());assertNull(assembly.accept(parts.get(0)));assertNull(assembly.accept(parts.get(1)));
        assertThrows(IOException.class,()->assembly.accept(parts.get(2)));assertEquals(0,assembly.reservedBytes());
    }
}
