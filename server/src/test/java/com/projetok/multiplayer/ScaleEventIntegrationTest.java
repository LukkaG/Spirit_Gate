package com.projetok.multiplayer;

import com.projetok.domain.network.SessionCapacity;
import com.projetok.rpg.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

/** Integra captura antes da janela legada e lifecycle real, sem transporte SCALE. */
class ScaleEventIntegrationTest {
    @ParameterizedTest @ValueSource(ints={2,5,10,20,30,50})
    void simultaneousVolleyIsCompleteAndOrderedForEveryProfile(int capacity){
        var world=RpgSessionWorld.scaleLaboratory(new SessionCapacity(capacity),Collections.nCopies(capacity,"aetheri"),20);
        var stream=world.laboratoryEvents();
        for(int id=1;id<=capacity;id++)assertTrue(world.joinLaboratory(id,"Arqueiro "+id));
        var token=stream.subscribe(1,1,0);
        for(int id=1;id<=capacity;id++){
            assertTrue(world.gameplay(id,new GameplayProtocol.Request(1,GameplayProtocol.Operation.CHOOSE_DOMAIN,"bow_long")));
            assertTrue(world.skill(id,new SkillProtocol.Request(2,5,0,0,0,0)));
        }
        var events=new ArrayList<ScaleEventStream.Entry>();
        while(events.size()<7*capacity){var page=stream.page(token);assertFalse(page.events().isEmpty());events.addAll(page.events());stream.receipt(token,page.through());}
        assertEquals(7*capacity,events.size());assertEquals(7L*capacity,world.observeLaboratory().skillEventsEmitted());
        for(int i=0;i<events.size();i++)assertEquals(i+1,events.get(i).sequence());
        for(int id=1;id<=capacity;id++){final int player=id;assertEquals(7,events.stream().filter(e->e.participant()==player&&e.generation()==player).count());}
        System.out.println("SCALE004 volley C="+capacity+" tickEvents="+events.size()+" bytes="+events.stream().mapToInt(ScaleEventStream.Entry::bytes).sum());
        world.closed();assertEquals(0,stream.retainedEvents());
    }
    @ParameterizedTest @ValueSource(ints={2,5,10,20,30,50})
    void simultaneousLifecycleKeepsPhysicalExecutionAndIndependentTerminalDebt(int capacity){
        var world=RpgSessionWorld.scaleLaboratory(new SessionCapacity(capacity),Collections.nCopies(capacity,"reaper"),20);
        for(int id=1;id<=capacity;id++)assertTrue(world.joinLaboratory(id,"Ceifador "+id));
        var stream=world.laboratoryEvents();var tokens=new ArrayList<ScaleEventStream.Consumer>();
        for(int id=1;id<=capacity;id++)tokens.add(stream.subscribe(id,id,0));
        var token=tokens.get(0);
        var initial=world.observeLaboratory();
        for(int id=1;id<=capacity;id++){
            assertTrue(world.gameplay(id,new GameplayProtocol.Request(1,GameplayProtocol.Operation.CHOOSE_DOMAIN,"thunder")));
            assertTrue(world.skill(id,new SkillProtocol.Request(2,5,0,0,0,0)));
        }
        for(int tick=0;tick<32;tick++)world.step();
        for(var participant:world.observeLaboratory().participants()){
            var before=initial.participants().get(participant.id()-1).state();
            assertEquals(before.x(),participant.state().x());assertEquals(before.y(),participant.state().y());
        }
        var facts=new ArrayList<ScaleEventStream.Entry>();
        while(true){var page=stream.page(token);if(page.events().isEmpty())break;facts.addAll(page.events());stream.receipt(token,page.through());}
        var transitions=facts.stream().filter(e->e.kind()==ScaleEventStream.Kind.LIFECYCLE).map(e->(RpgSkillEngine.ExecutionTransition)e.payload()).toList();
        assertEquals(capacity,transitions.stream().filter(t->t.phase()==RpgSkillEngine.ExecutionPhase.ATIVA).count());
        assertEquals(capacity,transitions.stream().filter(t->t.phase()==RpgSkillEngine.ExecutionPhase.NORMAL).count());
        assertEquals(capacity,stream.pendingTerminals(token));
        assertFalse(stream.promotionBlocked());
        for(var observer:tokens){
            while(true){var page=stream.page(observer);if(page.events().isEmpty())break;stream.receipt(observer,page.through());}
            while(!stream.terminalPage(observer).isEmpty())for(var terminal:stream.terminalPage(observer)){
                assertEquals(ScaleEventStream.Receipt.ACCEPTED,stream.terminalReceipt(observer,terminal.identity(),2));
                assertEquals(ScaleEventStream.Receipt.DUPLICATE,stream.terminalReceipt(observer,terminal.identity(),2));
            }
            assertEquals(0,stream.pendingTerminals(observer));
        }
        if(capacity<=32)assertFalse(stream.promotionBlocked());
        world.closed();
    }
    @Test void disconnectReentryAndShutdownCaptureCancellationBeforeUnbinding(){
        var world=RpgSessionWorld.scaleLaboratory(new SessionCapacity(2),List.of("reaper","reaper"),20);
        assertTrue(world.joinLaboratory(1,"Ceifador um"));assertTrue(world.joinLaboratory(2,"Ceifador dois"));
        var stream=world.laboratoryEvents();var token=stream.subscribe(2,2,0);
        assertTrue(world.gameplay(1,new GameplayProtocol.Request(1,GameplayProtocol.Operation.CHOOSE_DOMAIN,"thunder")));
        assertTrue(world.skill(1,new SkillProtocol.Request(2,5,0,0,0,0)));world.leave(1);
        assertTrue(stream.page(token).events().stream().anyMatch(e->e.payload() instanceof RpgSkillEngine.ExecutionTransition t&&t.phase()==RpgSkillEngine.ExecutionPhase.CANCELADA));
        assertTrue(world.joinLaboratory(3,"Ceifador novo"));
        assertTrue(world.gameplay(3,new GameplayProtocol.Request(1,GameplayProtocol.Operation.CHOOSE_DOMAIN,"thunder")));
        assertTrue(world.skill(3,new SkillProtocol.Request(2,5,0,0,0,0)));world.closed();
        assertFalse(stream.promotionBlocked());assertFalse(stream.losses().isEmpty());assertEquals(0,stream.retainedEvents());
    }
    @ParameterizedTest @ValueSource(ints={2,5,10,20,30,50})
    void arrowRainOverlapsVolleyWithoutChangingCooldownOrBlockingSlowObserver(int capacity){
        var world=RpgSessionWorld.scaleLaboratory(new SessionCapacity(capacity),Collections.nCopies(capacity,"aetheri"),20);
        for(int id=1;id<=capacity;id++)assertTrue(world.joinLaboratory(id,"Arqueiro "+id));
        var stream=world.laboratoryEvents();var fast=stream.subscribe(1,1,0);var slow=stream.subscribe(2,2,0);
        for(var player:world.observeLaboratory().participants()){
            int id=player.id();float x=player.state().x()+25,y=player.state().y();
            assertTrue(world.gameplay(id,new GameplayProtocol.Request(1,GameplayProtocol.Operation.CHOOSE_DOMAIN,"bow_long")));
            assertTrue(world.skill(id,new SkillProtocol.Request(2,3,0,0,x,y)));
            assertTrue(world.skill(id,new SkillProtocol.Request(3,5,0,0,0,0)));
            assertFalse(world.skill(id,new SkillProtocol.Request(4,5,0,0,0,0)),"Cooldown real");
        }
        long peak=stream.sequence(),windowPeak=0,previous=0;var window=new ArrayDeque<Long>();
        for(int tick=0;tick<=90;tick++){
            while(true){var page=stream.page(fast);if(page.events().isEmpty())break;stream.receipt(fast,page.through());}
            long count=stream.sequence()-previous;previous=stream.sequence();peak=Math.max(peak,count);
            window.addLast(count);if(window.size()>30)window.removeFirst();windowPeak=Math.max(windowPeak,window.stream().mapToLong(Long::longValue).sum());
            if(tick<90)world.step();
        }
        assertEquals(ScaleEventStream.Status.READY,stream.page(slow).status());
        assertFalse(stream.promotionBlocked());assertTrue(stream.sequence()>=8L*capacity);
        System.out.println("SCALE004 mixed C="+capacity+" total="+stream.sequence()+" peakTick="+peak+" peak30="+windowPeak);
        world.closed();
    }

}
