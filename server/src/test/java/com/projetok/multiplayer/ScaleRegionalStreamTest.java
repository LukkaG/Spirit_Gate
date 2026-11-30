package com.projetok.multiplayer;

import java.util.*;
import com.projetok.rpg.*;
import com.projetok.domain.entity.Position;
import com.projetok.domain.network.SessionCapacity;
import com.projetok.studio.WorldContent;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Classificação regional no único histórico e captura privada de G/K/P reais, sem sockets ou imagens. */
class ScaleRegionalStreamTest {
    @Test void classificationCannotHideMandatoryFactsDestinedToObserver()throws Exception {
        var identity=new ScaleEventStream.Identity(UUID.randomUUID(),1,1);var stream=new ScaleEventStream(identity,2);
        stream.routeRegions(id->id==1?"forest":"village");stream.bind(1,1);stream.bind(2,2);
        var forest=stream.subscribeRegion(1,1,0,"forest");var village=stream.subscribeRegion(2,2,0,"village");
        stream.visual(new RpgSkillEngine.Event(1,1,2,"fire_1",200,300,220,300));
        stream.combat(new SharedRpgEncounter.Event(1,1,"HIT",1,1,1,10));
        var contract=new ScaleProtocol.Contract(new ScaleProtocol.Identity(identity.authority(),100,1),new byte[32],2,10);
        var page=ScaleDeliveryMapper.events(stream,forest,contract,new ScaleProtocol.Destination(1,1));
        assertEquals(List.of(3,1),page.events().stream().map(ScalePageCodec.Event::kind).toList());
        assertEquals(new ScalePageCodec.NotDestined(1),page.events().get(0).payload());
        assertEquals(1_000_001,((ScalePageCodec.Combat)page.events().get(1).payload()).enemy());
        assertEquals(2,page.through());assertEquals(ScaleEventStream.Receipt.ACCEPTED,stream.receipt(forest,2));
        var other=ScaleDeliveryMapper.events(stream,village,new ScaleProtocol.Contract(new ScaleProtocol.Identity(identity.authority(),200,1),new byte[32],2,10),new ScaleProtocol.Destination(2,2));
        assertEquals(List.of(0,3),other.events().stream().map(ScalePageCodec.Event::kind).toList());assertEquals(0,other.events().get(1).tick());
    }
    @Test void independentTerminalDebtAndSealedContextDoNotAffectOtherConsumer()throws Exception {
        var identity=new ScaleEventStream.Identity(UUID.randomUUID(),1,1);var stream=new ScaleEventStream(identity,2);
        stream.routeRegions(id->id==1?"forest":"village");stream.bind(1,1);stream.bind(2,2);
        var forest=stream.subscribeRegion(1,1,0,"forest");var village=stream.subscribeRegion(2,2,0,"village");
        var key=new RpgSkillEngine.ExecutionIdentity(identity.authority(),1,1,1);
        stream.lifecycle(new RpgSkillEngine.ExecutionTransition(key,RpgSkillEngine.ExecutionPhase.ATIVA,"forest","thunder",new Position(140,300),0,32,0,1,RpgSkillEngine.ExecutionReason.NONE));
        assertFalse(stream.seal(forest));stream.lifecycle(new RpgSkillEngine.ExecutionTransition(key,RpgSkillEngine.ExecutionPhase.NORMAL,"forest","thunder",new Position(140,300),0,32,32,2,RpgSkillEngine.ExecutionReason.NONE));
        assertEquals(1,stream.pendingTerminals(forest));assertEquals(0,stream.pendingTerminals(village));assertTrue(stream.terminalPage(village).isEmpty());
        stream.receipt(forest,stream.page(forest).through());stream.terminalPage(forest);stream.terminalReceipt(forest,key,2);assertTrue(stream.seal(forest));
        stream.visual(new RpgSkillEngine.Event(1,33,2,"fire_1",200,300,220,300));assertEquals(2,stream.delivery(forest).head());assertEquals(3,stream.delivery(village).head());
        stream.disconnect(forest);assertTrue(stream.losses().isEmpty());assertNotNull(stream.delivery(village));
    }
    @Test void actualRegionalStateKeepsPrivateRosterAndUsesRealContentHashAndGenerations()throws Exception {
        var content=WorldContent.baseline();var world=RpgSessionWorld.scaleLaboratory(new SessionCapacity(2),List.of("human","human"),20);world.scaleContent(content);
        assertTrue(world.joinLaboratory(1,"Primeiro"));assertTrue(world.joinLaboratory(2,"Segundo"));
        var state=world.scaleState(1);assertEquals(2,state.roster().size());assertEquals(content.hash(),state.skills().hash());
        String portal=content.bundle().scenes().portals().entrySet().stream().filter(e->e.getValue().startsWith("forest|")).findFirst().orElseThrow().getKey();
        assertTrue(world.request(1,new Protocol.WorldRequest(1,Protocol.WorldAction.TRAVEL,portal)));
        var first=world.scaleState(1);var second=world.scaleState(2);assertEquals(List.of(1),first.roster().stream().map(ScaleCutCodec.Roster::participant).toList());assertEquals(List.of(2),second.roster().stream().map(ScaleCutCodec.Roster::participant).toList());
        assertTrue(first.actors().stream().noneMatch(a->a.kind()==1));assertTrue(second.actors().stream().noneMatch(a->a.kind()==2));
        for(int id:List.of(1,2)){
            var snapshot=world.scaleState(id);var i=new ScaleProtocol.Identity(world.laboratoryEvents().identity().authority(),id,1);var c=new ScaleProtocol.Contract(i,HexFormat.of().parseHex(content.hash()),2,10);
            var d=new ScaleProtocol.Destination(id,id);var h=new ScaleProtocol.Part(i,1,snapshot.skills().tick(),world.laboratoryEvents().sequence(),c.hash(),world.region(id),1,0,0,0,1,1,d,new byte[]{0});
            assertEquals(snapshot,ScaleCutCodec.decode(ScaleCutCodec.encode(snapshot,h,c),h,c));
        }
        world.closed();
    }
    @Test void executionAfterSealedHeadCannotBecomeAnOldContextObligation(){
        var identity=new ScaleEventStream.Identity(UUID.randomUUID(),1,1);var stream=new ScaleEventStream(identity,2);
        stream.routeRegions(id->"forest");stream.bind(1,1);stream.bind(2,2);var first=stream.subscribeRegion(1,1,0,"forest");var second=stream.subscribeRegion(2,2,0,"forest");
        assertTrue(stream.seal(first));var key=new RpgSkillEngine.ExecutionIdentity(identity.authority(),2,2,1);
        stream.lifecycle(new RpgSkillEngine.ExecutionTransition(key,RpgSkillEngine.ExecutionPhase.ATIVA,"forest","thunder",new Position(140,300),0,32,0,1,RpgSkillEngine.ExecutionReason.NONE));
        assertEquals(0,stream.delivery(first).announced());assertEquals(1,stream.delivery(second).announced());stream.disconnect(first);assertTrue(stream.losses().isEmpty());assertEquals(1,stream.consumerCount());
    }
}
