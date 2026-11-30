package com.projetok.rpg;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import com.projetok.domain.entity.Position;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Recuperação finita com relógio determinístico e oráculos independentes de recibo. */
class ScaleRecoveryPolicyTest {
    private static ScaleEventStream stream(int c,int count,int bytes,AtomicLong clock){
        var s=new ScaleEventStream(new ScaleEventStream.Identity(UUID.randomUUID(),1,1),c,count,bytes,clock::get);
        for(int id=1;id<=c;id++)s.bind(id,id);return s;
    }
    private static void visual(ScaleEventStream s){ScaleEventStreamTest.visual(s,1);}
    private static RpgSkillEngine.ExecutionTransition transition(ScaleEventStream s,long n,RpgSkillEngine.ExecutionPhase phase){
        return new RpgSkillEngine.ExecutionTransition(new RpgSkillEngine.ExecutionIdentity(s.identity().authority(),1,1,n),
                phase,"forest","thunder",new Position(1,2),0,32,phase==RpgSkillEngine.ExecutionPhase.ATIVA?0:32,
                phase==RpgSkillEngine.ExecutionPhase.ATIVA?1:2,
                phase==RpgSkillEngine.ExecutionPhase.CANCELADA?RpgSkillEngine.ExecutionReason.REMOVAL:RpgSkillEngine.ExecutionReason.NONE);
    }
    private static void drain(ScaleEventStream s,ScaleEventStream.Consumer token){
        while(true){var p=s.page(token);assertEquals(ScaleEventStream.Status.READY,p.status());
            if(p.events().isEmpty())break;assertEquals(ScaleEventStream.Receipt.ACCEPTED,s.receipt(token,p.through()));}
        while(!s.terminalPage(token).isEmpty())for(var t:s.terminalPage(token))
            assertEquals(ScaleEventStream.Receipt.ACCEPTED,s.terminalReceipt(token,t.identity(),2));
    }
    @Test void replayWithHistorySucceedsButDuplicatePartialAckAndReplayNeverRenewDeadline(){
        var clock=new AtomicLong();var s=stream(2,100,16000,clock);var a=s.subscribe(1,1,0);
        for(int n=0;n<25;n++)visual(s);var p=s.recover(a);assertSame(p,s.recover(a));
        clock.set(4_000_000_000L);assertEquals(ScaleEventStream.Receipt.ACCEPTED,s.receipt(a,24));
        assertEquals(ScaleEventStream.Receipt.DUPLICATE,s.receipt(a,24));s.recover(a);
        clock.set(5_000_000_000L);assertEquals(ScaleEventStream.Status.IRRECOVERABLE,s.recover(a).status());
        var loss=s.losses().get(0);assertEquals(24,loss.acknowledged());assertEquals(25,loss.head());
        assertEquals(ScaleEventStream.LossReason.DEADLINE,loss.reason());assertEquals(0,loss.lostFrom());
        assertEquals(ScaleEventStream.Receipt.GAP,s.receipt(a,25));assertFalse(s.promotionBlocked());
        s.disconnect(a);s.disconnect(a);assertEquals(1,s.lossCount());
        var b=s.subscribe(1,1,24);assertNotEquals(a.nonce(),b.nonce());drain(s,b);
        clock.addAndGet(6_000_000_000L);assertEquals(ScaleEventStream.Status.READY,s.page(b).status());
        visual(s);clock.addAndGet(4_999_999_999L);drain(s,b);assertEquals(1,s.lossCount());
    }
    @Test void historyLossClosesOnlyOneOfThirtyAndRecordsUnfulfilledTerminalWithoutFakeAck(){
        var s=stream(30,2,320,new AtomicLong());var observers=new ArrayList<ScaleEventStream.Consumer>();
        for(int id=1;id<=30;id++)observers.add(s.subscribe(id,id,0));
        var slow=observers.get(0);s.lifecycle(transition(s,1,RpgSkillEngine.ExecutionPhase.NORMAL));
        s.terminalPage(slow); // Oferecido não significa confirmado.
        for(var token:observers.subList(1,30))drain(s,token);
        visual(s);for(var token:observers.subList(1,30))drain(s,token);
        visual(s);assertEquals(List.of(slow),s.irrecoverable());
        var loss=s.losses().get(0);assertEquals(0,loss.acknowledged());assertEquals(1,loss.mandatoryLost());
        assertEquals(1,loss.lostFrom());assertEquals(1,loss.lostThrough());assertEquals(1,loss.terminals().size());
        assertEquals(0,s.pendingTerminals(slow));assertEquals(ScaleEventStream.Receipt.GAP,s.terminalReceipt(slow,transition(s,1,RpgSkillEngine.ExecutionPhase.NORMAL).identity(),2));
        for(var token:observers.subList(1,30))drain(s,token);assertFalse(s.promotionBlocked());
        s.disconnect(slow);s.unbind(1);s.bind(31,31);var replacement=s.subscribe(31,31,s.sequence());
        assertNotEquals(slow,replacement);assertEquals(ScaleEventStream.Receipt.STALE,s.receipt(slow,3));
        assertEquals(ScaleEventStream.Status.READY,s.page(replacement).status());
    }
    @Test void terminalDeadlineCannotBeHiddenByEventReceiptsAndOldTerminalsCannotConfirmNewExecution(){
        var clock=new AtomicLong();var s=stream(2,100,16000,clock);var token=s.subscribe(1,1,0);
        var t=transition(s,1,RpgSkillEngine.ExecutionPhase.CANCELADA);s.lifecycle(t);
        s.receipt(token,s.page(token).through());s.terminalPage(token);
        clock.set(5_000_000_000L);assertEquals(ScaleEventStream.Status.IRRECOVERABLE,s.page(token).status());
        assertEquals(1,s.losses().get(0).terminals().size());assertEquals(1,s.losses().get(0).acknowledged());
        assertEquals(ScaleEventStream.Receipt.GAP,s.terminalReceipt(token,t.identity(),2));
    }
    @Test void disconnectAfterAcknowledgedAnnouncementRecordsFutureTerminalAsUnfulfilled(){
        var s=stream(2,100,16000,new AtomicLong());var token=s.subscribe(2,2,0);
        var announcement=transition(s,1,RpgSkillEngine.ExecutionPhase.ATIVA);s.lifecycle(announcement);drain(s,token);
        assertEquals(0,s.pendingTerminals(token));assertEquals(1,s.page(token).through());
        s.disconnect(token);s.disconnect(token);assertEquals(1,s.lossCount());
        var loss=s.losses().get(0);assertEquals(1,loss.acknowledged());assertEquals(1,loss.head());
        assertEquals(Set.of(announcement.identity()),loss.announced());assertTrue(loss.terminals().isEmpty());
        assertEquals(ScaleEventStream.LossReason.DISCONNECT,loss.reason());assertFalse(s.promotionBlocked());
    }
    @Test void simultaneousAndAccumulatedTerminalsRespectBudgetAndReserveAnnouncedExecutions(){
        for(int c:List.of(30,50)){
            var s=stream(c,12800,2048000,new AtomicLong());var observers=new ArrayList<ScaleEventStream.Consumer>();
            for(int id=1;id<=c;id++)observers.add(s.subscribe(id,id,0));
            var slow=observers.get(0);
            for(int n=1;n<=c;n++)s.lifecycle(transition(s,n,RpgSkillEngine.ExecutionPhase.ATIVA));
            for(int n=1;n<=c;n++)s.lifecycle(transition(s,n,RpgSkillEngine.ExecutionPhase.NORMAL));
            assertEquals(c,s.pendingTerminals(slow));assertTrue(s.losses().isEmpty());
            for(var token:observers.subList(1,c))drain(s,token);
            for(int n=c+1;n<=s.terminalBudget();n++){
                s.lifecycle(transition(s,n,RpgSkillEngine.ExecutionPhase.ATIVA));
                s.lifecycle(transition(s,n,RpgSkillEngine.ExecutionPhase.CANCELADA));
                for(var token:observers.subList(1,c))drain(s,token);
            }
            assertEquals(s.terminalBudget(),s.pendingTerminals(slow));
            long next=s.terminalBudget()+1;s.lifecycle(transition(s,next,RpgSkillEngine.ExecutionPhase.ATIVA));
            assertEquals(List.of(slow),s.irrecoverable());assertEquals(s.terminalBudget(),s.losses().get(0).terminals().size());
            s.lifecycle(transition(s,next,RpgSkillEngine.ExecutionPhase.NORMAL));
            for(var token:observers.subList(1,c))drain(s,token);
            assertEquals(ScaleEventStream.Receipt.GAP,s.terminalReceipt(slow,transition(s,1,RpgSkillEngine.ExecutionPhase.NORMAL).identity(),2));
            assertFalse(s.promotionBlocked());assertEquals(1,s.lossCount());s.close();assertEquals(0,s.retainedBytes());
        }
    }
    @Test void captureIntegrityRemainsSystemicAndLossDiagnosticsRemainFinite(){
        var s=stream(2,1,160,new AtomicLong());
        for(int n=1;n<=20;n++){var token=s.subscribe(1,1,s.sequence());visual(s);visual(s);s.disconnect(token);}
        assertEquals(20,s.lossCount());assertEquals(2,s.losses().size());
        s.visual(new RpgSkillEngine.Event(1,0,999,"x",0,0,0,0));
        assertTrue(s.promotionBlocked());assertEquals(1L,s.failures().get(ScaleEventStream.Failure.CAPTURE));
    }
}
