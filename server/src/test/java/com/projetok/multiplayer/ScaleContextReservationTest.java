package com.projetok.multiplayer;

import com.projetok.domain.network.SessionCapacity;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Contexto usa o mesmo orçamento de negociação e a mesma sessão, com liberação idempotente. */
class ScaleContextReservationTest {
    @Test void contextNegotiationSharesBudgetAndCannotExtendItsAbsoluteDeadline(){
        var time=new AtomicLong();var pool=new ScaleReservations(new ScaleLaboratoryLimits(new SessionCapacity(2)),time::get);
        var first=pool.acquire();assertTrue(first.admit());var second=pool.acquire();assertTrue(second.admit());
        assertTrue(first.beginContext());assertTrue(second.beginContext());assertFalse(first.beginContext());assertNull(pool.acquire());
        assertEquals(new ScaleReservations.Usage(2,2,2),pool.usage());time.set(1_999_999_999L);assertTrue(first.acceptContext());
        assertEquals(new ScaleReservations.Usage(2,1,2),pool.usage());time.incrementAndGet();pool.expireNegotiations();
        assertFalse(second.acceptContext());assertEquals(new ScaleReservations.Usage(1,0,1),pool.usage());assertTrue(first.admitted());
        first.close();first.close();second.close();pool.close();assertEquals(new ScaleReservations.Usage(0,0,0),pool.usage());
    }
}
