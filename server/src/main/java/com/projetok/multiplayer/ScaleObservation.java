package com.projetok.multiplayer;

import java.util.*;
import java.util.concurrent.atomic.*;

/** Observador diagnóstico opt-in e finito; nunca altera o prazo da recuperação. */
final class ScaleObservation {
    static final boolean ENABLED=Boolean.getBoolean("spiritgate.scale.observe");
    private record Entry(String kind,ScaleProtocol.Identity context,ScaleProtocol.Destination destination,
            long cycle,long atNs,long durationNs,long value,String reason) { }
    private final AtomicReferenceArray<Entry> entries=new AtomicReferenceArray<>(ENABLED?32768:0);
    private final AtomicInteger sequence=new AtomicInteger();

    /** Publica uma observação; overflow invalida a evidência em vez de sobrescrever falhas. */
    void add(String kind,ScaleProtocol.Contract contract,ScaleProtocol.Destination destination,
            long cycle,long atNs,long durationNs,long value,String reason){
        if(!ENABLED||contract==null||destination==null)return;
        int index=sequence.getAndIncrement();
        if(index<entries.length())entries.set(index,new Entry(kind,contract.identity(),destination,cycle,atNs,durationNs,value,reason));
    }

    /** Exporta fora do owner; o leitor deve aguardar quiescência para obter o conjunto final. */
    Map<String,Object> snapshot(){
        var rows=new ArrayList<Map<String,Object>>();
        for(int i=0;i<Math.min(sequence.get(),entries.length());i++){
            var e=entries.get(i);if(e==null)continue;
            rows.add(Map.ofEntries(Map.entry("kind",e.kind()),Map.entry("authority",e.context().authority().toString()),
                    Map.entry("context",e.context().context()),Map.entry("generation",e.context().generation()),
                    Map.entry("participant",e.destination().participant()),Map.entry("destinationGeneration",e.destination().generation()),
                    Map.entry("cycle",e.cycle()),Map.entry("atNs",e.atNs()),Map.entry("durationNs",e.durationNs()),
                    Map.entry("value",e.value()),Map.entry("reason",e.reason())));
        }
        return Map.of("version","scale-observation-v1","overflow",sequence.get()>entries.length(),"rows",rows);
    }
}
