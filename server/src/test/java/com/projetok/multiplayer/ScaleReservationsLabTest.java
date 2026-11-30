package com.projetok.multiplayer;

import com.projetok.domain.network.SessionCapacity;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Separação H/C sem abrir sockets nem admitir participantes no transporte operacional. */
class ScaleReservationsLabTest {
    @Test void everyCapacitySupportsCAdmittedPlusHPendingAndReleasesEverything(){
        for(int c=2;c<=50;c++){
            var limits=new ScaleLaboratoryLimits(new SessionCapacity(c));
            try(var pool=new ScaleReservations(limits,()->0)){
                var admitted=new ArrayList<ScaleReservations.Lease>();
                for(int i=0;i<c;i++){var lease=pool.acquire();assertNotNull(lease);assertTrue(lease.admit());admitted.add(lease);}
                var pending=new ArrayList<ScaleReservations.Lease>();
                for(int i=0;i<Math.min(c,4);i++){var lease=pool.acquire();assertNotNull(lease);pending.add(lease);}
                assertEquals(new ScaleReservations.Usage(c+limits.negotiations(),limits.negotiations(),c),pool.usage());
                assertNull(pool.acquire());assertFalse(pending.get(0).admit());
                admitted.get(0).close();assertTrue(pending.get(0).admit());
                assertEquals(c,pool.usage().sessions());
                pool.close();pool.close();
                admitted.forEach(ScaleReservations.Lease::close);pending.forEach(ScaleReservations.Lease::close);
                assertEquals(new ScaleReservations.Usage(0,0,0),pool.usage());assertNull(pool.acquire());
            }
        }
    }

    @Test void absoluteDeadlineCannotBeRenewedAndDoesNotExpireAdmittedSession(){
        var time=new AtomicLong(17);
        var limits=new ScaleLaboratoryLimits(new SessionCapacity(5));
        try(var pool=new ScaleReservations(limits,time::get)){
            var admitted=pool.acquire();assertTrue(admitted.admit());
            var pending=pool.acquire();time.addAndGet(limits.negotiationNanos()-1);
            pool.expireNegotiations();assertEquals(2,pool.usage().sockets());
            time.incrementAndGet();assertFalse(pending.admit());
            assertEquals(new ScaleReservations.Usage(1,0,1),pool.usage());
            var expired=pool.acquire();time.addAndGet(limits.negotiationNanos());pool.expireNegotiations();
            assertFalse(expired.admit());assertEquals(new ScaleReservations.Usage(1,0,1),pool.usage());
        }
    }

    @Test void concurrentCloseReturnsOnlyOneReservationAndPoolsStayIndependent()throws Exception{
        var limits=new ScaleLaboratoryLimits(new SessionCapacity(2));
        try(var pool=new ScaleReservations(limits,()->0);var other=new ScaleReservations(limits,()->0)){
            var lease=pool.acquire();assertTrue(lease.admit());
            var start=new CountDownLatch(1);var finished=new CountDownLatch(2);
            Runnable close=()->{try{start.await();lease.close();}catch(InterruptedException e){Thread.currentThread().interrupt();}finally{finished.countDown();}};
            var a=new Thread(close);var b=new Thread(close);a.start();b.start();start.countDown();
            assertTrue(finished.await(2,TimeUnit.SECONDS));a.join(2000);b.join(2000);
            assertFalse(lease.admit());assertEquals(new ScaleReservations.Usage(0,0,0),pool.usage());
            var p1=other.acquire();var p2=other.acquire();assertNotNull(p1);assertNotNull(p2);assertNull(other.acquire());
            assertEquals(new ScaleReservations.Usage(0,0,0),pool.usage());
        }
    }
}
