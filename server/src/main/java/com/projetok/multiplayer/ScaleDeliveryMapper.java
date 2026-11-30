package com.projetok.multiplayer;

import java.io.IOException;
import java.util.*;
import com.projetok.rpg.ScaleEventStream;

/** Converte referências do único histórico no owner, retirando payloads não destinados antes do writer. */
final class ScaleDeliveryMapper {
    private ScaleDeliveryMapper() { }
    static ScalePageCodec.Page events(ScaleEventStream stream,ScaleEventStream.Consumer consumer,
            ScaleProtocol.Contract contract,ScaleProtocol.Destination destination)throws IOException {
        var page=stream.page(consumer);if(page.status()!=ScaleEventStream.Status.READY)throw new IOException("Observação SCALE indisponível");
        return map(stream,consumer,page,contract,destination);
    }
    static ScalePageCodec.Page map(ScaleEventStream stream,ScaleEventStream.Consumer consumer,ScaleEventStream.Page page,
            ScaleProtocol.Contract contract,ScaleProtocol.Destination destination)throws IOException {
        var events=new ArrayList<ScalePageCodec.Event>();long skippedFrom=0,skippedThrough=0;
        for(var entry:page.events()){
            if(!stream.destined(consumer,entry)){if(skippedFrom==0)skippedFrom=entry.sequence();skippedThrough=entry.sequence();continue;}
            if(skippedFrom!=0){events.add(skip(destination,skippedFrom,skippedThrough));skippedFrom=0;}
            events.add(ScalePageCodec.from(entry));
        }
        if(skippedFrom!=0)events.add(skip(destination,skippedFrom,skippedThrough));
        return new ScalePageCodec.Page(contract.identity(),destination,page.after(),page.through(),stream.delivery(consumer).head(),events,List.of(),false);
    }
    private static ScalePageCodec.Event skip(ScaleProtocol.Destination d,long first,long last){return new ScalePageCodec.Event(first,0,d.participant(),d.generation(),3,new ScalePageCodec.NotDestined(last));}
}
