package com.projetok.multiplayer;

import java.util.*;
import com.projetok.rpg.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Custo isolado da busca com cursor no head; dados sintéticos não comprovam taxa legal de emissão ou TCP. */
class ScalePageSearchCostTest {
    private static volatile ScaleEventStream.Page sink;
    @Test void measureEmptyPageSearchAtThreeRetainedSizesWithoutChangingAcknowledgements(){
        for(int retained:List.of(0,52,512)){
            try(var stream=new ScaleEventStream(new ScaleEventStream.Identity(UUID.randomUUID(),1,1),2)){
                stream.bind(1,1);stream.bind(2,2);for(int sequence=1;sequence<=retained;sequence++)stream.visual(new RpgSkillEngine.Event(sequence,sequence,1,"aetheri_5",140,300,220,300));
                var consumers=List.of(stream.subscribe(1,1,stream.sequence()),stream.subscribe(2,2,stream.sequence()));
                for(int warm=0;warm<1000;warm++)for(var consumer:consumers)sink=stream.page(consumer);
                long start=System.nanoTime(),maximum=0;int rounds=5000;
                for(int round=0;round<rounds;round++){long before=System.nanoTime();for(var consumer:consumers)sink=stream.page(consumer);maximum=Math.max(maximum,System.nanoTime()-before);}
                long elapsed=System.nanoTime()-start;assertEquals(retained,stream.retainedEvents());assertEquals(retained,sink.through());assertTrue(sink.events().isEmpty());
                System.out.println("SCALE004B_LOOKUP "+ScaleWorkloadMain.json(Map.of("capacity",2,"retained",retained,"rounds",rounds,"elapsedNs",elapsed,"meanPerConsumerNs",elapsed/(2L*rounds),"maxRoundNs",maximum)));
            }
        }
    }
}
