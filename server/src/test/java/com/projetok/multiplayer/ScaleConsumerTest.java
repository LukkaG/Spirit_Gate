package com.projetok.multiplayer;

import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Aplicação real em memória, falhas de callback e relógio injetado: nenhum ACK sintético. */
class ScaleConsumerTest {
    static final UUID NONCE=new UUID(3,4);
    static class Applied implements ScaleConsumer.Application {
        int snapshots,events,terminals;boolean fail;
        public void snapshot(ScaleCutCodec.State s)throws IOException {if(fail)throw new IOException("rejeitado");snapshots++;}
        public void event(ScalePageCodec.Event e)throws IOException {if(fail)throw new IOException("rejeitado");events++;}
        public void terminal(ScalePageCodec.Lifecycle t)throws IOException {if(fail)throw new IOException("rejeitado");terminals++;}
    }
    static ScaleConsumer consumer(Applied a,AtomicLong time){return new ScaleConsumer(ScaleProtocolTest.contract(),ScaleProtocolTest.D,NONCE,0,a,time::get);}
    static void bootstrap(ScaleConsumer c)throws Exception {
        var contract=ScaleProtocolTest.contract();var h=ScaleProtocolTest.header();var parts=ScaleCutCodec.split(ScaleCutCodec.encode(ScaleProtocolTest.state(),h,contract),h,contract);
        assertTrue(c.accept(ScaleProtocol.encodePart(parts.get(0),contract)).isEmpty());assertNull(c.state());
        assertTrue(c.accept(ScaleProtocol.encodePart(parts.get(1),contract)).isEmpty());assertNull(c.state());
        assertEquals(List.of(38,43),c.accept(ScaleProtocol.encodePart(parts.get(2),contract)).stream().map(ScaleProtocol.Control::opcode).toList());
    }
    static byte[] page(long after,long sequence,long head)throws Exception {
        var event=new ScalePageCodec.Event(sequence,10,1,1,0,new ScalePageCodec.Visual(sequence,"thunder_1",140,300,150,300));
        return ScalePageCodec.encode(new ScalePageCodec.Page(ScaleProtocolTest.I,ScaleProtocolTest.D,after,sequence,head,List.of(event),List.of(),false),ScaleProtocolTest.contract());
    }
    @Test void snapshotDoesNotAdvanceEventsAndTerminalLedgerIsIndependent()throws Exception {
        var a=new Applied();var c=consumer(a,new AtomicLong());bootstrap(c);assertEquals(1,a.snapshots);assertEquals(0,c.cursor());
        assertEquals(37,c.accept(page(0,1,1)).get(0).opcode());assertEquals(1,c.cursor());assertEquals(1,a.events);
        assertEquals(37,c.accept(page(0,1,1)).get(0).opcode());assertEquals(1,a.events);
        var t=new ScalePageCodec.Lifecycle(1,1,1,32,1,0,2,"forest","thunder",140,300,0,32);
        byte[] terminal=ScalePageCodec.encode(new ScalePageCodec.Page(ScaleProtocolTest.I,ScaleProtocolTest.D,0,0,1,List.of(),List.of(t),true),ScaleProtocolTest.contract());
        assertEquals(41,c.accept(terminal).get(0).opcode());assertEquals(0,a.terminals);assertEquals(1,c.cursor());
        var event=new ScalePageCodec.Event(2,32,1,1,2,t);
        var replay=ScalePageCodec.encode(new ScalePageCodec.Page(ScaleProtocolTest.I,ScaleProtocolTest.D,1,2,2,List.of(event),List.of(),false),ScaleProtocolTest.contract());
        assertEquals(List.of(37,40),c.accept(replay).stream().map(ScaleProtocol.Control::opcode).toList());assertEquals(1,a.terminals);assertEquals(2,c.cursor());
        c.accept(terminal);assertEquals(1,a.terminals);assertEquals(2,c.cursor());
    }
    @Test void gapRequestsActualCursorAndDuplicateCannotRenewRecoveryDeadline()throws Exception {
        var time=new AtomicLong();var a=new Applied();var c=consumer(a,time);bootstrap(c);
        assertEquals(List.of(0L),c.accept(page(1,2,2)).get(0).fields());assertEquals(0,c.cursor());assertEquals(0,a.events);
        time.set(4_999_999_999L);assertEquals(41,c.accept(page(1,2,2)).get(0).opcode());time.incrementAndGet();
        assertThrows(IOException.class,()->c.accept(page(1,2,2)));assertTrue(c.closed());
    }
    @Test void callbackFailureAndIrrecoverableCloseWithoutReceiptsOrOldContext()throws Exception {
        var a=new Applied();var c=consumer(a,new AtomicLong());bootstrap(c);a.fail=true;
        assertThrows(IOException.class,()->c.accept(page(0,1,1)));assertEquals(0,c.cursor());assertTrue(c.closed());assertNull(c.state());
        for(int code:List.of(3,4)){var next=consumer(new Applied(),new AtomicLong());bootstrap(next);
            var status=ScaleProtocolTest.control(42,code,1L,1L,0L,0L,0,NONCE,0L,1L,0,0,0,2);
            assertTrue(next.accept(ScaleProtocol.encode(status,ScaleProtocolTest.contract())).isEmpty());assertTrue(next.closed());
            assertThrows(IOException.class,()->next.accept(page(0,1,1)));}
    }
    @Test void terminalSeenInReplayPreventsResumeUntilIndependentApplication()throws Exception {
        var c=consumer(new Applied(),new AtomicLong());var h=ScaleProtocolTest.header();
        h=new ScaleProtocol.Part(h.identity(),h.cut(),h.tick(),1,h.hash(),h.region(),h.flags(),h.reason(),h.section(),h.index(),h.count(),h.total(),h.destination(),h.data());
        var contract=ScaleProtocolTest.contract();List<ScaleProtocol.Control> replies=List.of();
        for(var part:ScaleCutCodec.split(ScaleCutCodec.encode(ScaleProtocolTest.state(),h,contract),h,contract))replies=c.accept(ScaleProtocol.encodePart(part,contract));
        assertEquals(List.of(38),replies.stream().map(ScaleProtocol.Control::opcode).toList());assertEquals(0,c.cursor());
        var terminal=new ScalePageCodec.Lifecycle(1,1,1,32,1,0,2,"forest","thunder",140,300,0,32);
        var event=new ScalePageCodec.Event(1,32,1,1,2,terminal);
        replies=c.accept(ScalePageCodec.encode(new ScalePageCodec.Page(ScaleProtocolTest.I,ScaleProtocolTest.D,0,1,1,List.of(event),List.of(),false),contract));
        assertEquals(List.of(37),replies.stream().map(ScaleProtocol.Control::opcode).toList());
        replies=c.accept(ScalePageCodec.encode(new ScalePageCodec.Page(ScaleProtocolTest.I,ScaleProtocolTest.D,0,0,1,List.of(),List.of(terminal),true),contract));
        assertEquals(List.of(40,43),replies.stream().map(ScaleProtocol.Control::opcode).toList());
    }
    @Test void callbackCrossingAbsoluteDeadlineCannotProduceReceipt()throws Exception {
        var time=new AtomicLong();var a=new Applied(){@Override public void event(ScalePageCodec.Event e)throws IOException{super.event(e);time.set(5_000_000_000L);}};
        var c=consumer(a,time);bootstrap(c);c.accept(page(1,2,2));time.set(4_999_999_999L);
        assertThrows(IOException.class,()->c.accept(page(0,1,1)));assertEquals(0,c.cursor());assertTrue(c.closed());
    }
    @Test void replayOlderThanTerminalWindowCannotReapplyOrAcknowledgeUnknownObligation()throws Exception {
        var a=new Applied();var c=consumer(a,new AtomicLong());bootstrap(c);byte[] first=null;
        for(int execution=1;execution<=33;execution++){
            var t=new ScalePageCodec.Lifecycle(1,1,execution,32,1,0,2,"forest","thunder",140,300,0,32);
            var event=new ScalePageCodec.Event(execution,32,1,1,2,t);
            c.accept(ScalePageCodec.encode(new ScalePageCodec.Page(ScaleProtocolTest.I,ScaleProtocolTest.D,execution-1,execution,execution,List.of(event),List.of(),false),ScaleProtocolTest.contract()));
            byte[] terminal=ScalePageCodec.encode(new ScalePageCodec.Page(ScaleProtocolTest.I,ScaleProtocolTest.D,0,0,execution,List.of(),List.of(t),true),ScaleProtocolTest.contract());
            assertEquals(40,c.accept(terminal).get(0).opcode());if(first==null)first=terminal;
        }
        assertEquals(33,a.terminals);assertEquals(List.of(41),c.accept(first).stream().map(ScaleProtocol.Control::opcode).toList());assertEquals(33,a.terminals);
    }
    @Test void explicitNotDestinedRangeDoesNotApplyGameplayAndCannotHideUnmarkedGap()throws Exception {
        var a=new Applied();var c=consumer(a,new AtomicLong());bootstrap(c);
        var skip=new ScalePageCodec.Event(1,0,1,1,3,new ScalePageCodec.NotDestined(100));
        byte[] bytes=ScalePageCodec.encode(new ScalePageCodec.Page(ScaleProtocolTest.I,ScaleProtocolTest.D,0,100,100,List.of(skip),List.of(),false),ScaleProtocolTest.contract());
        assertEquals(37,c.accept(bytes).get(0).opcode());assertEquals(100,c.cursor());assertEquals(0,a.events);
        c.accept(bytes);assertEquals(0,a.events);assertEquals(100,c.cursor());
        assertEquals(41,c.accept(page(101,102,102)).get(0).opcode());assertEquals(100,c.cursor());assertEquals(0,a.events);
    }
    @Test void delayedSnapshotsCannotReannounceExecutionsAlreadyTerminated()throws Exception {
        var a=new Applied();var c=consumer(a,new AtomicLong());bootstrap(c);var contract=ScaleProtocolTest.contract();
        for(int execution=1;execution<=34;execution++){
            var t=new ScalePageCodec.Lifecycle(1,1,execution,32,1,0,2,"forest","thunder",140,300,0,32);
            var e=new ScalePageCodec.Event(execution,32,1,1,2,t);
            c.accept(ScalePageCodec.encode(new ScalePageCodec.Page(ScaleProtocolTest.I,ScaleProtocolTest.D,execution-1,execution,execution,List.of(e),List.of(),false),contract));
            c.accept(ScalePageCodec.encode(new ScalePageCodec.Page(ScaleProtocolTest.I,ScaleProtocolTest.D,0,0,execution,List.of(),List.of(t),true),contract));
            var base=ScaleProtocolTest.state();var state=new ScaleCutCodec.State(base.actors(),base.appearances(),base.quests(),base.sheet(),base.skills(),base.roster(),List.of(new ScaleCutCodec.Active(1,1,execution,140,300,0,32,10,execution)));
            var h=new ScaleProtocol.Part(ScaleProtocolTest.I,execution+1,10,execution,new byte[32],"forest",1,0,0,0,1,1,ScaleProtocolTest.D,new byte[]{0});
            for(var part:ScaleCutCodec.split(ScaleCutCodec.encode(state,h,contract),h,contract))c.accept(ScaleProtocol.encodePart(part,contract));
        }
        assertFalse(c.closed());assertEquals(34,a.terminals);
    }
    @Test void gapStatusStartsFiniteRecoveryWithoutMovingCursorOrRenewingEpisode()throws Exception {
        var time=new AtomicLong();var applied=new Applied();var c=consumer(applied,time);bootstrap(c);
        byte[] status=ScaleProtocol.encode(ScaleProtocolTest.control(42,1,1L,1L,0L,0L,0,NONCE,0L,1L,0,0,5000,1),ScaleProtocolTest.contract());
        assertTrue(c.accept(status).isEmpty());assertEquals(0,c.cursor());time.set(4_999_999_999L);assertTrue(c.accept(status).isEmpty());time.incrementAndGet();
        assertThrows(IOException.class,c::checkDeadline);assertTrue(c.closed());assertEquals(0,applied.events);
    }
}
