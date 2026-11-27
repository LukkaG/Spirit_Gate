package com.projetok.multiplayer;

import com.projetok.domain.entity.Position;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static com.projetok.multiplayer.PresentationProtocol.*;

/**
 * Reconciliação visual de um corte já remontado pelo codec. Um único owner de apresentação
 * aplica G/K/P e só então obtém o ACK. Não modifica ator, colisão, controle ou dano.
 */
public final class PresentationConsumer {
    public static final long FRESH_NANOS=250_000_000L;
    /** Motivos públicos fixos; nenhum diagnóstico contém payload, nome ou exception text. */
    public enum Reason { NO_BASELINE, NONE, STALE, DEGRADED, INCOMPLETE, MALFORMED, SCOPE, INCONSISTENT, DISCONNECTED }
    /** Projeção é só desenho: centro permanece separado do Actor físico recebido em G. */
    public record Projection(PresentationCutCodec.Key key,Position center,double ageTicks) { }
    /** Vista imutável limitada aos dois participantes; bodyMasked não significa intangibilidade. */
    public record View(PresentationCutCodec.Decoded cut,List<Projection> projections,Reason reason,long diagnostics) {
        public View {projections=List.copyOf(projections);}
        public boolean bodyMasked(int participant){return projections.stream().anyMatch(p->p.key().participant()==participant);}
    }
    /** Resultado único de aplicação, ainda sem qualquer promessa de renderização na tela. */
    public record Applied(PresentationCutCodec.Decoded cut,Ack acknowledgement,List<PresentationCutCodec.Receipt> resolved) {
        public Applied {resolved=List.copyOf(resolved);}
    }
    private record Watermark(long generation,long execution) { }
    private final Proof proof;
    private final Map<Integer,PresentationCutCodec.Active> known=new LinkedHashMap<>();
    private final Map<Integer,Watermark> resolved=new HashMap<>();
    private final AtomicReference<Thread> owner=new AtomicReference<>();
    private PresentationCutCodec.Decoded applied;
    private long received,diagnostics;
    private Reason reason=Reason.NO_BASELINE;
    private boolean needsReset,disconnected;
    private Ack lastEligibleAck;

    /** A instância pertence a uma conexão; nova autoridade exige nova instância. */
    public PresentationConsumer(Proof proof){this.proof=Objects.requireNonNull(proof);}
    private void requireOwner(){
        var current=Thread.currentThread();
        if(!owner.compareAndSet(null,current)&&owner.get()!=current)throw new IllegalStateException("Consumidor fora do owner de apresentação");
    }
    private void reason(Reason value){if(reason!=value){reason=value;if(value!=Reason.NONE&&diagnostics<Long.MAX_VALUE)diagnostics++;}}
    private Applied reject(){needsReset=true;known.clear();reason(Reason.INCONSISTENT);return null;}

    /**
     * Aplica somente corte novo completo. O timestamp é o recebimento original, nunca o
     * instante de repaint/aplicação. null significa que não houve nova aplicação ou ACK.
     */
    public Applied apply(PresentationCutCodec.Decoded next,long receivedNanos,long now){
        requireOwner();Objects.requireNonNull(next);
        if(disconnected)return null;
        var h=next.header();
        if(!h.authority().equals(proof.authority())||h.context()<proof.context()) {invalidate(Reason.SCOPE);return null;}
        if(receivedNanos>now){invalidate(Reason.MALFORMED);return null;}
        var before=applied==null?null:applied.header();
        if(before!=null) {
            if(h.context()<before.context()||h.context()==before.context()&&h.cut()<before.cut())return null;
            if(h.context()==before.context()&&h.cut()==before.cut()) {
                if(!h.equals(before))invalidate(Reason.MALFORMED);
                return null; // Duplicata não renova frescor, fase ou ACK de aplicação.
            }
            if(h.cut()<=before.cut()||h.tick()<before.tick()||h.frontier()<before.frontier())return reject();
            if(h.context()==before.context()&&(!h.hash().equals(before.hash())||!h.region().equals(before.region())))return reject();
        }
        boolean newContext=before==null||h.context()!=before.context();
        if(newContext&&(h.flags()&RESET_BASELINE)==0)return reject();
        var nextKnown=new LinkedHashMap<Integer,PresentationCutCodec.Active>();
        var nextResolved=new HashMap<Integer,Watermark>();
        if(!newContext){nextKnown.putAll(known);nextResolved.putAll(resolved);}
        boolean nextNeedsReset=!newContext&&needsReset;
        var roster=new HashMap<Integer,Long>();
        for(var p:next.roster())if(roster.put(p.id(),p.generation())!=null)return reject();
        if(roster.size()>2||next.active().size()>2||next.receipts().size()>18)return reject();
        nextResolved.entrySet().removeIf(e->!Objects.equals(roster.get(e.getKey()),e.getValue().generation()));
        var newlyResolved=new ArrayList<PresentationCutCodec.Receipt>();
        for(var terminal:next.receipts()) {
            var key=terminal.key();var old=nextKnown.get(key.participant());
            if(old!=null&&old.key().equals(key)){nextKnown.remove(key.participant());newlyResolved.add(terminal);}
            if(Objects.equals(roster.get(key.participant()),key.generation())) {
                var previous=nextResolved.get(key.participant());
                if(previous==null||key.execution()>previous.execution())nextResolved.put(key.participant(),new Watermark(key.generation(),key.execution()));
            }
        }
        nextKnown.entrySet().removeIf(e->!Objects.equals(roster.get(e.getKey()),e.getValue().key().generation()));
        var active=new LinkedHashMap<Integer,PresentationCutCodec.Active>();
        for(var execution:next.active()) {
            var key=execution.key();var terminal=nextResolved.get(key.participant());
            if(!Objects.equals(roster.get(key.participant()),key.generation())||active.put(key.participant(),execution)!=null
                    ||terminal!=null&&terminal.generation()==key.generation()&&key.execution()<=terminal.execution())return reject();
            var old=nextKnown.get(key.participant());
            if(old!=null&&old.key().equals(key)&&(!old.center().equals(execution.center())||old.start()!=execution.start()
                    ||old.deadline()!=execution.deadline()||old.transition()!=execution.transition()||execution.sample()<old.sample()))return reject();
        }
        if(h.full()) {
            // Início novo/ausência sem recibo não permite esquecer uma execução já observada.
            for(var old:nextKnown.values())if(!old.key().equals(Optional.ofNullable(active.get(old.key().participant())).map(PresentationCutCodec.Active::key).orElse(null)))
                return reject();
            nextKnown.clear();nextKnown.putAll(active);
        } else nextNeedsReset=true;
        known.clear();known.putAll(nextKnown);resolved.clear();resolved.putAll(nextResolved);needsReset=nextNeedsReset;
        applied=next;received=receivedNanos;
        if(newContext)lastEligibleAck=null;
        if((h.flags()&ACK_INELIGIBLE)==0)lastEligibleAck=new Ack(h.authority(),h.context(),h.cut(),h.frontier());
        reason(!h.full()?Reason.DEGRADED:needsReset?Reason.INCONSISTENT:now-received>=FRESH_NANOS?Reason.STALE:Reason.NONE);
        return new Applied(next,(h.flags()&ACK_INELIGIBLE)==0?lastEligibleAck:null,newlyResolved);
    }

    /** Estado inválido restaura desenho imediatamente; nenhum resultado autoritativo é inventado. */
    public void invalidate(Reason value){
        requireOwner();
        if(value==Reason.NONE||value==Reason.NO_BASELINE)throw new IllegalArgumentException("Motivo de invalidação ausente");
        reason(value);
    }
    /** Teardown é definitivo para esta conexão e limpa também o watermark de re-ACK. */
    public void disconnect(){requireOwner();disconnected=true;known.clear();resolved.clear();lastEligibleAck=null;reason(Reason.DISCONNECTED);}
    /** Reenvio usa somente último corte elegível aplicado, mesmo após ACK_INELIGIBLE posterior. */
    public Ack acknowledgementForRetry(){requireOwner();return disconnected?null:lastEligibleAck;}

    /**
     * Extrapolação visual limitada ao prazo e ao frescor; freeze usa sample autoritativo fixo.
     * Restaurar corpo por parede não afirma que combate terminou ou foi cancelado.
     */
    public View view(long now){
        requireOwner();
        if(applied!=null&&reason==Reason.NONE&&now-received>=FRESH_NANOS)reason(Reason.STALE);
        var projections=new ArrayList<Projection>();
        if(applied!=null&&reason==Reason.NONE&&!needsReset&&!disconnected) {
            double elapsed=(applied.header().flags()&FROZEN)!=0?0:Math.max(0,now-received)*30.0/1_000_000_000;
            for(var active:known.values()) {
                double age=active.sample()-active.start()+elapsed;
                if(age<active.deadline()-active.start())projections.add(new Projection(active.key(),active.center(),age));
            }
        }
        return new View(applied,projections,reason,diagnostics);
    }
}
