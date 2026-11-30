package com.projetok.multiplayer;

import com.projetok.domain.network.SessionCapacity;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Testes de ordem determinística; tempos simulados não homologam o SLA em carga real. */
class ScaleMailboxLabTest {
    @Test void boundedMailboxesPreserveFifoRotateFirstSessionAndDoNotStarveOthers(){
        var clock=new AtomicLong();
        try(var scheduler=new ScaleCommandMailbox(new ScaleLaboratoryLimits(new SessionCapacity(3)),clock::get)){
            var order=new ArrayList<String>();
            for(int p=1;p<=3;p++){
                var token=scheduler.register(p);int participant=p;
                for(int j=0;j<8;j++){int sequence=j;assertEquals(ScaleCommandMailbox.Offer.ACCEPTED,
                        scheduler.offer(token,()->order.add(participant+":"+sequence)));}
                assertEquals(ScaleCommandMailbox.Offer.FULL,scheduler.offer(token,()->fail("Comando recusado aplicado")));
            }
            assertEquals(24,scheduler.pending());clock.set(33_333_333);
            var first=scheduler.drainTick();assertEquals(12,first.applied());assertEquals(33_333_333,first.maximumAgeNanos());
            assertEquals(List.of("1:0","1:1","1:2","1:3","2:0","2:1","2:2","2:3","3:0","3:1","3:2","3:3"),order);
            clock.set(66_666_666);var second=scheduler.drainTick();assertEquals(12,second.applied());
            assertEquals(List.of("2:4","2:5","2:6","2:7","3:4","3:5","3:6","3:7","1:4","1:5","1:6","1:7"),order.subList(12,24));
            assertTrue(second.maximumAgeNanos()<100_000_000);assertEquals(0,scheduler.pending());
        }
    }

    @Test void fiftySessionsStayBoundedAtFourHundredQueuedAndTwoHundredPerTick(){
        try(var scheduler=new ScaleCommandMailbox(new ScaleLaboratoryLimits(new SessionCapacity(50)),()->0)){
            var executed=new int[50];
            for(int p=1;p<=50;p++){
                int index=p-1;var token=scheduler.register(p);
                for(int i=0;i<8;i++)assertEquals(ScaleCommandMailbox.Offer.ACCEPTED,scheduler.offer(token,()->executed[index]++));
            }
            assertEquals(400,scheduler.pending());assertEquals(200,scheduler.drainTick().applied());
            for(int count:executed)assertEquals(4,count);
            assertEquals(200,scheduler.drainTick().applied());for(int count:executed)assertEquals(8,count);
        }
    }

    @Test void staleTokenCannotExecuteOrRemoveReplacementAndShutdownRejectsOffers(){
        var scheduler=new ScaleCommandMailbox(new ScaleLaboratoryLimits(new SessionCapacity(2)),()->0);
        var old=scheduler.register(1);scheduler.offer(old,()->fail("Sessão removida executou"));scheduler.remove(old);
        var next=scheduler.register(1);assertNotEquals(old,next);
        assertEquals(ScaleCommandMailbox.Offer.STALE,scheduler.offer(old,()->fail("Token antigo")));
        scheduler.remove(old);var actions=new ArrayList<Integer>();
        assertEquals(ScaleCommandMailbox.Offer.ACCEPTED,scheduler.offer(next,()->actions.add(1)));
        assertEquals(1,scheduler.drainTick().applied());assertEquals(List.of(1),actions);
        scheduler.offer(next,()->fail("Após shutdown"));scheduler.close();scheduler.close();
        assertEquals(0,scheduler.pending());assertEquals(ScaleCommandMailbox.Offer.CLOSED,scheduler.offer(next,()->{}));
        assertEquals(0,scheduler.drainTick().applied());
    }

    @Test void readerCanOfferButCannotDispatchWorldWork()throws Exception{
        try(var scheduler=new ScaleCommandMailbox(new ScaleLaboratoryLimits(new SessionCapacity(2)),()->0)){
            var token=scheduler.register(1);var count=new int[1];var error=new AtomicReference<Throwable>();
            var reader=new Thread(()->{try{
                assertEquals(ScaleCommandMailbox.Offer.ACCEPTED,scheduler.offer(token,()->count[0]++));
                assertThrows(IllegalStateException.class,scheduler::drainTick);
            }catch(Throwable failure){error.set(failure);}});
            reader.start();reader.join(2000);assertFalse(reader.isAlive());assertNull(error.get());assertEquals(0,count[0]);
            scheduler.drainTick();assertEquals(1,count[0]);
        }
    }
}
