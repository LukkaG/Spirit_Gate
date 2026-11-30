package com.projetok.multiplayer;

import com.projetok.domain.network.SessionCapacity;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/** Integra admissão e owner em memória; não implementa transporte nem exercício do Spirit Gate Lab. */
final class ScaleSessionLaboratory implements AutoCloseable {
    private record Session(ScaleCommandMailbox.Token token,ScaleReservations.Lease lease){}
    private final Thread owner=Thread.currentThread();
    private final RpgSessionWorld world;
    private final ScaleReservations reservations;
    private final ScaleCommandMailbox commands;
    private final Map<Integer,Session> sessions=new LinkedHashMap<>();
    private boolean closed;

    /** Mantém o mesmo owner para join, comandos, mundo e leave, com relógio de transporte separado. */
    ScaleSessionLaboratory(SessionCapacity capacity,List<String> profiles,LongSupplier clock){
        var limits=new ScaleLaboratoryLimits(capacity);
        world=RpgSessionWorld.scaleLaboratory(capacity,profiles,20,clock);
        reservations=new ScaleReservations(limits,clock);commands=new ScaleCommandMailbox(limits,clock);
    }
    private void requireOwner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("Fora do owner SCALE");}

    /** Apenas reserva negociação; ainda não cria ator nem mailbox. */
    ScaleReservations.Lease begin(){return reservations.acquire();}

    /** Falha de reserva, perfil ou spawn desfaz a tentativa sem remover sessão preexistente. */
    ScaleCommandMailbox.Token admit(ScaleReservations.Lease lease,int id,SessionCharacterSelection selection){
        requireOwner();if(lease==null||!reservations.owns(lease)||!lease.negotiating())return null;
        boolean joined=false,accepted=false;
        try{
            if(closed||!lease.admit())return null;
            if(!world.joinLaboratory(id,selection))return null;
            joined=true;if(!lease.admitted())return null;
            var token=commands.register(id);sessions.put(id,new Session(token,lease));
            accepted=true;return token;
        }finally{if(!accepted){if(joined)world.leave(id);lease.close();}}
    }

    /** Comandos continuam pedidos; somente o owner os entrega às regras reais do mundo. */
    ScaleCommandMailbox.Offer offer(ScaleCommandMailbox.Token token,Protocol.Intent command){
        return commands.offer(token,()->applyIfCurrent(token,()->world.accept(token.participant(),command)));
    }
    ScaleCommandMailbox.Offer offer(ScaleCommandMailbox.Token token,GameplayProtocol.Request command){
        return commands.offer(token,()->applyIfCurrent(token,()->world.gameplay(token.participant(),command)));
    }
    ScaleCommandMailbox.Offer offer(ScaleCommandMailbox.Token token,SkillProtocol.Request command){
        return commands.offer(token,()->applyIfCurrent(token,()->world.skill(token.participant(),command)));
    }
    /** Uma emissão durante o dispatch pode invalidar outro consumidor antes da sua vez. */
    private void applyIfCurrent(ScaleCommandMailbox.Token token,Runnable action){
        requireOwner();isolateConsumers();var session=sessions.get(token.participant());
        if(session!=null&&session.token().equals(token))action.run();
    }

    /** Uma visita por sessão/ciclo precede a simulação, sem mudar o loop legado. */
    ScaleCommandMailbox.Dispatch step(){
        requireOwner();if(closed)throw new IllegalStateException("Laboratório encerrado");
        reservations.expireNegotiations();
        // Reader só libera a reserva; remoção de ator e closures continua pertencendo ao owner.
        for(var session:List.copyOf(sessions.values()))if(!session.lease().admitted())leave(session.token());
        isolateConsumers();
        var result=commands.drainTick();world.step();isolateConsumers();return result;
    }

    /** Saída idempotente ligada à geração da mailbox, sem afetar reentrada posterior. */
    void leave(ScaleCommandMailbox.Token token){
        requireOwner();if(token==null)return;
        var session=sessions.get(token.participant());
        if(session==null||!session.token().equals(token))return;
        sessions.remove(token.participant());commands.remove(token);world.leave(token.participant());session.lease().close();
    }
    /** Encerra no owner somente sessões com falha individual, antes de consumir comandos pendentes. */
    private void isolateConsumers(){
        // Cada rodada que continua remove ao menos uma sessão: no máximo C rodadas.
        // Cancelar uma execução pode eliminar história de outro consumidor; estabilizar antes do dispatch.
        boolean removed;
        do{
            removed=false;
            for(var consumer:events().irrecoverable()){
                var session=sessions.get(consumer.participant());
                if(session!=null){leave(session.token());removed=true;}
            }
        }while(removed);
    }
    RpgSessionWorld.LaboratoryObservation observe(){requireOwner();return world.observeLaboratory();}
    com.projetok.rpg.ScaleEventStream events(){requireOwner();return world.laboratoryEvents();}
    ScaleReservations.Usage usage(){return reservations.usage();}
    /** Acesso de integração experimental, sempre pelo mesmo owner que criou o laboratório. */
    RpgSessionWorld world(){requireOwner();return world;}
    ScaleCommandMailbox.Offer offerAction(ScaleCommandMailbox.Token token,Runnable action){return commands.offer(token,()->applyIfCurrent(token,action));}
    void discard(ScaleCommandMailbox.Token token){requireOwner();commands.discard(token);}

    /** Atores e closures deixam de ser retidos; negociações ainda sem sessão também são liberadas. */
    @Override public void close(){
        requireOwner();if(closed)return;closed=true;
        for(var session:List.copyOf(sessions.values()))leave(session.token());
        commands.close();reservations.close();world.closed();
    }
}
