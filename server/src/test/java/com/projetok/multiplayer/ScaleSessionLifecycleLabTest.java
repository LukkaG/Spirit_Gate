package com.projetok.multiplayer;

import com.projetok.domain.network.SessionCapacity;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Reservas, mundo e mailbox integrados em memória; nenhuma interface de transporte. */
class ScaleSessionLifecycleLabTest {
    private static SessionCharacterSelection selection(int id){return new SessionCharacterSelection("Jogador "+id,"reaper","none","none");}

    @Test void admissionFailureForeignLeaseExpiryAndRepeatedAdmissionCannotLeakOrStealResources(){
        var clock=new AtomicLong();
        try(var lab=new ScaleSessionLaboratory(new SessionCapacity(2),Collections.nCopies(2,"reaper"),clock::get);
            var other=new ScaleSessionLaboratory(new SessionCapacity(2),Collections.nCopies(2,"reaper"),clock::get)){
            var foreign=other.begin();assertNull(lab.admit(foreign,1,selection(1)));
            assertEquals(new ScaleReservations.Usage(1,1,0),other.usage());foreign.close();
            var lease=lab.begin();var first=lab.admit(lease,1,selection(1));assertNotNull(first);
            assertNull(lab.admit(lease,2,selection(2)));assertEquals(new ScaleReservations.Usage(1,0,1),lab.usage());
            var invalid=lab.begin();assertNull(lab.admit(invalid,1,selection(1)));
            assertEquals(new ScaleReservations.Usage(1,0,1),lab.usage());assertEquals(1,lab.observe().participants().size());
            var timeout=lab.begin();clock.addAndGet(2_000_000_000L);assertNull(lab.admit(timeout,2,selection(2)));
            assertEquals(new ScaleReservations.Usage(1,0,1),lab.usage());
            lab.leave(first);lab.leave(first);assertEquals(new ScaleReservations.Usage(0,0,0),lab.usage());
        }
    }

    @Test void hundredJoinCommandLeaveCyclesKeepIdentityAndResourcesIsolated(){
        var clock=new AtomicLong();
        try(var lab=new ScaleSessionLaboratory(new SessionCapacity(5),Collections.nCopies(5,"reaper"),clock::get)){
            ScaleCommandMailbox.Token old=null;java.util.UUID previous=null;
            for(int id=1;id<=100;id++){
                var token=lab.admit(lab.begin(),id,selection(id));assertNotNull(token);
                var identity=lab.observe().participants().get(0).state().identity().id();assertNotEquals(previous,identity);previous=identity;
                if(old!=null){lab.leave(old);assertEquals(ScaleCommandMailbox.Offer.STALE,lab.offer(old,new Protocol.Intent(1,Protocol.Action.MOVE,1,0)));}
                assertEquals(ScaleCommandMailbox.Offer.ACCEPTED,lab.offer(token,new Protocol.Intent(1,Protocol.Action.MOVE,1,0)));
                float x=lab.observe().participants().get(0).state().x();clock.addAndGet(33_333_333);
                assertEquals(1,lab.step().applied());assertTrue(lab.observe().participants().get(0).state().x()>x);
                lab.leave(token);lab.leave(token);assertTrue(lab.observe().participants().isEmpty());
                assertEquals(new ScaleReservations.Usage(0,0,0),lab.usage());old=token;
            }
            var pending=lab.begin();var admitted=lab.admit(lab.begin(),101,selection(101));assertNotNull(admitted);
            lab.close();lab.close();pending.close();
            assertTrue(lab.observe().participants().isEmpty());assertEquals(new ScaleReservations.Usage(0,0,0),lab.usage());
            assertNull(lab.begin());assertThrows(IllegalStateException.class,lab::step);
        }
    }

    @Test void externalLeaseCloseIsReconciledBeforeAnyQueuedWorldCommand()throws Exception{
        try(var lab=new ScaleSessionLaboratory(new SessionCapacity(2),Collections.nCopies(2,"reaper"),()->0)){
            var lease=lab.begin();var token=lab.admit(lease,1,selection(1));assertNotNull(token);
            assertEquals(ScaleCommandMailbox.Offer.ACCEPTED,lab.offer(token,new Protocol.Intent(1,Protocol.Action.MOVE,1,0)));
            var reader=new Thread(lease::close);reader.start();reader.join(2000);assertFalse(reader.isAlive());
            assertEquals(new ScaleReservations.Usage(0,0,0),lab.usage());
            assertEquals(0,lab.step().applied());assertTrue(lab.observe().participants().isEmpty());
            assertEquals(ScaleCommandMailbox.Offer.STALE,lab.offer(token,new Protocol.Intent(2,Protocol.Action.MOVE,1,0)));
            assertNotNull(lab.admit(lab.begin(),2,selection(2)));
        }
    }

    @Test void tokensCannotLeaveOrCommandAnotherLaboratoryWithSameParticipantAndGeneration(){
        try(var a=new ScaleSessionLaboratory(new SessionCapacity(2),Collections.nCopies(2,"reaper"),()->0);
            var b=new ScaleSessionLaboratory(new SessionCapacity(2),Collections.nCopies(2,"reaper"),()->0)){
            var first=a.admit(a.begin(),1,selection(1));var second=b.admit(b.begin(),1,selection(1));
            assertNotEquals(first,second);assertEquals(first.participant(),second.participant());
            assertEquals(first.generation(),second.generation());
            assertEquals(ScaleCommandMailbox.Offer.STALE,b.offer(first,new Protocol.Intent(1,Protocol.Action.MOVE,1,0)));
            b.leave(first);assertEquals(1,b.observe().participants().size());
            assertEquals(new ScaleReservations.Usage(1,0,1),b.usage());
            assertEquals(0,b.step().applied());
            assertEquals(ScaleCommandMailbox.Offer.ACCEPTED,b.offer(second,new Protocol.Intent(1,Protocol.Action.MOVE,1,0)));
            assertEquals(1,b.step().applied());assertEquals(1,a.observe().participants().size());
        }
    }
}
