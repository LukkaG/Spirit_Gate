package com.projetok.multiplayer;

import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import static com.projetok.multiplayer.PresentationSnapshot.*;

/**
 * Transporte de apresentação por peer: owner possui ledger; reader só deposita ACKs;
 * writer só reivindica DTOs imutáveis e sinaliza término. Nenhum método do owner faz I/O/espera.
 */
final class PresentationChannel {
    static final int LEDGER_LIMIT=32, ACK_CAPACITY=4;
    /** Um lote é indivisível para claim/escrita; elegibilidade não consulta estado mutável do owner. */
    record Delivery(PresentationSnapshot snapshot,boolean reset,boolean eligible) { }
    private record Completion(Delivery delivery,boolean success) { }
    /** Estado único evita a janela pending=null/inFlight=null durante claim concorrente. */
    private record Exchange(Delivery pending,Delivery inFlight,Completion completion) { }
    private static final class Entry {
        final Delivery delivery;
        boolean published;
        Entry(Delivery delivery){this.delivery=delivery;}
    }
    private final AtomicReference<Exchange> exchange=new AtomicReference<>(new Exchange(null,null,null));
    private final ArrayBlockingQueue<PresentationProtocol.Ack> acknowledgements=new ArrayBlockingQueue<>(ACK_CAPACITY);
    private final AtomicLong droppedAcks=new AtomicLong();
    private final long[] arrivals=new long[30];
    private int arrivalsCount,arrivalIndex;
    private final Map<Long,Entry> ledger=new LinkedHashMap<>();
    private UUID authority;
    private long context;
    private boolean reset=true,backpressured,drainAcknowledged,failed;
    private PresentationProtocol.Ack earlyAck,lastAck;
    private Thread owner;

    private void requireOwner(){if(owner==null)owner=Thread.currentThread();else if(owner!=Thread.currentThread())throw new IllegalStateException("Ledger fora do owner");}

    /** Reader único: janela deslizante30/s, fila4 e diagnóstico agregado sem dados do ACK. */
    boolean offerAck(PresentationProtocol.Ack ack,long now) {
        Objects.requireNonNull(ack);
        if(arrivalsCount==30&&now-arrivals[arrivalIndex]<1_000_000_000L){droppedAcks.incrementAndGet();return false;}
        arrivals[arrivalIndex]=now;arrivalIndex=(arrivalIndex+1)%30;arrivalsCount=Math.min(30,arrivalsCount+1);
        if(!acknowledgements.offer(ack)){droppedAcks.incrementAndGet();return false;}return true;
    }

    /** Writer único: claim atômico, sem consultar world ou ledger e sem ultrapassar conclusão pendente. */
    Delivery claim() {
        while(true) {
            var old=exchange.get();if(old.pending()==null||old.inFlight()!=null||old.completion()!=null)return null;
            if(exchange.compareAndSet(old,new Exchange(null,old.pending(),null)))return old.pending();
        }
    }
    /** Publicação só é candidata após todos os frames/flush retornarem; falha não promove descritor. */
    void complete(Delivery delivery,boolean success) {
        while(true) {
            var old=exchange.get();if(old.inFlight()!=delivery||old.completion()!=null)throw new IllegalStateException("Conclusão sem claim");
            if(exchange.compareAndSet(old,new Exchange(old.pending(),null,new Completion(delivery,success))))return;
        }
    }
    boolean hasClaimable(){var state=exchange.get();return state.pending()!=null&&state.inFlight()==null&&state.completion()==null;}
    int pendingCount(){return exchange.get().pending()==null?0:1;}
    long droppedAcks(){return droppedAcks.get();}
    int ledgerSize(){requireOwner();return ledger.size();}

    private Delivery detachPending() {
        while(true) {
            var old=exchange.get();if(old.pending()==null)return null;
            if(exchange.compareAndSet(old,new Exchange(null,old.inFlight(),old.completion())))return old.pending();
        }
    }
    private void offer(Delivery delivery) {
        while(true) {
            var old=exchange.get();if(old.pending()!=null)throw new IllegalStateException("Oferta sem liberar pending");
            if(exchange.compareAndSet(old,new Exchange(delivery,old.inFlight(),old.completion())))return;
        }
    }
    private Completion takeCompletion() {
        while(true) {
            var old=exchange.get();if(old.completion()==null)return null;
            if(exchange.compareAndSet(old,new Exchange(old.pending(),old.inFlight(),null)))return old.completion();
        }
    }

    /** Owner: suspensão de conteúdo remove só lote comprovadamente nunca reivindicado. */
    void suspend(SessionSimulation world,int id){requireOwner();discard(world,id,detachPending());}

    private void discard(SessionSimulation world,int id,Delivery delivery) {
        if(delivery==null||!delivery.eligible())return;
        var entry=ledger.get(delivery.snapshot().cut());
        if(entry!=null&&entry.delivery==delivery) {
            ledger.remove(delivery.snapshot().cut());world.presentationDiscarded(id,delivery.snapshot());
        }
    }
    private void context(PresentationSnapshot snapshot) {
        if(authority==null||!authority.equals(snapshot.authority())||context!=snapshot.context()) {
            // O backend já abandonou o contexto por região/revisão/geração. Lote velho em voo só termina antes do novo.
            ledger.clear();earlyAck=null;lastAck=null;authority=snapshot.authority();context=snapshot.context();
            reset=true;backpressured=false;drainAcknowledged=false;
        }
    }
    private static PresentationSnapshot degraded(PresentationSnapshot snapshot,Reason reason,boolean receipts) {
        return new PresentationSnapshot(snapshot.authority(),snapshot.context(),snapshot.cut(),snapshot.globalTick(),snapshot.frontier(),
                snapshot.hash(),snapshot.region(),snapshot.frozen(),Coverage.DEGRADED,reason,snapshot.gameplay(),snapshot.skills(),
                snapshot.roster(),List.of(),receipts?snapshot.terminals():List.of());
    }

    /**
     * Owner: reserva slots e descritor antes de oferecer. A retirada anterior é atômica com claim;
     * o retorno identifica somente o lote que ainda não podia ter alcançado o writer.
     */
    Delivery captureAndOffer(SessionSimulation world,int id) {
        requireOwner();if(failed)return null;
        discard(world,id,detachPending());
        var snapshot=world.presentationSnapshotFor(id);if(!snapshot.publishable())return null;
        context(snapshot);
        boolean eligible=ledger.size()<LEDGER_LIMIT;
        if(!eligible) {
            pressure();world.presentationPressure(id,snapshot.context());
            snapshot=degraded(snapshot,Reason.LEDGER,false);
        } else if(snapshot.coverage()==Coverage.FULL&&!world.reservePresentationFor(id,snapshot)) {
            pressure();world.presentationPressure(id,snapshot.context());
            snapshot=world.presentationSnapshotFor(id);if(!snapshot.publishable())return null;
            snapshot=degraded(snapshot,snapshot.reason()==Reason.NONE?Reason.PRESSURE:snapshot.reason(),true);
        }
        if(snapshot.reason()==Reason.PRESSURE)pressure();
        var delivery=new Delivery(snapshot,reset,eligible);
        if(eligible) {
            if(ledger.putIfAbsent(snapshot.cut(),new Entry(delivery))!=null)throw new IllegalStateException("Corte reutilizado");
        }
        offer(delivery);return delivery;
    }
    private void pressure(){if(!backpressured)drainAcknowledged=false;backpressured=true;}

    /** Owner consome a conclusão antes de até quatro ACKs; ACK cedo conserva uma identidade exata. */
    void consume(SessionSimulation world,int id) {
        requireOwner();var completion=takeCompletion();
        if(completion!=null) {
            var delivery=completion.delivery();var entry=ledger.get(delivery.snapshot().cut());
            if(!completion.success()){failed=true;earlyAck=null;}
            else if(entry!=null&&entry.delivery==delivery) {
                entry.published=true;world.presentationWritten(id,delivery.snapshot());
            }
            if(earlyAck!=null){var ack=earlyAck;earlyAck=null;accept(world,id,ack);}
        }
        for(int i=0;i<ACK_CAPACITY;i++) {
            var ack=acknowledgements.poll();if(ack==null)break;accept(world,id,ack);
        }
        if(backpressured&&drainAcknowledged&&!failed)recover(world,id);
    }
    private static boolean matches(PresentationProtocol.Ack ack,Delivery delivery) {
        var s=delivery.snapshot();return ack.authority().equals(s.authority())&&ack.context()==s.context()
                &&ack.cut()==s.cut()&&ack.frontier()==s.frontier();
    }
    private void accept(SessionSimulation world,int id,PresentationProtocol.Ack ack) {
        if(failed||authority==null||!authority.equals(ack.authority())||context!=ack.context()||ack.equals(lastAck))return;
        var entry=ledger.get(ack.cut());if(entry==null||!matches(ack,entry.delivery))return;
        if(!entry.published) {
            var state=exchange.get();
            if(state.inFlight()==entry.delivery||state.completion()!=null&&state.completion().delivery()==entry.delivery)earlyAck=ack;
            return;
        }
        var delivery=entry.delivery;
        world.presentationAcknowledged(id,ack.context(),delivery.snapshot().terminals().stream().map(t->t.execution().identity()).toList());
        if(delivery.snapshot().coverage()==Coverage.FULL)reset=false;
        lastAck=ack;
        if(backpressured)drainAcknowledged=true;
        var iterator=ledger.entrySet().iterator();
        while(iterator.hasNext()) {
            var candidate=iterator.next();
            if(candidate.getKey()<=ack.cut()&&candidate.getValue().published) {
                world.presentationDiscarded(id,candidate.getValue().delivery.snapshot());iterator.remove();
            }
        }
    }
    /** Idle é observado e pending retirado na mesma operação atômica, sem janela de claim oculto. */
    private void recover(SessionSimulation world,int id) {
        while(true) {
            var state=exchange.get();if(state.inFlight()!=null||state.completion()!=null)return;
            // Recibos pendentes precisam alcançar o writer; não os substituir por um reset prematuro.
            if(state.pending()!=null&&!state.pending().snapshot().terminals().isEmpty())return;
            if(exchange.compareAndSet(state,new Exchange(null,null,null))) {
                discard(world,id,state.pending());
                if(world.recoverPresentation(id,context)) {
                    ledger.clear();earlyAck=null;lastAck=null;reset=true;backpressured=false;drainAcknowledged=false;context=0;
                }
                return;
            }
        }
    }
}
