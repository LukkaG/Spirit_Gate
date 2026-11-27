package com.projetok.multiplayer;

import com.projetok.domain.entity.Position;
import com.projetok.rpg.RpgSkillEngine;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static com.projetok.multiplayer.PresentationProtocol.*;
import static org.junit.jupiter.api.Assertions.*;

/** Reconciliação determinística: corpo é uma decisão visual, nunca resultado de combate. */
class PresentationConsumerTest {
    private static final UUID AUTHORITY=new UUID(11,17);
    private static final String HASH="a".repeat(64);
    private static final List<PresentationSnapshot.Participant> ROSTER=List.of(new PresentationSnapshot.Participant(1,1));
    private static PresentationConsumer consumer(){return new PresentationConsumer(new Proof(AUTHORITY,1,30));}
    private static PresentationCutCodec.Active active(long execution,long sample){
        return new PresentationCutCodec.Active(new PresentationCutCodec.Key(1,1,execution),new Position(140,300),0,32,sample,1);
    }
    /** Fixtures G/K coerentes; o codec já é coberto separadamente por roundtrips/validações hostis. */
    private static PresentationCutCodec.Decoded cut(long context,long id,int flags,List<PresentationCutCodec.Active> active,
            List<PresentationCutCodec.Receipt> receipts,List<PresentationSnapshot.Participant> roster){
        var h=new Header(AUTHORITY,context,id,100+id,Math.max(2,id),HASH,"forest",flags,(flags&FULL)!=0?0:1);
        var actors=roster.stream().map(p->new Protocol.Actor(p.id(),"Ator",140,300,100,100,400,0,false)).toList();
        var g=new GameplayProtocol.State(HASH,new Protocol.CombatState(new Protocol.SessionState(new Protocol.State(h.tick(),actors),List.of()),List.of()),new GameplayProtocol.Sheet(Map.of(),Map.of()));
        var k=new SkillProtocol.State(HASH,h.tick(),List.of(),List.of(0,0,0,0,0),0,false);
        return new PresentationCutCodec.Decoded(h,g,k,roster,active,receipts);
    }
    private static PresentationCutCodec.Decoded activeCut(long id,long execution,long sample){return cut(1,id,FULL|RESET_BASELINE,List.of(active(execution,sample)),List.of(),ROSTER);}

    @Test void freshnessUsesOriginalReceiptRatherThanApplicationOrDuplicateTime(){
        var c=consumer();var first=activeCut(1,1,0);
        assertNotNull(c.apply(first,0,249_000_000));assertTrue(c.view(249_999_999).bodyMasked(1));
        assertNull(c.apply(first,249_999_999,249_999_999));
        assertFalse(c.view(250_000_000).bodyMasked(1));assertEquals(PresentationConsumer.Reason.STALE,c.view(250_000_000).reason());
        assertNull(c.apply(first,251_000_000,251_000_000));assertFalse(c.view(251_000_000).bodyMasked(1));
        assertNotNull(c.apply(activeCut(2,1,1),252_000_000,252_000_000));assertTrue(c.view(252_000_000).bodyMasked(1));
        var delayed=consumer();delayed.apply(first,0,251_000_000);assertFalse(delayed.view(251_000_000).bodyMasked(1));
    }

    @Test void deadlineAndGlobalTickNeverFabricateTerminalOrMutatePhysicalActor(){
        var c=consumer();var first=activeCut(1,1,31);var applied=c.apply(first,0,0);
        assertEquals(31,c.view(0).projections().get(0).ageTicks()); // global tick é101, start é0.
        assertTrue(c.view(33_333_333).bodyMasked(1));assertFalse(c.view(33_333_334).bodyMasked(1));
        assertTrue(applied.resolved().isEmpty());assertTrue(first.receipts().isEmpty());
        assertEquals(140,first.gameplay().combat().session().world().actors().get(0).x());
        assertEquals(300,first.gameplay().combat().session().world().actors().get(0).y());
    }

    @Test void frozenSampleDoesNotAdvanceButFreshnessStillExpires(){
        var c=consumer();c.apply(cut(1,1,FULL|RESET_BASELINE|FROZEN,List.of(active(1,31)),List.of(),ROSTER),0,0);
        assertEquals(31,c.view(249_000_000).projections().get(0).ageTicks());
        assertFalse(c.view(250_000_000).bodyMasked(1));
    }

    @ParameterizedTest @ValueSource(ints={0,1,2,3,4})
    void exactTerminalPreservesOutcomeAndDoesNotRemoveNextExecution(int reason){
        var c=consumer();c.apply(activeCut(1,1,0),0,0);
        var terminal=new PresentationCutCodec.Receipt(active(1,0).key(),reason==0,reason,32,2);
        var result=c.apply(cut(1,2,FULL|RESET_BASELINE,List.of(active(2,5)),List.of(terminal),ROSTER),1,1);
        assertEquals(List.of(terminal),result.resolved());assertTrue(c.view(1).bodyMasked(1));
        assertEquals(2,c.view(1).projections().get(0).key().execution());
        var repeat=c.apply(cut(1,3,FULL,List.of(active(2,6)),List.of(terminal),ROSTER),2,2);
        assertTrue(repeat.resolved().isEmpty());assertEquals(2,c.view(2).projections().get(0).key().execution());
    }

    @Test void departedActorReceiptStillResolvesObservedExecution(){
        var c=consumer();c.apply(activeCut(1,1,0),0,0);
        var terminal=new PresentationCutCodec.Receipt(active(1,0).key(),false,2,4,2);
        var applied=c.apply(cut(1,2,FULL,List.of(),List.of(terminal),List.of()),1,1);
        assertEquals(List.of(terminal),applied.resolved());assertTrue(c.view(1).projections().isEmpty());
    }

    @Test void terminalNeverSeenDoesNotReenactAndCannotBeReopened(){
        var c=consumer();var terminal=new PresentationCutCodec.Receipt(active(1,0).key(),true,0,32,2);
        var result=c.apply(cut(1,1,FULL|RESET_BASELINE,List.of(),List.of(terminal),ROSTER),0,0);
        assertTrue(result.resolved().isEmpty());assertNull(c.apply(activeCut(2,1,0),1,1));
        assertEquals(PresentationConsumer.Reason.INCONSISTENT,c.view(1).reason());assertFalse(c.view(1).bodyMasked(1));
    }

    @Test void absenceWithoutReceiptFailsVisibleAndDoesNotAdvanceAck(){
        var c=consumer();var first=c.apply(activeCut(1,1,0),0,0);var ack=first.acknowledgement();
        assertNull(c.apply(cut(1,2,FULL,List.of(),List.of(),ROSTER),1,1));
        assertFalse(c.view(1).bodyMasked(1));assertEquals(PresentationConsumer.Reason.INCONSISTENT,c.view(1).reason());
        assertEquals(ack,c.acknowledgementForRetry());assertEquals(1,c.view(1).cut().header().cut());
    }

    @Test void recycledParticipantGenerationAndOldTerminalAreIndependent(){
        var c=consumer();c.apply(activeCut(1,20,0),0,0);
        var generationTwo=List.of(new PresentationSnapshot.Participant(1,2));
        var fresh=new PresentationCutCodec.Active(new PresentationCutCodec.Key(1,2,1),new Position(140,300),0,32,1,2);
        var oldTerminal=new PresentationCutCodec.Receipt(active(20,0).key(),false,3,1,2);
        c.apply(cut(1,2,FULL,List.of(fresh),List.of(oldTerminal),generationTwo),1,1);
        assertEquals(fresh.key(),c.view(1).projections().get(0).key());
        c.apply(cut(1,3,FULL,List.of(fresh),List.of(oldTerminal),generationTwo),2,2);
        assertEquals(2,c.view(2).projections().get(0).key().generation());
    }

    @Test void degradedCutPreservesLastEligibleAckAndRequiresFreshContextBaseline(){
        var c=consumer();var ack=c.apply(activeCut(1,1,0),0,0).acknowledgement();
        var d=c.apply(cut(1,2,DEGRADED|ACK_INELIGIBLE,List.of(),List.of(),ROSTER),1,1);
        assertNull(d.acknowledgement());assertFalse(c.view(1).bodyMasked(1));assertEquals(ack,c.acknowledgementForRetry());
        c.apply(activeCut(3,1,1),2,2);assertFalse(c.view(2).bodyMasked(1));
        c.apply(cut(2,4,FULL|RESET_BASELINE,List.of(active(1,3)),List.of(),ROSTER),3,3);
        assertTrue(c.view(3).bodyMasked(1));assertEquals(2,c.acknowledgementForRetry().context());
    }

    @Test void malformedAndIncompleteSignalsRestoreWithoutAdvancingAck(){
        for(var reason:List.of(PresentationConsumer.Reason.MALFORMED,PresentationConsumer.Reason.INCOMPLETE)) {
            var c=consumer();var ack=c.apply(activeCut(1,1,0),0,0).acknowledgement();
            c.invalidate(reason);assertFalse(c.view(1).bodyMasked(1));assertEquals(reason,c.view(1).reason());
            long diagnostics=c.view(1).diagnostics();c.invalidate(reason);assertEquals(diagnostics,c.view(1).diagnostics());
            assertEquals(ack,c.acknowledgementForRetry());
        }
    }

    @Test void contextsWithSameHashDoNotReviveMemoryAndWrongAuthorityCannotHide(){
        var c=consumer();c.apply(activeCut(1,1,0),0,0);
        c.apply(cut(2,2,FULL|RESET_BASELINE,List.of(),List.of(),ROSTER),1,1);
        c.apply(cut(3,3,FULL|RESET_BASELINE,List.of(),List.of(),ROSTER),2,2);
        assertNull(c.apply(activeCut(1,1,0),3,3));assertFalse(c.view(3).bodyMasked(1));
        var other=new PresentationConsumer(new Proof(new UUID(1,2),1,30));
        assertNull(other.apply(activeCut(1,1,0),0,0));assertNull(other.acknowledgementForRetry());assertFalse(other.view(0).bodyMasked(1));
    }

    @Test void futureReceiptAndRegressingSampleNeverGainFreshness(){
        var c=consumer();assertNull(c.apply(activeCut(1,1,0),1,0));assertNull(c.acknowledgementForRetry());
        c.apply(activeCut(1,1,5),1,1);var previous=c.acknowledgementForRetry();
        assertNull(c.apply(activeCut(2,1,4),2,2));assertEquals(previous,c.acknowledgementForRetry());assertFalse(c.view(2).bodyMasked(1));
    }

    @Test void otherThreadCannotApplyOrAcknowledgeAndDisconnectIsFinal()throws Exception {
        var c=consumer();var ack=c.apply(activeCut(1,1,0),0,0).acknowledgement();
        var wrong=CompletableFuture.runAsync(()->assertThrows(IllegalStateException.class,()->c.apply(activeCut(2,1,1),1,1)));
        wrong.get(2,TimeUnit.SECONDS);assertEquals(ack,c.acknowledgementForRetry());assertTrue(c.view(1).bodyMasked(1));
        c.disconnect();assertNull(c.acknowledgementForRetry());assertNull(c.apply(activeCut(2,1,1),1,1));
        assertFalse(c.view(1).bodyMasked(1));assertEquals(PresentationConsumer.Reason.DISCONNECTED,c.view(1).reason());
    }

    @Test void incompleteRealAssemblyNeverAppliesOrAcknowledgesAndExpiryHasExplicitSignal()throws Exception {
        var source=activeCut(1,1,0);
        var execution=new RpgSkillEngine.ExecutionTransition(new RpgSkillEngine.ExecutionIdentity(AUTHORITY,1,1,1),
                RpgSkillEngine.ExecutionPhase.ATIVA,"forest","thunder",new Position(140,300),0,32,0,1,RpgSkillEngine.ExecutionReason.NONE);
        var snapshot=new PresentationSnapshot(AUTHORITY,1,1,101,2,HASH,"forest",false,PresentationSnapshot.Coverage.FULL,
                PresentationSnapshot.Reason.NONE,source.gameplay(),source.skills(),ROSTER,
                List.of(new PresentationSnapshot.OrderedTransition(execution,1)),List.of());
        var parts=PresentationCutCodec.encode(snapshot,true,true);var assembly=new PresentationCutCodec.Assembly();var c=consumer();
        for(int i=0;i<parts.size()-1;i++){assertNull(assembly.offer(parts.get(i),0));assertNull(c.acknowledgementForRetry());}
        var complete=assembly.offer(parts.get(parts.size()-1),0);assertNotNull(complete);
        assertNull(c.acknowledgementForRetry());var applied=c.apply(complete,0,0);assertTrue(c.view(0).bodyMasked(1));
        var secondSource=activeCut(2,1,0);
        var later=new PresentationSnapshot(AUTHORITY,1,2,102,2,HASH,"forest",false,PresentationSnapshot.Coverage.FULL,
                PresentationSnapshot.Reason.NONE,secondSource.gameplay(),secondSource.skills(),ROSTER,
                List.of(new PresentationSnapshot.OrderedTransition(execution,1)),List.of());
        assertNull(assembly.offer(PresentationCutCodec.encode(later,true,true).get(0),100));
        assertTrue(assembly.expire(500_000_100));c.invalidate(PresentationConsumer.Reason.INCOMPLETE);
        assertEquals(PresentationConsumer.Reason.INCOMPLETE,c.view(500_000_100).reason());
        assertFalse(c.view(500_000_100).bodyMasked(1));assertEquals(applied.acknowledgement(),c.acknowledgementForRetry());
    }

    @Test void simultaneousParticipantsCleanOnlyTheExactExecution(){
        var c=consumer();var roster=List.of(new PresentationSnapshot.Participant(1,1),new PresentationSnapshot.Participant(2,1));
        var second=new PresentationCutCodec.Active(new PresentationCutCodec.Key(2,1,1),new Position(140,300),0,32,3,2);
        c.apply(cut(1,1,FULL|RESET_BASELINE,List.of(active(1,3),second),List.of(),roster),0,0);
        assertTrue(c.view(0).bodyMasked(1));assertTrue(c.view(0).bodyMasked(2));
        var terminal=new PresentationCutCodec.Receipt(active(1,0).key(),false,1,4,3);
        c.apply(cut(1,2,FULL,List.of(second),List.of(terminal),roster),1,1);
        assertFalse(c.view(1).bodyMasked(1));assertTrue(c.view(1).bodyMasked(2));
        assertEquals(second.key(),c.view(1).projections().get(0).key());
    }
}
