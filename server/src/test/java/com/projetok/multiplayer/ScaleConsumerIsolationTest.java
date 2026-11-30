package com.projetok.multiplayer;

import com.projetok.domain.network.SessionCapacity;
import com.projetok.rpg.ScaleEventStream;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Trinta participantes reais em memória; referência encerra manualmente o mesmo ator no mesmo tick. */
class ScaleConsumerIsolationTest {
    private static SessionCharacterSelection selection(int id){
        return new SessionCharacterSelection("Jogador "+id,"reaper","none","none");
    }
    private static void drain(ScaleEventStream stream,ScaleEventStream.Consumer token){
        while(true){var p=stream.page(token);assertEquals(ScaleEventStream.Status.READY,p.status());
            if(p.events().isEmpty())break;assertEquals(ScaleEventStream.Receipt.ACCEPTED,stream.receipt(token,p.through()));}
        while(!stream.terminalPage(token).isEmpty())for(var t:stream.terminalPage(token))
            assertEquals(ScaleEventStream.Receipt.ACCEPTED,stream.terminalReceipt(token,t.identity(),2));
    }
    @Test void cancellationThatExhaustsAnotherConsumersHistoryIsReconciledBeforeDispatch(){
        var clock=new AtomicLong();
        try(var lab=new ScaleSessionLaboratory(new SessionCapacity(2),Collections.nCopies(2,"reaper"),clock::get)){
            var a=lab.admit(lab.begin(),1,selection(1));var b=lab.admit(lab.begin(),2,selection(2));
            var old=lab.events().subscribe(1,1,0);
            lab.offer(a,new GameplayProtocol.Request(1,GameplayProtocol.Operation.CHOOSE_DOMAIN,"thunder"));
            lab.offer(a,new SkillProtocol.Request(2,5,0,0,0,0));lab.step();
            clock.set(4_000_000_000L);var recent=lab.events().subscribe(2,2,lab.events().sequence());
            for(int n=0;n<512;n++)lab.events().visual(new com.projetok.rpg.RpgSkillEngine.Event(n,1,1,"thunder_1",0,0,0,0));
            assertEquals(List.of(old),lab.events().irrecoverable());
            assertEquals(ScaleEventStream.Status.READY,lab.events().page(recent).status());
            assertEquals(ScaleCommandMailbox.Offer.ACCEPTED,lab.offer(b,new Protocol.Intent(1,Protocol.Action.MOVE,1,0)));
            // Remover A cancela thunder_5; o cancelamento elimina o primeiro evento ainda devido a B.
            assertEquals(0,lab.step().applied());assertTrue(lab.observe().participants().isEmpty());
            assertEquals(2,lab.events().lossCount());assertEquals(new ScaleReservations.Usage(0,0,0),lab.usage());
            assertEquals(ScaleCommandMailbox.Offer.STALE,lab.offer(b,new Protocol.Intent(2,Protocol.Action.MOVE,1,0)));
            assertFalse(lab.events().promotionBlocked());
        }
    }
    @Test void historyLostDuringAnotherActorsCommandPreventsTheNextActorsCast(){
        try(var lab=new ScaleSessionLaboratory(new SessionCapacity(2),Collections.nCopies(2,"aetheri"),()->0)){
            var a=lab.admit(lab.begin(),1,new SessionCharacterSelection("Arqueiro um","aetheri","none","none"));
            var b=lab.admit(lab.begin(),2,new SessionCharacterSelection("Arqueiro dois","aetheri","none","none"));
            var slow=lab.events().subscribe(2,2,0);
            for(int n=0;n<512;n++)lab.events().visual(new com.projetok.rpg.RpgSkillEngine.Event(n,0,1,"aetheri_1",0,0,0,0));
            for(var token:List.of(a,b)){
                lab.offer(token,new GameplayProtocol.Request(1,GameplayProtocol.Operation.CHOOSE_DOMAIN,"bow_long"));
                lab.offer(token,new SkillProtocol.Request(2,5,0,0,0,0));
            }
            lab.step();assertEquals(1,lab.observe().participants().size());
            assertEquals(1,lab.observe().participants().get(0).id());assertEquals(7,lab.observe().skillEventsEmitted());
            assertEquals(slow,lab.events().losses().get(0).consumer());
            assertEquals(new ScaleReservations.Usage(1,0,1),lab.usage());assertFalse(lab.events().promotionBlocked());
        }
    }
    @Test void oneLostSessionReleasesResourcesAndOtherTwentyNineMatchAuthoritativeReference(){
        var clock=new AtomicLong();var profiles=Collections.nCopies(30,"reaper");
        try(var lab=new ScaleSessionLaboratory(new SessionCapacity(30),profiles,clock::get);
            var reference=new ScaleSessionLaboratory(new SessionCapacity(30),profiles,()->0)){
            var tokens=new ArrayList<ScaleCommandMailbox.Token>();var controls=new ArrayList<ScaleCommandMailbox.Token>();
            var consumers=new ArrayList<ScaleEventStream.Consumer>();
            for(int id=1;id<=30;id++){
                var token=lab.admit(lab.begin(),id,selection(id));assertNotNull(token);tokens.add(token);
                controls.add(reference.admit(reference.begin(),id,selection(id)));
                consumers.add(lab.events().subscribe(id,id,0));
            }
            for(int id=1;id<=30;id++){
                var domain=new GameplayProtocol.Request(1,GameplayProtocol.Operation.CHOOSE_DOMAIN,"thunder");
                var cast=new SkillProtocol.Request(2,5,0,0,0,0);
                assertEquals(ScaleCommandMailbox.Offer.ACCEPTED,lab.offer(tokens.get(id-1),domain));
                lab.offer(tokens.get(id-1),cast);reference.offer(controls.get(id-1),domain);reference.offer(controls.get(id-1),cast);
            }
            for(int tick=0;tick<150;tick++){
                clock.set(tick*33_333_333L);lab.step();reference.step();
                for(var consumer:consumers.subList(1,30))drain(lab.events(),consumer);
            }
            var slow=consumers.get(0);assertEquals(30,lab.observe().participants().size());
            assertEquals(30,lab.events().pendingTerminals(slow));
            // Um comando aceito da sessão perdida é descartado antes do dispatch.
            lab.offer(tokens.get(0),new Protocol.Intent(3,Protocol.Action.MOVE,1,0));
            reference.leave(controls.get(0));clock.set(5_000_000_000L);
            assertEquals(0,lab.step().applied());reference.step();
            assertEquals(29,lab.observe().participants().size());
            assertEquals(new ScaleReservations.Usage(29,0,29),lab.usage());
            var loss=lab.events().losses().get(0);assertEquals(slow,loss.consumer());assertEquals(0,loss.acknowledged());
            assertEquals(30,loss.terminals().size());assertEquals(ScaleEventStream.LossReason.DEADLINE,loss.reason());
            assertEquals(ScaleEventStream.Receipt.STALE,lab.events().receipt(slow,loss.head()));
            assertFalse(lab.events().promotionBlocked());
            for(int id=2;id<=30;id++){
                var move=new Protocol.Intent(3,Protocol.Action.MOVE,0,1);
                assertEquals(ScaleCommandMailbox.Offer.ACCEPTED,lab.offer(tokens.get(id-1),move));
                reference.offer(controls.get(id-1),move);
            }
            assertEquals(29,lab.step().applied());reference.step();
            for(int tick=0;tick<60;tick++){
                lab.step();reference.step();
                var actual=lab.observe();var expected=reference.observe();
                assertEquals(expected.tick(),actual.tick());assertEquals(expected.enemies(),actual.enemies());
                assertEquals(expected.combatEventsEmitted(),actual.combatEventsEmitted());
                assertEquals(expected.skillEventsEmitted(),actual.skillEventsEmitted());
                for(int i=0;i<29;i++){
                    var a=actual.participants().get(i);var b=expected.participants().get(i);
                    assertEquals(b.id(),a.id());assertEquals(b.state().x(),a.state().x());assertEquals(b.state().y(),a.state().y());
                    assertEquals(b.state().hp(),a.state().hp());assertEquals(b.state().coins(),a.state().coins());
                    assertEquals(b.skills(),a.skills());
                }
                for(var consumer:consumers.subList(1,30))drain(lab.events(),consumer);
            }
            lab.leave(tokens.get(0));assertEquals(29,lab.observe().participants().size());
            assertEquals(ScaleCommandMailbox.Offer.STALE,lab.offer(tokens.get(0),new Protocol.Intent(4,Protocol.Action.MOVE,1,0)));
            var replacement=lab.admit(lab.begin(),31,selection(31));assertNotNull(replacement);
            assertNotEquals(tokens.get(0),replacement);
            var fresh=lab.events().subscribe(31,31,lab.events().sequence());assertNotEquals(slow,fresh);
            assertEquals(30,lab.observe().participants().size());lab.leave(tokens.get(0));assertEquals(30,lab.observe().participants().size());
            lab.close();lab.close();assertEquals(new ScaleReservations.Usage(0,0,0),lab.usage());
            assertTrue(lab.observe().participants().isEmpty());assertEquals(0,lab.events().retainedBytes());
        }
    }
}
