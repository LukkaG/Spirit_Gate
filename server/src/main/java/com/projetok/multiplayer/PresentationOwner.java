package com.projetok.multiplayer;

import com.projetok.rpg.RpgSkillEngine;
import com.projetok.rpg.RpgSkillEngine.*;
import com.projetok.rpg.RpgWorld;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.projetok.multiplayer.PresentationSnapshot.*;

/**
 * Ownership opt-in do lifecycle. Só a thread da simulação modifica os registros; não faz I/O.
 * Até dois participantes e dois observadores, com dezoito reservas por observador. Sem histórico
 * crescente, retry ou recuperação de engine FAILED. ACK/publicação pertencem ao transporte futuro.
 */
final class PresentationOwner {
    private static final int MAX_PARTICIPANTS = 2, MAX_SLOTS = 18, MAX_TERMINALS = 16;
    private final UUID authority = UUID.randomUUID();
    private final Map<Integer, Binding> participants = new LinkedHashMap<>();
    private final Map<Integer, Observer> observers = new LinkedHashMap<>();
    private final Map<Integer, OrderedTransition> latest = new LinkedHashMap<>();
    private long generation, context, cut, frontier;
    private boolean exhausted, captureUnavailable;
    private Thread owner;

    /** Vínculo corrente fica fora de Session/RevisionCandidate, inclusive no retorno de um hash. */
    private static final class Binding {
        final RpgWorld world;
        final long generation;
        final ExecutionBinding engineBinding;
        boolean dead;
        Binding(RpgWorld world, long generation, ExecutionBinding engineBinding) {
            this.world=world; this.generation=generation; this.engineBinding=engineBinding;
        }
    }
    /** Reserva de ativo converte no mesmo slot para terminal; não depende de alocar novo slot. */
    private static final class Slot {
        OrderedTransition terminal;
        int references;
        boolean exposed;
    }
    private static final class Observer {
        final long context;
        final String region, hash;
        final Map<ExecutionIdentity, Slot> slots = new LinkedHashMap<>();
        boolean pressured;
        PresentationSnapshot lastCapture;
        Observer(long context, String region, String hash) {
            this.context=context; this.region=region; this.hash=hash;
        }
    }

    /** A construção pode ocorrer fora do owner; a primeira operação efetiva fixa a thread. */
    void requireOwner() {
        if (owner == null) owner=Thread.currentThread();
        else if (owner != Thread.currentThread()) throw new IllegalStateException("Captura fora do owner de apresentação");
    }

    /** Qualquer mutação física invalida ofertas anteriores, mesmo sem transição de skill ou tick novo. */
    void invalidateCaptures() {
        requireOwner();
        observers.values().forEach(observer->observer.lastCapture=null);
    }

    /** Recebe fatos imediatamente, com memória limitada e sem executar callbacks externos. */
    void accept(ExecutionTransition transition) {
        requireOwner();
        var identity=transition.identity();
        var binding=participants.get(identity.participant());
        if (binding==null || binding.generation!=identity.generation() || !authority.equals(identity.authority())) {
            exhausted=true; return;
        }
        var previous=latest.get(identity.participant());
        if (previous!=null && previous.execution().identity().equals(identity)
                && previous.execution().localVersion()>=transition.localVersion()) return;
        if (previous!=null && previous.execution().identity().generation()==identity.generation()
                && previous.execution().identity().execution()>identity.execution()) return;
        if (transition.phase()==ExecutionPhase.ATIVA) {
            if (exhausted) return;
            long due=latest.values().stream().filter(t->t.execution().phase()==ExecutionPhase.ATIVA).count();
            // Cada início consome uma fronteira e reserva outra para seu terminal, além dos já devidos.
            if (Long.MAX_VALUE-frontier<due+2) { exhausted=true; return; }
        } else if (previous==null || !previous.execution().identity().equals(identity)
                || previous.execution().phase()!=ExecutionPhase.ATIVA) {
            exhausted=true; return;
        }
        // Exaustão de cut/context/generation bloqueia anúncios novos, nunca terminais com crédito reservado.
        if (frontier==Long.MAX_VALUE) throw new IllegalStateException("Crédito terminal da fronteira violado");
        var ordered=new OrderedTransition(transition, ++frontier);
        latest.put(identity.participant(),ordered);
        if (transition.phase()!=ExecutionPhase.ATIVA)
            for (var observer:observers.values()) {
                var slot=observer.slots.get(identity);
                if (slot!=null) slot.terminal=ordered;
            }
    }

    /** Atualiza somente identidades e contextos; nunca avança ticks ou resolve impactos. */
    void reconcile(Map<Integer,RpgWorld> worlds, String hash, RpgSkillEngine engine, boolean force) {
        requireOwner();
        for (int id:List.copyOf(participants.keySet())) if (!worlds.containsKey(id)) depart(id,engine);
        // A identidade indisponível não pode repetir remove a cada consulta/cast depois de um respawn.
        // Conserva vínculos/slots antigos só para fechar terminais devidos e atender leave explícito.
        if (captureUnavailable) return;
        for (var entry:worlds.entrySet()) {
            int id=entry.getKey(); var world=entry.getValue(); var binding=participants.get(id);
            boolean dead=world.networkState().hp()<=0;
            if (force || binding==null || binding.world!=world || binding.dead&&!dead) {
                if (binding!=null) {
                    engine.remove(id);
                    engine.releaseExecution(binding.engineBinding);
                }
                if (generation==Long.MAX_VALUE || participants.size()>=MAX_PARTICIPANTS && binding==null) {
                    exhausted=true;captureUnavailable=true; continue;
                }
                long next=++generation;
                var engineBinding=new ExecutionBinding(authority,id,next,world);
                binding=new Binding(world,next,engineBinding);
                participants.put(id,binding);
                latest.remove(id);
                if (engine.readLifecycle().status()!=LifecycleStatus.FAILED && !engine.bindExecution(engineBinding)) exhausted=true;
                // Mudança de geração abandona explicitamente o contexto desse observador.
                observers.remove(id);
            }
            binding.dead=dead;
            String region=world.networkState().region();
            var observer=observers.get(id);
            if (observer==null || !observer.region.equals(region) || !observer.hash.equals(hash)) {
                if (context==Long.MAX_VALUE) { exhausted=true;captureUnavailable=true; continue; }
                observers.put(id,new Observer(++context,region,hash));
            }
        }
    }

    /** Leave abandona só seu contexto; o terminal do lançador continua devido aos demais. */
    void depart(int id,RpgSkillEngine engine) {
        requireOwner();
        var binding=participants.get(id);
        if (binding!=null) {
            engine.remove(id);
            engine.releaseExecution(binding.engineBinding);
            participants.remove(id);
        }
        observers.remove(id); latest.remove(id);
    }

    /** Captura coerente; a chamada não reserva ativos nem torna um corte elegível para ACK. */
    PresentationSnapshot capture(int id, long tick, String hash, boolean frozen,
            GameplayProtocol.State gameplay, SkillProtocol.State skills, RpgSkillEngine engine) {
        requireOwner();
        var observer=observers.get(id);
        if (observer==null) {
            if (!captureUnavailable) throw new IllegalArgumentException("Observador ausente");
            // Contexto zero é apenas diagnóstico indisponível; nunca chega ao wire.
            observer=new Observer(0,gameplay.combat().region(),hash);
        }
        var read=engine.readLifecycle();
        var reason=exhausted || cut==Long.MAX_VALUE ? Reason.IDENTITY_EXHAUSTED
                : read.status()==LifecycleStatus.FAILED ? Reason.ENGINE_FAILED
                : read.status()!=LifecycleStatus.READY ? Reason.RECONCILIATION
                : observer.pressured ? Reason.PRESSURE : Reason.NONE;
        if (cut==Long.MAX_VALUE) {exhausted=true;captureUnavailable=true;}
        long capturedCut=captureUnavailable?0:++cut;
        var active=new ArrayList<OrderedTransition>();
        var roster=new ArrayList<Participant>();
        for (var entry:participants.entrySet()) if (entry.getValue().world.networkState().region().equals(observer.region))
            roster.add(new Participant(entry.getKey(),entry.getValue().generation));
        if (reason==Reason.NONE) for (var execution:read.active()) if (execution.region().equals(observer.region)) {
            var start=latest.get(execution.identity().participant());
            if (start==null || !start.execution().identity().equals(execution.identity())) {
                reason=Reason.RECONCILIATION; active.clear(); break;
            }
            active.add(new OrderedTransition(execution,start.frontier()));
        }
        var terminals=observer.slots.values().stream().filter(slot->slot.terminal!=null).map(slot->slot.terminal).toList();
        var result=new PresentationSnapshot(authority,observer.context,capturedCut,tick,frontier,hash,
                observer.region,frozen,captureUnavailable?Coverage.UNAVAILABLE:reason==Reason.NONE?Coverage.FULL:Coverage.DEGRADED,
                reason,gameplay,skills,roster,active,terminals);
        observer.lastCapture=result;
        return result;
    }

    /**
     * Reserva antes de exposição. Corte obsoleto ou qualquer falta de capacidade é recusado por
     * inteiro; não trunca FULL. Cada descritor conserva sua referência até descarte ou poda.
     */
    boolean reserve(int id,PresentationSnapshot snapshot,RpgSkillEngine engine) {
        requireOwner();
        var observer=observers.get(id);
        if (observer==null || observer.lastCapture!=snapshot || exhausted
                || engine.readLifecycle().status()!=LifecycleStatus.READY
                || snapshot.coverage()!=Coverage.FULL || snapshot.frontier()!=frontier) return false;
        long additions=snapshot.active().stream().filter(a->!observer.slots.containsKey(a.execution().identity())).count();
        long terminals=observer.slots.values().stream().filter(slot->slot.terminal!=null).count();
        if (terminals>=MAX_TERMINALS || observer.slots.size()+additions>MAX_SLOTS) {
            observer.pressured=true; return false;
        }
        for (var active:snapshot.active()) observer.slots.computeIfAbsent(active.execution().identity(),key->new Slot()).references++;
        return true;
    }

    /** Proof é lido no owner durante admissão, antes de qualquer escrita do reader. */
    PresentationProtocol.Proof proof(int id,int hz) {
        requireOwner();var observer=observers.get(id);
        if(observer==null||captureUnavailable)return null;
        return new PresentationProtocol.Proof(authority,observer.context,hz);
    }
    /** Escrever todos os frames torna a exposição definitiva, mesmo após ACK de ATIVA. */
    void written(int id,PresentationSnapshot snapshot) {
        requireOwner();var observer=observers.get(id);
        if(observer==null||observer.context!=snapshot.context())return;
        for(var active:snapshot.active()) {
            var slot=observer.slots.get(active.execution().identity());if(slot!=null)slot.exposed=true;
        }
    }
    /** Remove só referências do descritor; nunca apaga reserva já exposta nem dívida de outro lote. */
    void discard(int id,PresentationSnapshot snapshot) {
        requireOwner();var observer=observers.get(id);
        if(observer==null||observer.context!=snapshot.context())return;
        for(var active:snapshot.active()) {
            var key=active.execution().identity();var slot=observer.slots.get(key);
            if(slot!=null&&slot.references>0) {
                slot.references--;
                if(slot.references==0&&!slot.exposed)observer.slots.remove(key,slot);
            }
        }
    }
    /** O transporte já validou descritor publicado; libera somente os terminais exatamente contidos nele. */
    void acknowledge(int id,long expectedContext,List<ExecutionIdentity> terminals) {
        requireOwner();var observer=observers.get(id);
        if(observer==null||observer.context!=expectedContext)return;
        for(var key:terminals) {
            var slot=observer.slots.get(key);if(slot!=null&&slot.terminal!=null)observer.slots.remove(key,slot);
        }
    }
    /** Pressão do ledger tem o mesmo fail-safe de novos anúncios, sem afetar engine ou sessões. */
    void pressure(int id,long expectedContext) {
        requireOwner();var observer=observers.get(id);if(observer!=null&&observer.context==expectedContext)observer.pressured=true;
    }
    /** Só retoma após drenagem real e writer ocioso comprovado pelo transporte. FAILED nunca é recuperado. */
    boolean recover(int id,long expectedContext,RpgSkillEngine engine) {
        requireOwner();var observer=observers.get(id);
        if(observer==null||observer.context!=expectedContext||!observer.pressured||!observer.slots.isEmpty()
                ||exhausted||captureUnavailable||engine.readLifecycle().status()!=LifecycleStatus.READY)return false;
        if(context==Long.MAX_VALUE){exhausted=true;captureUnavailable=true;return false;}
        observers.put(id,new Observer(++context,observer.region,observer.hash));return true;
    }
}
