package com.projetok.multiplayer;

import java.math.BigInteger;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Confere a classificação física das bordas, inclusive limites inclusivos e overflow. */
class ScaleBoundaryHistogramTest {
    @Test void has253BucketsAndExclusiveSentinel(){
        assertEquals(254,ScaleBoundaryHistogram.EDGES.size());
        assertEquals(BigInteger.ONE.shiftLeft(63),ScaleBoundaryHistogram.EDGES.get(253));
        assertEquals(252,ScaleBoundaryHistogram.bucket(Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class,()->ScaleBoundaryHistogram.bucket(-1));
    }
    @Test void everyBoundarySeparatesAdjacentIntegers(){
        for(int index=1;index<253;index++){
            long edge=ScaleBoundaryHistogram.EDGES.get(index).longValueExact();
            assertEquals(index-1,ScaleBoundaryHistogram.bucket(edge-1));
            assertEquals(index,ScaleBoundaryHistogram.bucket(edge));
        }
    }
    @Test void inclusiveContractLimitsNeverShareOverflowBucket(){
        for(long limit:new long[]{500000,1000000,2000000,3330000})
            assertEquals(ScaleBoundaryHistogram.bucket(limit)+1,ScaleBoundaryHistogram.bucket(limit+1));
        assertEquals(ScaleBoundaryHistogram.bucket(33332999)+1,ScaleBoundaryHistogram.bucket(33333000));
    }
    @Test void randomDurationsBelongToTheirIntervals(){
        var random=new SplittableRandom(54);
        for(int n=0;n<10000;n++){
            long value=random.nextLong()&Long.MAX_VALUE;int bucket=ScaleBoundaryHistogram.bucket(value);
            var integer=BigInteger.valueOf(value);
            assertTrue(ScaleBoundaryHistogram.EDGES.get(bucket).compareTo(integer)<=0);
            assertTrue(integer.compareTo(ScaleBoundaryHistogram.EDGES.get(bucket+1))<0);
        }
    }
}
