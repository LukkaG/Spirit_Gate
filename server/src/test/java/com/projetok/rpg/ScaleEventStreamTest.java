package com.projetok.rpg;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Propriedades geradas com semente fixa e oráculo de histórico, sem novas dependências. */
class ScaleEventStreamTest {
    static ScaleEventStream stream(int events,int bytes){
        var s=new ScaleEventStream(new ScaleEventStream.Identity(UUID.randomUUID(),1,1),2,events,bytes);
        s.bind(1,1);s.bind(2,2);return s;
    }
    static void visual(ScaleEventStream s,int n){for(int i=0;i<n;i++)s.visual(new RpgSkillEngine.Event(i,0,1,"aetheri_5",1,2,3,4));}
    static void combat(ScaleEventStream s){s.combat(new SharedRpgEncounter.Event(1,1,"HIT",1,1,1,5));}
    @Test void orderedPagesAndIndependentConsumersRejectSkippedUnsentOrForeignReceipts(){
        var s=stream(200,32000);var a=s.subscribe(1,1,0);var b=s.subscribe(2,2,0);visual(s,70);
        var first=s.page(a);assertEquals(24,first.events().size());assertSame(first,s.recover(a));
        assertEquals(ScaleEventStream.Receipt.INVALID,s.receipt(a,25));
        assertEquals(ScaleEventStream.Receipt.ACCEPTED,s.receipt(a,24));
        assertEquals(ScaleEventStream.Receipt.DUPLICATE,s.receipt(a,24));
        assertEquals(25,s.page(a).events().get(0).sequence());assertEquals(1,s.page(b).events().get(0).sequence());
        var other=stream(20,3200);other.subscribe(1,1,0);
        assertEquals(ScaleEventStream.Status.STALE,other.page(a).status());
        assertEquals(ScaleEventStream.Receipt.STALE,other.receipt(a,24));
    }
    @Test void finiteRetentionReportsExactGapAndNeverPretendsSnapshotRecoversMandatoryEvents(){
        var s=stream(2,320);var slow=s.subscribe(1,1,0);var fast=s.subscribe(2,2,0);
        combat(s);visual(s,1);assertEquals(ScaleEventStream.Receipt.ACCEPTED,s.receipt(fast,s.page(fast).through()));
        visual(s,1);assertFalse(s.promotionBlocked());
        var gap=s.recover(slow);assertEquals(ScaleEventStream.Status.IRRECOVERABLE,gap.status());
        assertEquals(1,gap.lostFrom());assertEquals(1,gap.lostThrough());
        assertEquals(ScaleEventStream.Receipt.GAP,s.receipt(slow,3));
        assertEquals(3,s.page(fast).events().get(0).sequence());
        s.disconnect(slow);var replacement=s.subscribe(1,1,0);
        assertNotEquals(slow,replacement);assertEquals(ScaleEventStream.Status.STALE,s.page(slow).status());
        assertEquals(ScaleEventStream.Status.IRRECOVERABLE,s.page(replacement).status());
    }
    @Test void byteCapEvictsEvenWhenCountHasSpaceAndShutdownReleasesReferences(){
        var s=stream(100,160);var token=s.subscribe(1,1,0);visual(s,10);
        assertEquals(2,s.retainedEvents());assertTrue(s.retainedBytes()<=160);
        assertEquals(ScaleEventStream.Status.IRRECOVERABLE,s.page(token).status());
        s.close();s.close();assertEquals(0,s.retainedBytes());assertEquals(0,s.retainedEvents());
        assertEquals(ScaleEventStream.Status.CLOSED,s.page(token).status());
    }
    @Test void generatedInterleavingsMatchFullHistoryOracleAndStayBounded(){
        for(int seed=0;seed<40;seed++){
            var random=new Random(seed);var s=stream(128,20480);var token=s.subscribe(1,1,0);
            var oracle=new ArrayList<Long>();long expected=0;
            for(int operation=0;operation<1000;operation++){
                if(random.nextInt(3)!=0){visual(s,1);oracle.add((long)oracle.size()+1);}
                else {
                    var page=s.page(token);assertEquals(ScaleEventStream.Status.READY,page.status(),"seed="+seed);
                    assertEquals(oracle.subList((int)expected,(int)page.through()),page.events().stream().map(ScaleEventStream.Entry::sequence).toList());
                    assertTrue(page.bytes()<=4096);assertTrue(page.events().size()<=24);
                    assertEquals(page,s.recover(token));
                    if(!page.events().isEmpty()){assertEquals(ScaleEventStream.Receipt.ACCEPTED,s.receipt(token,page.through()));expected=page.through();}
                }
                assertTrue(s.retainedEvents()<=128);assertTrue(s.retainedBytes()<=20480);
            }
            while(expected<s.sequence()){var page=s.page(token);assertFalse(page.events().isEmpty());s.receipt(token,page.through());expected=page.through();}
            assertEquals(oracle.size(),expected);
        }
    }
    @Test void ownerConfinementIsDeterministicWithoutSleeps() throws Exception {
        var s=stream(2,320);var failure=new AtomicReference<Throwable>();
        var thread=new Thread(()->{try{visual(s,1);}catch(IllegalStateException ex){failure.set(ex);}});
        thread.start();thread.join();assertInstanceOf(IllegalStateException.class,failure.get());assertEquals(0,s.sequence());
    }
    @Test void terminalAcknowledgementNeverSharesEventCursor(){
        var s=stream(10,1600);var token=s.subscribe(1,1,0);
        var execution=new RpgSkillEngine.ExecutionIdentity(s.identity().authority(),1,1,1);
        var transition=new RpgSkillEngine.ExecutionTransition(execution,RpgSkillEngine.ExecutionPhase.NORMAL,"forest","thunder",
                new com.projetok.domain.entity.Position(1,2),0,32,32,2,RpgSkillEngine.ExecutionReason.NONE);
        s.lifecycle(transition);var page=s.page(token);s.receipt(token,page.through());
        assertEquals(1,s.pendingTerminals(token));assertEquals(ScaleEventStream.Receipt.INVALID,s.terminalReceipt(token,execution,2));
        assertEquals(List.of(transition),s.terminalPage(token));
        assertEquals(ScaleEventStream.Receipt.INVALID,s.terminalReceipt(token,execution,1));
        assertEquals(ScaleEventStream.Receipt.ACCEPTED,s.terminalReceipt(token,execution,2));assertEquals(0,s.pendingTerminals(token));
        assertEquals(page.through(),s.page(token).through());
    }
    @Test void contextGenerationAndAuthorityNeverAcceptOldConsumer(){
        var old=stream(10,1600);var token=old.subscribe(1,1,0);combat(old);
        for(var identity:List.of(new ScaleEventStream.Identity(old.identity().authority(),2,1),
                new ScaleEventStream.Identity(old.identity().authority(),1,2),
                new ScaleEventStream.Identity(UUID.randomUUID(),1,1))){
            var next=new ScaleEventStream(identity,2);next.bind(1,1);
            assertEquals(ScaleEventStream.Status.STALE,next.page(token).status());
            assertEquals(ScaleEventStream.Receipt.STALE,next.receipt(token,1));assertEquals(0,next.sequence());
        }
        assertEquals(1,old.sequence());
    }
    @Test void mandatoryByteRetentionAndRepeatedTerminalCyclesStayFinite(){
        var s=stream(200,160);var token=s.subscribe(1,1,0);
        for(int i=0;i<4;i++)combat(s);
        assertEquals(2,s.retainedEvents());assertFalse(s.promotionBlocked());
        assertEquals(1,s.page(token).lostThrough());
        var healthy=stream(100,16000);var observer=healthy.subscribe(1,1,0);
        for(int n=1;n<=100;n++){
            var execution=new RpgSkillEngine.ExecutionIdentity(healthy.identity().authority(),1,1,n);
            var terminal=new RpgSkillEngine.ExecutionTransition(execution,RpgSkillEngine.ExecutionPhase.CANCELADA,"forest","thunder",
                    new com.projetok.domain.entity.Position(1,2),0,32,1,2,RpgSkillEngine.ExecutionReason.REMOVAL);
            healthy.lifecycle(terminal);healthy.receipt(observer,healthy.page(observer).through());
            assertEquals(1,healthy.terminalPage(observer).size());
            assertEquals(ScaleEventStream.Receipt.ACCEPTED,healthy.terminalReceipt(observer,execution,2));
            assertEquals(ScaleEventStream.Receipt.DUPLICATE,healthy.terminalReceipt(observer,execution,2));
        }
        assertFalse(healthy.promotionBlocked());assertEquals(0,healthy.pendingTerminals(observer));
    }

    @Test void allocationSampleAndSlowConsumerSaturationAcrossProfiles(){
        var bean=(com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();
        assertTrue(bean.isThreadAllocatedMemorySupported());bean.setThreadAllocatedMemoryEnabled(true);
        for(int c:List.of(2,5,10,20,30,50)){
            var s=new ScaleEventStream(new ScaleEventStream.Identity(UUID.randomUUID(),1,1),c);
            for(int id=1;id<=c;id++){s.bind(id,id);s.subscribe(id,id,0);}
            int retention=Math.max(512,256*c),emissions=retention*4;
            long start=bean.getThreadAllocatedBytes(Thread.currentThread().getId());
            visual(s,emissions);
            long allocated=bean.getThreadAllocatedBytes(Thread.currentThread().getId())-start;
            assertEquals(retention,s.retainedEvents());assertTrue(s.retainedBytes()<=160*retention);
            assertFalse(s.promotionBlocked(),"Somente visuais perdidos; nenhum obrigatério certificado");
            System.out.println("SCALE004 allocations C="+c+" emitted="+emissions+" retained="+s.retainedEvents()
                    +" retainedLogicalBytes="+s.retainedBytes()+" allocatedBytes="+allocated);
            s.close();
        }
    }

}
