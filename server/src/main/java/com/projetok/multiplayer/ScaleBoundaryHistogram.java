package com.projetok.multiplayer;

import java.math.BigInteger;
import java.util.*;

/** Bordas inteiras da SCALE-005.4; a última borda exclusiva é 2^63. */
final class ScaleBoundaryHistogram {
    static final String FORMAT="contract-boundary-v1";
    static final List<BigInteger> EDGES=edges();
    private ScaleBoundaryHistogram() { }

    /** Conserva as faixas logarítmicas e corta exatamente os limites aprovados. */
    private static List<BigInteger> edges(){
        var values=new TreeSet<BigInteger>();
        for(long n:new long[]{0,1,2,3,500001,1000001,2000001,3330001,33333000})values.add(BigInteger.valueOf(n));
        for(int exponent=2;exponent<63;exponent++)for(int part=0;part<4;part++)
            values.add(BigInteger.ONE.shiftLeft(exponent).add(BigInteger.valueOf(part).shiftLeft(exponent-2)));
        values.add(BigInteger.ONE.shiftLeft(63));return List.copyOf(values);
    }

    /** Busca sem alocação por atualização; o sentinela final nunca é convertido para long. */
    static int bucket(long nanos){
        if(nanos<0)throw new IllegalArgumentException("Duração negativa");
        int lo=0,hi=EDGES.size()-1;
        while(lo+1<hi){int mid=(lo+hi)>>>1;if(nanos<EDGES.get(mid).longValueExact())hi=mid;else lo=mid;}
        return lo;
    }
}
